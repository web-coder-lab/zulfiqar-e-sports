import json
import os
from pathlib import Path
from typing import Any
import aiosqlite


class SyncLedger:
    """Durable server-side sync journal and delivery outbox.

    Android SQLite remains the offline-first local store. This journal makes
    accepted changes durable at the gateway before provider fan-out.
    """

    def __init__(self, path: str):
        self.path = path

    async def initialize(self) -> None:
        Path(self.path).parent.mkdir(parents=True, exist_ok=True)
        async with aiosqlite.connect(self.path) as db:
            await db.executescript("""
                PRAGMA journal_mode=WAL;
                PRAGMA foreign_keys=ON;
                CREATE TABLE IF NOT EXISTS changes (
                    cursor INTEGER PRIMARY KEY AUTOINCREMENT,
                    change_id TEXT NOT NULL UNIQUE,
                    device_id TEXT NOT NULL,
                    entity_type TEXT NOT NULL,
                    entity_id TEXT NOT NULL,
                    base_version INTEGER NOT NULL,
                    version INTEGER NOT NULL,
                    operation TEXT NOT NULL,
                    payload_json TEXT NOT NULL,
                    created_at_ms INTEGER NOT NULL
                );
                CREATE INDEX IF NOT EXISTS idx_changes_entity ON changes(entity_type, entity_id, version);
                CREATE TABLE IF NOT EXISTS entity_heads (
                    entity_type TEXT NOT NULL,
                    entity_id TEXT NOT NULL,
                    version INTEGER NOT NULL,
                    PRIMARY KEY(entity_type, entity_id)
                );
                CREATE TABLE IF NOT EXISTS provider_state (
                    provider TEXT PRIMARY KEY,
                    enabled INTEGER NOT NULL DEFAULT 0,
                    reachable INTEGER,
                    message TEXT,
                    last_test_ms INTEGER
                );
                CREATE TABLE IF NOT EXISTS provider_delivery (
                    change_id TEXT NOT NULL,
                    provider TEXT NOT NULL,
                    state TEXT NOT NULL,
                    attempts INTEGER NOT NULL DEFAULT 0,
                    last_error TEXT,
                    updated_at_ms INTEGER NOT NULL,
                    PRIMARY KEY(change_id, provider)
                );
            """)
            await db.commit()

    async def accept(self, change: dict[str, Any], providers: list[str] | None = None) -> tuple[str, int]:
        """Commit the change and its provider outbox rows in one SQLite transaction."""
        providers = providers or []
        async with aiosqlite.connect(self.path) as db:
            await db.execute("BEGIN IMMEDIATE")
            canonical_payload = json.dumps(change["payload"], separators=(",", ":"), sort_keys=True)
            duplicate = await (await db.execute(
                "SELECT entity_type, entity_id, base_version, version, operation, payload_json, device_id "
                "FROM changes WHERE change_id=?", (change["changeId"],)
            )).fetchone()
            if duplicate:
                same = (
                    duplicate[0] == change["entityType"] and duplicate[1] == change["entityId"]
                    and duplicate[2] == change["baseVersion"] and duplicate[3] == change["version"]
                    and duplicate[4] == change["operation"]
                    and duplicate[5] == canonical_payload
                    and duplicate[6] == change["deviceId"]
                )
                if same:
                    for provider in providers:
                        await db.execute(
                            "INSERT OR IGNORE INTO provider_delivery(change_id, provider, state, updated_at_ms) "
                            "VALUES(?, ?, 'PENDING', CAST(strftime('%s','now') AS INTEGER) * 1000)",
                            (change["changeId"], provider),
                        )
                await db.commit()
                return ("duplicate" if same else "idempotency_mismatch"), change["version"]

            row = await (await db.execute(
                "SELECT version FROM entity_heads WHERE entity_type=? AND entity_id=?",
                (change["entityType"], change["entityId"]),
            )).fetchone()
            current = int(row[0]) if row else 0
            if current != change["baseVersion"]:
                await db.rollback()
                return "conflict", current

            await db.execute(
                "INSERT INTO changes(change_id, device_id, entity_type, entity_id, base_version, version, operation, payload_json, created_at_ms) VALUES(?,?,?,?,?,?,?,?,?)",
                (change["changeId"], change["deviceId"], change["entityType"], change["entityId"],
                 change["baseVersion"], change["version"], change["operation"],
                 canonical_payload, change["createdAtEpochMillis"]),
            )
            await db.execute(
                "INSERT INTO entity_heads(entity_type, entity_id, version) VALUES(?,?,?) "
                "ON CONFLICT(entity_type, entity_id) DO UPDATE SET version=excluded.version",
                (change["entityType"], change["entityId"], change["version"]),
            )
            for provider in providers:
                await db.execute(
                    "INSERT OR IGNORE INTO provider_delivery(change_id, provider, state, updated_at_ms) "
                    "VALUES(?, ?, 'PENDING', CAST(strftime('%s','now') AS INTEGER) * 1000)",
                    (change["changeId"], provider),
                )
            await db.commit()
            return "accepted", current

    async def get_changes(self, cursor: int, limit: int) -> list[dict[str, Any]]:
        async with aiosqlite.connect(self.path) as db:
            db.row_factory = aiosqlite.Row
            rows = await (await db.execute(
                "SELECT * FROM changes WHERE cursor>? ORDER BY cursor LIMIT ?", (cursor, limit)
            )).fetchall()
        return [self._row_to_change(row) | {"cursor": row["cursor"]} for row in rows]

    @staticmethod
    def _row_to_change(row: aiosqlite.Row) -> dict[str, Any]:
        return {
            "changeId": row["change_id"], "deviceId": row["device_id"],
            "entityType": row["entity_type"], "entityId": row["entity_id"],
            "baseVersion": row["base_version"], "version": row["version"],
            "operation": row["operation"], "payload": json.loads(row["payload_json"]),
            "createdAtEpochMillis": row["created_at_ms"],
        }

    async def get_entity_state(self, entity_type: str, entity_id: str) -> dict[str, Any] | None:
        """Return the current durable server snapshot for one entity."""
        async with aiosqlite.connect(self.path) as db:
            db.row_factory = aiosqlite.Row
            head = await (await db.execute(
                "SELECT version FROM entity_heads WHERE entity_type=? AND entity_id=?",
                (entity_type, entity_id),
            )).fetchone()
            if head is None:
                return None
            row = await (await db.execute(
                "SELECT * FROM changes WHERE entity_type=? AND entity_id=? "
                "ORDER BY cursor DESC LIMIT 1",
                (entity_type, entity_id),
            )).fetchone()
        if row is None:
            return {"version": int(head["version"]), "change": None}
        return {"version": int(head["version"]), "change": self._row_to_change(row)}

    async def latest_cursor(self) -> int:
        async with aiosqlite.connect(self.path) as db:
            row = await (await db.execute("SELECT COALESCE(MAX(cursor),0) FROM changes")).fetchone()
            return int(row[0])

    async def set_provider_enabled(self, provider: str, enabled: bool) -> None:
        async with aiosqlite.connect(self.path) as db:
            await db.execute(
                "INSERT INTO provider_state(provider, enabled) VALUES(?,?) "
                "ON CONFLICT(provider) DO UPDATE SET enabled=excluded.enabled",
                (provider, int(enabled)),
            )
            await db.commit()

    async def set_provider_health(self, provider: str, reachable: bool, message: str | None = None) -> None:
        import time
        async with aiosqlite.connect(self.path) as db:
            await db.execute(
                "INSERT INTO provider_state(provider, enabled, reachable, message, last_test_ms) "
                "VALUES(?,0,?,?,?) ON CONFLICT(provider) DO UPDATE SET "
                "reachable=excluded.reachable, message=excluded.message, last_test_ms=excluded.last_test_ms",
                (provider, int(reachable), (message or "")[:400] or None, int(time.time() * 1000)),
            )
            await db.commit()

    async def provider_health(self, provider: str) -> tuple[bool | None, str | None]:
        async with aiosqlite.connect(self.path) as db:
            row = await (await db.execute(
                "SELECT reachable, message FROM provider_state WHERE provider=?", (provider,)
            )).fetchone()
        if not row or row[0] is None:
            return None, row[1] if row else None
        return bool(row[0]), row[1]

    async def provider_enabled(self, provider: str) -> bool:
        async with aiosqlite.connect(self.path) as db:
            row = await (await db.execute("SELECT enabled FROM provider_state WHERE provider=?", (provider,))).fetchone()
            return bool(row[0]) if row else False

    async def enqueue_provider_history(self, provider: str) -> None:
        async with aiosqlite.connect(self.path) as db:
            await db.execute("""
                INSERT OR IGNORE INTO provider_delivery(change_id, provider, state, updated_at_ms)
                SELECT change_id, ?, 'PENDING', CAST(strftime('%s','now') AS INTEGER) * 1000 FROM changes
            """, (provider,))
            await db.commit()

    async def set_delivery(self, change_id: str, provider: str, state: str, error: str | None = None) -> None:
        import time
        async with aiosqlite.connect(self.path) as db:
            await db.execute("""
                INSERT INTO provider_delivery(change_id, provider, state, attempts, last_error, updated_at_ms)
                VALUES(?,?,?,1,?,?)
                ON CONFLICT(change_id, provider) DO UPDATE SET
                    state=excluded.state,
                    attempts=provider_delivery.attempts + 1,
                    last_error=excluded.last_error,
                    updated_at_ms=excluded.updated_at_ms
            """, (change_id, provider, state, (error or "")[:500] or None, int(time.time() * 1000)))
            await db.commit()

    async def pending_deliveries(self, provider: str, limit: int = 200) -> list[dict[str, Any]]:
        async with aiosqlite.connect(self.path) as db:
            db.row_factory = aiosqlite.Row
            rows = await (await db.execute("""
                SELECT c.* FROM changes c JOIN provider_delivery d ON d.change_id=c.change_id
                WHERE d.provider=? AND d.state IN ('PENDING','FAILED') ORDER BY c.cursor LIMIT ?
            """, (provider, limit))).fetchall()
        return [self._row_to_change(row) for row in rows]

    async def provider_counts(self, provider: str) -> tuple[int, int, int | None]:
        async with aiosqlite.connect(self.path) as db:
            rows = await (await db.execute("""
                SELECT
                  SUM(CASE WHEN state='PENDING' THEN 1 ELSE 0 END),
                  SUM(CASE WHEN state='FAILED' THEN 1 ELSE 0 END),
                  MAX(CASE WHEN state='SYNCED' THEN updated_at_ms ELSE NULL END)
                FROM provider_delivery WHERE provider=?
            """, (provider,))).fetchone()
        return int(rows[0] or 0), int(rows[1] or 0), int(rows[2]) if rows[2] is not None else None
