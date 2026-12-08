"""Role-based administrator security, signed sessions, and append-only audit log."""
from __future__ import annotations

import base64
import hashlib
import hmac
import json
import os
import secrets
import time
import uuid
from dataclasses import dataclass
from typing import Any

import aiosqlite
from contextlib import asynccontextmanager
from fastapi import Depends, HTTPException, Request, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

ROLES = {"owner", "administrator", "results_editor", "read_only"}
ISSUER = "zulfiqar-e-sports"
PASSWORD_SCRYPT_N = 1 << 15
PASSWORD_SCRYPT_R = 8
PASSWORD_SCRYPT_P = 1
PASSWORD_SALT_BYTES = 16
PASSWORD_HASH_BYTES = 32
ACCESS_TOKEN_SECONDS = 8 * 60 * 60
bearer = HTTPBearer(auto_error=False)


@dataclass(frozen=True)
class AdminPrincipal:
    admin_id: str
    username: str
    role: str
    session_id: str | None = None


class SecurityStore:
    def __init__(self, database_path: str):
        self.database_path = database_path

    @asynccontextmanager
    async def _connect(self):
        async with aiosqlite.connect(self.database_path) as db:
            db.row_factory = aiosqlite.Row
            await db.execute("PRAGMA foreign_keys=ON")
            await db.execute("PRAGMA busy_timeout=5000")
            yield db

    async def initialize(self):
        parent = os.path.dirname(os.path.abspath(self.database_path))
        os.makedirs(parent, exist_ok=True)
        async with self._connect() as db:
            await db.executescript("""
                PRAGMA journal_mode=WAL;
                CREATE TABLE IF NOT EXISTS admins (
                    admin_id TEXT PRIMARY KEY,
                    username TEXT NOT NULL COLLATE NOCASE UNIQUE,
                    password_salt BLOB NOT NULL,
                    password_hash BLOB NOT NULL,
                    role TEXT NOT NULL CHECK(role IN ('owner','administrator','results_editor','read_only')),
                    active INTEGER NOT NULL DEFAULT 1 CHECK(active IN (0,1)),
                    created_at INTEGER NOT NULL,
                    updated_at INTEGER NOT NULL
                );
                CREATE UNIQUE INDEX IF NOT EXISTS one_owner_only ON admins(role) WHERE role='owner';
                CREATE TABLE IF NOT EXISTS admin_sessions (
                    session_id TEXT PRIMARY KEY,
                    admin_id TEXT NOT NULL REFERENCES admins(admin_id),
                    expires_at INTEGER NOT NULL,
                    revoked_at INTEGER,
                    created_at INTEGER NOT NULL
                );
                CREATE INDEX IF NOT EXISTS sessions_admin_idx ON admin_sessions(admin_id);
                CREATE TABLE IF NOT EXISTS login_limits (
                    username_key TEXT PRIMARY KEY,
                    failures INTEGER NOT NULL DEFAULT 0,
                    locked_until INTEGER NOT NULL DEFAULT 0
                );
                CREATE TABLE IF NOT EXISTS audit_events (
                    event_id TEXT PRIMARY KEY,
                    actor_id TEXT NOT NULL,
                    actor_username TEXT NOT NULL,
                    actor_role TEXT NOT NULL,
                    event_type TEXT NOT NULL,
                    target_id TEXT,
                    details_json TEXT NOT NULL,
                    created_at INTEGER NOT NULL
                );
                CREATE INDEX IF NOT EXISTS audit_created_idx ON audit_events(created_at DESC);
                CREATE TRIGGER IF NOT EXISTS audit_no_update
                    BEFORE UPDATE ON audit_events BEGIN SELECT RAISE(ABORT, 'audit_events is append-only'); END;
                CREATE TRIGGER IF NOT EXISTS audit_no_delete
                    BEFORE DELETE ON audit_events BEGIN SELECT RAISE(ABORT, 'audit_events is append-only'); END;
            """)
            await db.commit()

    @staticmethod
    def normalize_username(username: str) -> str:
        value = username.strip().lower()
        if not 3 <= len(value) <= 40 or not all(c.isalnum() or c in "._-" for c in value):
            raise ValueError("Username must be 3–40 characters using letters, numbers, dot, underscore or hyphen")
        return value

    @staticmethod
    def hash_password(password: str) -> tuple[bytes, bytes]:
        if not 12 <= len(password) <= 256:
            raise ValueError("Password must contain 12–256 characters")
        salt = secrets.token_bytes(PASSWORD_SALT_BYTES)
        derived = hashlib.scrypt(
            password.encode("utf-8"), salt=salt,
            n=PASSWORD_SCRYPT_N, r=PASSWORD_SCRYPT_R, p=PASSWORD_SCRYPT_P,
            maxmem=128 * 1024 * 1024, dklen=PASSWORD_HASH_BYTES,
        )
        return salt, derived

    @staticmethod
    def verify_password(password: str, salt: bytes, expected: bytes) -> bool:
        try:
            derived = hashlib.scrypt(
                password.encode("utf-8"), salt=salt,
                n=PASSWORD_SCRYPT_N, r=PASSWORD_SCRYPT_R, p=PASSWORD_SCRYPT_P,
                maxmem=128 * 1024 * 1024, dklen=len(expected),
            )
            return hmac.compare_digest(derived, expected)
        except (ValueError, MemoryError):
            return False

    async def admin_count(self) -> int:
        async with self._connect() as db:
            row = await (await db.execute("SELECT COUNT(*) AS n FROM admins")).fetchone()
            return int(row["n"])

    async def _append_audit(self, db, actor: AdminPrincipal, event_type: str,
                            target_id: str | None = None, details: dict[str, Any] | None = None):
        allowed = {"role", "active", "reasonCode", "sessionId", "provider", "acceptedCount", "conflictCount", "providerFailures", "retrySuccess", "retryFailed"}
        clean = {k: v for k, v in (details or {}).items() if k in allowed}
        await db.execute(
            "INSERT INTO audit_events(event_id,actor_id,actor_username,actor_role,event_type,target_id,details_json,created_at) VALUES(?,?,?,?,?,?,?,?)",
            (str(uuid.uuid4()), actor.admin_id, actor.username, actor.role,
             event_type[:80], target_id, json.dumps(clean, separators=(",", ":")), int(time.time())),
        )

    async def ensure_permanent_owner(self, username: str | None, password: str | None) -> str | None:
        """Create the fixed owner once. Existing owner is never replaced."""
        if not username or not password:
            return None
        normalized = self.normalize_username(username)
        if await self.admin_count() != 0:
            return None
        salt, digest = self.hash_password(password)
        now = int(time.time())
        admin_id = str(uuid.uuid4())
        async with self._connect() as db:
            async with db.execute("BEGIN IMMEDIATE"):
                row = await (await db.execute("SELECT COUNT(*) AS n FROM admins")).fetchone()
                if int(row["n"]) != 0:
                    return None
                await db.execute(
                    "INSERT INTO admins(admin_id,username,password_salt,password_hash,role,active,created_at,updated_at) VALUES(?,?,?,?, 'owner',1,?,?)",
                    (admin_id, normalized, salt, digest, now, now),
                )
                actor = AdminPrincipal(admin_id, normalized, "owner")
                await self._append_audit(db, actor, "admin.bootstrap_owner", admin_id, {"role": "owner"})
                await db.commit()
        return normalized

    async def bootstrap_owner(self, setup_token: str, expected_setup_token: str,

                              username: str, password: str) -> dict[str, str]:
        if not expected_setup_token or not hmac.compare_digest(setup_token, expected_setup_token):
            raise PermissionError("Invalid setup token")
        normalized = self.normalize_username(username)
        salt, digest = self.hash_password(password)
        now = int(time.time())
        async with self._connect() as db:
            async with db.execute("BEGIN IMMEDIATE"):
                row = await (await db.execute("SELECT COUNT(*) AS n FROM admins")).fetchone()
                if int(row["n"]) != 0:
                    raise RuntimeError("Administrator bootstrap has already been completed")
                admin_id = str(uuid.uuid4())
                await db.execute(
                    "INSERT INTO admins(admin_id,username,password_salt,password_hash,role,active,created_at,updated_at) VALUES(?,?,?,?, 'owner',1,?,?)",
                    (admin_id, normalized, salt, digest, now, now),
                )
                actor = AdminPrincipal(admin_id, normalized, "owner")
                await self._append_audit(db, actor, "admin.bootstrap_owner", admin_id, {"role": "owner"})
                await db.commit()
        return {"adminId": admin_id, "username": normalized, "role": "owner"}

    async def login(self, username: str, password: str) -> tuple[AdminPrincipal, str, int]:
        normalized = self.normalize_username(username)
        now = int(time.time())
        async with self._connect() as db:
            limit = await (await db.execute("SELECT failures,locked_until FROM login_limits WHERE username_key=?", (normalized,))).fetchone()
            if limit and int(limit["locked_until"]) > now:
                raise PermissionError("Too many failed sign-in attempts. Try again later.")
            row = await (await db.execute(
                "SELECT admin_id,username,password_salt,password_hash,role,active FROM admins WHERE username=?",
                (normalized,),
            )).fetchone()
            valid = bool(row and row["active"] and self.verify_password(password, bytes(row["password_salt"]), bytes(row["password_hash"])))
            if not valid:
                previous = int(limit["failures"]) if limit else 0
                failures = previous + 1
                locked_until = now + 900 if failures >= 5 else 0
                await db.execute(
                    "INSERT INTO login_limits(username_key,failures,locked_until) VALUES(?,?,?) "
                    "ON CONFLICT(username_key) DO UPDATE SET failures=excluded.failures, locked_until=excluded.locked_until",
                    (normalized, failures, locked_until),
                )
                await db.commit()
                raise PermissionError("Invalid username or password")
            await db.execute("DELETE FROM login_limits WHERE username_key=?", (normalized,))
            admin = AdminPrincipal(row["admin_id"], row["username"], row["role"])
            session_id = str(uuid.uuid4())
            expires_at = now + ACCESS_TOKEN_SECONDS
            await db.execute(
                "INSERT INTO admin_sessions(session_id,admin_id,expires_at,created_at) VALUES(?,?,?,?)",
                (session_id, admin.admin_id, expires_at, now),
            )
            await self._append_audit(db, admin, "admin.login", admin.admin_id, {"sessionId": session_id})
            await db.commit()
        return admin, session_id, expires_at

    async def validate_session(self, session_id: str, admin_id: str) -> AdminPrincipal | None:
        now = int(time.time())
        async with self._connect() as db:
            row = await (await db.execute(
                "SELECT a.admin_id,a.username,a.role,a.active,s.expires_at,s.revoked_at "
                "FROM admin_sessions s JOIN admins a ON a.admin_id=s.admin_id WHERE s.session_id=? AND a.admin_id=?",
                (session_id, admin_id),
            )).fetchone()
            if not row or not row["active"] or row["revoked_at"] is not None or int(row["expires_at"]) <= now:
                return None
            return AdminPrincipal(row["admin_id"], row["username"], row["role"], session_id)

    async def logout(self, principal: AdminPrincipal):
        if not principal.session_id:
            return
        async with self._connect() as db:
            await db.execute("UPDATE admin_sessions SET revoked_at=? WHERE session_id=? AND revoked_at IS NULL",
                             (int(time.time()), principal.session_id))
            await self._append_audit(db, principal, "admin.logout", principal.admin_id,
                                     {"sessionId": principal.session_id})
            await db.commit()

    async def list_admins(self) -> list[dict[str, Any]]:
        async with self._connect() as db:
            rows = await (await db.execute(
                "SELECT admin_id,username,role,active,created_at,updated_at FROM admins ORDER BY created_at"
            )).fetchall()
            return [dict(r) for r in rows]

    async def create_admin(self, actor: AdminPrincipal, username: str, password: str, role: str):
        if role not in ROLES - {"owner"}:
            raise ValueError("New admins may be administrator, results_editor or read_only")
        normalized = self.normalize_username(username)
        salt, digest = self.hash_password(password)
        now, admin_id = int(time.time()), str(uuid.uuid4())
        async with self._connect() as db:
            try:
                await db.execute(
                    "INSERT INTO admins(admin_id,username,password_salt,password_hash,role,active,created_at,updated_at) VALUES(?,?,?,?,?,1,?,?)",
                    (admin_id, normalized, salt, digest, role, now, now),
                )
            except aiosqlite.IntegrityError as exc:
                raise ValueError("Username already exists") from exc
            await self._append_audit(db, actor, "admin.created", admin_id, {"role": role})
            await db.commit()
        return {"adminId": admin_id, "username": normalized, "role": role, "active": True}

    async def update_admin(self, actor: AdminPrincipal, admin_id: str, role: str | None, active: bool | None):
        if role is not None and role not in ROLES - {"owner"}:
            raise ValueError("Owner role cannot be assigned or transferred through this endpoint")
        async with self._connect() as db:
            row = await (await db.execute("SELECT role,active FROM admins WHERE admin_id=?", (admin_id,))).fetchone()
            if not row:
                raise LookupError("Administrator not found")
            if row["role"] == "owner":
                raise ValueError("The owner account cannot be modified here")
            new_role = role if role is not None else row["role"]
            new_active = int(active) if active is not None else int(row["active"])
            await db.execute("UPDATE admins SET role=?,active=?,updated_at=? WHERE admin_id=?",
                             (new_role, new_active, int(time.time()), admin_id))
            await self._append_audit(db, actor, "admin.updated", admin_id,
                                     {"role": new_role, "active": bool(new_active)})
            await db.commit()
        return {"adminId": admin_id, "role": new_role, "active": bool(new_active)}

    async def reset_password(self, actor: AdminPrincipal, admin_id: str, password: str):
        salt, digest = self.hash_password(password)
        async with self._connect() as db:
            row = await (await db.execute("SELECT role FROM admins WHERE admin_id=?", (admin_id,))).fetchone()
            if not row:
                raise LookupError("Administrator not found")
            if row["role"] == "owner":
                raise ValueError("Owner password must be changed through a dedicated owner recovery process")
            await db.execute("UPDATE admins SET password_salt=?,password_hash=?,updated_at=? WHERE admin_id=?",
                             (salt, digest, int(time.time()), admin_id))
            await db.execute("UPDATE admin_sessions SET revoked_at=? WHERE admin_id=? AND revoked_at IS NULL",
                             (int(time.time()), admin_id))
            await self._append_audit(db, actor, "admin.password_reset", admin_id)
            await db.commit()

    async def append_audit(self, actor: AdminPrincipal, event_type: str,
                           target_id: str | None = None, details: dict[str, Any] | None = None):
        async with self._connect() as db:
            await self._append_audit(db, actor, event_type, target_id, details)
            await db.commit()

    async def change_own_password(self, actor: AdminPrincipal, current_password: str, new_password: str):
        salt, digest = self.hash_password(new_password)
        async with self._connect() as db:
            row = await (await db.execute(
                "SELECT password_salt,password_hash FROM admins WHERE admin_id=? AND active=1",
                (actor.admin_id,),
            )).fetchone()
            if not row or not self.verify_password(current_password, bytes(row["password_salt"]), bytes(row["password_hash"])):
                raise PermissionError("Current password is incorrect")
            now = int(time.time())
            await db.execute(
                "UPDATE admins SET password_salt=?,password_hash=?,updated_at=? WHERE admin_id=?",
                (salt, digest, now, actor.admin_id),
            )
            await db.execute(
                "UPDATE admin_sessions SET revoked_at=? WHERE admin_id=? AND revoked_at IS NULL",
                (now, actor.admin_id),
            )
            await self._append_audit(db, actor, "admin.own_password_changed", actor.admin_id)
            await db.commit()

    async def audit_events(self, limit: int = 100) -> list[dict[str, Any]]:
        async with self._connect() as db:
            rows = await (await db.execute(
                "SELECT event_id,actor_id,actor_username,actor_role,event_type,target_id,details_json,created_at "
                "FROM audit_events ORDER BY created_at DESC LIMIT ?", (max(1, min(limit, 500)),)
            )).fetchall()
            return [dict(r) for r in rows]


def _b64url(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def issue_token(admin: AdminPrincipal, session_id: str, expires_at: int, secret: str) -> str:
    if len(secret.encode("utf-8")) < 32:
        raise RuntimeError("SECURITY_JWT_SECRET must be at least 32 bytes")
    header = {"alg": "HS256", "typ": "JWT"}
    payload = {
        "iss": ISSUER, "sub": admin.admin_id, "usr": admin.username,
        "role": admin.role, "jti": session_id, "iat": int(time.time()), "exp": expires_at,
    }
    head = _b64url(json.dumps(header, separators=(",", ":")).encode())
    body = _b64url(json.dumps(payload, separators=(",", ":")).encode())
    signing = f"{head}.{body}".encode("ascii")
    signature = hmac.new(secret.encode("utf-8"), signing, hashlib.sha256).digest()
    return f"{head}.{body}.{_b64url(signature)}"


def decode_token(token: str, secret: str) -> dict[str, Any]:
    try:
        head, body, signature = token.split(".")
        signing = f"{head}.{body}".encode("ascii")
        expected = hmac.new(secret.encode("utf-8"), signing, hashlib.sha256).digest()
        if not hmac.compare_digest(expected, base64.urlsafe_b64decode(signature + "=" * (-len(signature) % 4))):
            raise ValueError("Invalid token signature")
        header = json.loads(base64.urlsafe_b64decode(head + "=" * (-len(head) % 4)))
        payload = json.loads(base64.urlsafe_b64decode(body + "=" * (-len(body) % 4)))
        if header != {"alg": "HS256", "typ": "JWT"} or payload.get("iss") != ISSUER:
            raise ValueError("Unsupported token")
        if int(payload.get("exp", 0)) <= int(time.time()):
            raise ValueError("Token expired")
        if not payload.get("sub") or not payload.get("jti") or payload.get("role") not in ROLES:
            raise ValueError("Token claims are incomplete")
        return payload
    except Exception as exc:
        raise ValueError("Invalid or expired access token") from exc


async def resolve_principal(request: Request, token: str) -> AdminPrincipal:
    settings = request.app.state.settings
    # Backward-compatible environment token is treated as an owner recovery/admin token.
    if settings.admin_token and hmac.compare_digest(token, settings.admin_token):
        return AdminPrincipal("environment-owner", "environment-owner", "owner")
    payload = decode_token(token, settings.security_jwt_secret)
    principal = await request.app.state.security_store.validate_session(payload["jti"], payload["sub"])
    if not principal:
        raise ValueError("Session has been revoked or disabled")
    # Role is read from DB on each request; a changed role takes effect immediately.
    return principal


def ensure_secure_transport(request: Request):
    # Only trust the ASGI scheme after Uvicorn has processed proxy headers from configured trusted proxies.
    # Never accept a client-supplied X-Forwarded-Proto header as proof of TLS by itself.
    if request.app.state.settings.require_https and request.url.scheme.lower() != "https":
        raise HTTPException(status_code=400, detail="HTTPS is required for authentication")


def require_roles(*allowed_roles: str):
    async def dependency(request: Request,
                         credentials: HTTPAuthorizationCredentials | None = Depends(bearer)) -> AdminPrincipal:
        if credentials is None or credentials.scheme.lower() != "bearer":
            raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Administrator sign-in required")
        try:
            principal = await resolve_principal(request, credentials.credentials)
        except Exception:
            raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Invalid or expired admin session")
        if allowed_roles and principal.role not in allowed_roles:
            raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Your admin role cannot perform this action")
        ensure_secure_transport(request)
        return principal
    return dependency


async def require_admin(request: Request,
                        credentials: HTTPAuthorizationCredentials | None = Depends(bearer)) -> AdminPrincipal:
    """Compatibility dependency: authenticated administrator of any role."""
    return await require_roles(*ROLES)(request, credentials)
