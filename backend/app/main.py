from contextlib import asynccontextmanager
import asyncio
import os
import time
from typing import Any

from fastapi import Depends, FastAPI, HTTPException, Query, Request
from fastapi.responses import JSONResponse
from starlette.middleware.trustedhost import TrustedHostMiddleware

from .security import AdminPrincipal, SecurityStore, require_roles
from .security_routes import router as security_router
from .ledger import SyncLedger
from .providers.base import ProviderError
from .providers.registry import ProviderRegistry
from .schemas import ENTITY_FIELDS, SyncPushRequest
from .settings import Settings


def change_to_dict(change) -> dict[str, Any]:
    return change.model_dump(by_alias=True)


async def deliver_one(app: FastAPI, provider_name: str, change: dict[str, Any]) -> bool:
    provider = app.state.providers.get(provider_name)
    await app.state.ledger.set_delivery(change["changeId"], provider_name, "PENDING")
    try:
        await provider.write_change(change)
        await app.state.ledger.set_delivery(change["changeId"], provider_name, "SYNCED")
        return True
    except Exception as exc:
        # Persist a short class/message for admin troubleshooting; never log credentials or payloads.
        await app.state.ledger.set_delivery(
            change["changeId"], provider_name, "FAILED", f"{exc.__class__.__name__}: {str(exc)[:300]}"
        )
        return False


async def retry_provider(app: FastAPI, provider_name: str, limit: int = 200) -> tuple[int, int]:
    changes = await app.state.ledger.pending_deliveries(provider_name, limit)
    succeeded = 0
    failed = 0
    for change in changes:
        if await deliver_one(app, provider_name, change):
            succeeded += 1
        else:
            failed += 1
    return succeeded, failed



async def drain_provider(app: FastAPI, provider_name: str, batch: int = 200, max_batches: int = 100) -> tuple[int, int]:
    """Send every pending local change to one cloud provider. Local data is never deleted."""
    succeeded = 0
    failed = 0
    for _ in range(max_batches):
        ok, bad = await retry_provider(app, provider_name, batch)
        succeeded += ok
        failed += bad
        if ok + bad == 0:
            break
        if ok == 0:
            break
    return succeeded, failed


async def catchup_loop(app: FastAPI) -> None:
    """If Firebase/MongoDB/PostgreSQL is connected, keep copying local history until it is caught up."""
    while True:
        try:
            await asyncio.sleep(20)
            for name, provider in app.state.providers.providers.items():
                if not provider.configured:
                    continue
                if not await app.state.ledger.provider_enabled(name):
                    continue
                await app.state.ledger.enqueue_provider_history(name)
                await drain_provider(app, name, batch=100, max_batches=5)
        except asyncio.CancelledError:
            raise
        except Exception:
            continue


@asynccontextmanager
async def lifespan(app: FastAPI):
    app.state.settings = Settings()
    app.state.ledger = SyncLedger(app.state.settings.database_path)
    app.state.providers = ProviderRegistry(app.state.settings)
    app.state.security_store = SecurityStore(app.state.settings.security_database_path)
    if len(app.state.settings.security_jwt_secret.encode("utf-8")) < 32:
        raise RuntimeError("Set SECURITY_JWT_SECRET to a random value of at least 32 bytes")
    await app.state.ledger.initialize()
    await app.state.security_store.initialize()
    seeded = await app.state.security_store.ensure_permanent_owner(
        os.environ.get("OWNER_USERNAME"), os.environ.get("OWNER_PASSWORD")
    )
    if seeded:
        print(f"Permanent owner ready: {seeded}")
    catchup = asyncio.create_task(catchup_loop(app))
    yield
    catchup.cancel()
    await app.state.providers.close()


app = FastAPI(
    title="ZULFIQAR E SPORTS Sync Gateway",
    version="1.0.0",
    lifespan=lifespan,
    docs_url="/docs",
    redoc_url=None,
)

# Restrict this list at deployment to the public hostname of the API.
app.add_middleware(TrustedHostMiddleware, allowed_hosts=list(Settings().allowed_hosts))
app.include_router(security_router)


@app.get("/health")
async def health():
    return {"status": "ok", "service": "zulfiqar-sync-gateway"}


@app.get("/v1/providers")
async def provider_statuses(request: Request, _: str = Depends(require_roles("owner", "administrator", "results_editor", "read_only"))):
    result = []
    for name, provider in request.app.state.providers.providers.items():
        pending, failed, last_success = await request.app.state.ledger.provider_counts(name)
        enabled = await request.app.state.ledger.provider_enabled(name)
        reachable, health_message = await request.app.state.ledger.provider_health(name)
        result.append({
            "provider": name,
            "configured": provider.configured,
            "enabled": enabled,
            "reachable": reachable,
            "pending": pending,
            "failed": failed,
            "lastSuccessEpochMillis": last_success,
            "message": health_message if health_message else (None if provider.configured else "Set provider credentials on the FastAPI server."),
        })
    return {"providers": result}


@app.post("/v1/providers/{provider_name}/test")
async def test_provider(provider_name: str, request: Request, actor: AdminPrincipal = Depends(require_roles("owner", "administrator"))):
    try:
        provider = request.app.state.providers.get(provider_name)
    except KeyError:
        raise HTTPException(status_code=404, detail="Unknown provider")
    if not provider.configured:
        raise HTTPException(status_code=409, detail="Provider credentials are not configured on the server")
    try:
        await provider.test_connection()
        await request.app.state.ledger.set_provider_health(provider_name, True, "Connection successful")
        await request.app.state.security_store.append_audit(actor, "provider.connection_test", details={"provider": provider_name})
        return {"provider": provider_name, "reachable": True, "message": "Connection successful"}
    except ProviderError as exc:
        await request.app.state.ledger.set_provider_health(provider_name, False, str(exc))
        raise HTTPException(status_code=502, detail=str(exc)) from exc
    except Exception as exc:
        message = f"Connection test failed: {exc.__class__.__name__}"
        await request.app.state.ledger.set_provider_health(provider_name, False, message)
        raise HTTPException(status_code=502, detail=message) from exc


@app.post("/v1/providers/{provider_name}/enable")
async def enable_provider(provider_name: str, request: Request, actor: AdminPrincipal = Depends(require_roles("owner", "administrator"))):
    try:
        provider = request.app.state.providers.get(provider_name)
    except KeyError:
        raise HTTPException(status_code=404, detail="Unknown provider")
    if not provider.configured:
        raise HTTPException(status_code=409, detail="Configure this provider on the server before connecting")
    try:
        await provider.test_connection()
        await request.app.state.ledger.set_provider_health(provider_name, True, "Connection successful")
    except Exception as exc:
        message = f"Provider test failed: {exc.__class__.__name__}"
        await request.app.state.ledger.set_provider_health(provider_name, False, message)
        raise HTTPException(status_code=502, detail=message) from exc
    await request.app.state.ledger.set_provider_enabled(provider_name, True)
    await request.app.state.ledger.enqueue_provider_history(provider_name)
    succeeded, failed = await drain_provider(request.app, provider_name)
    await request.app.state.security_store.append_audit(
        actor, "provider.enabled", details={"provider": provider_name, "retrySuccess": succeeded, "retryFailed": failed}
    )
    return {"provider": provider_name, "enabled": True, "replayed": succeeded, "failed": failed}


@app.post("/v1/providers/{provider_name}/disable")
async def disable_provider(provider_name: str, request: Request, actor: AdminPrincipal = Depends(require_roles("owner", "administrator"))):
    try:
        request.app.state.providers.get(provider_name)
    except KeyError:
        raise HTTPException(status_code=404, detail="Unknown provider")
    await request.app.state.ledger.set_provider_enabled(provider_name, False)
    await request.app.state.security_store.append_audit(actor, "provider.disabled", details={"provider": provider_name})
    # Disconnect only stops future replication. Existing data at the remote provider is not deleted.
    return {"provider": provider_name, "enabled": False, "remoteDataDeleted": False}


@app.post("/v1/sync/push")
async def push_changes(body: SyncPushRequest, request: Request, actor: AdminPrincipal = Depends(require_roles("owner", "administrator", "results_editor"))):
    accepted: list[str] = []
    conflicts: list[dict[str, Any]] = []
    provider_failures = 0
    enabled = [name for name in request.app.state.providers.providers
               if await request.app.state.ledger.provider_enabled(name)]

    for model in body.changes:
        change = change_to_dict(model)
        state, server_version = await request.app.state.ledger.accept(change, enabled)
        if state in {"accepted", "duplicate"}:
            accepted.append(change["changeId"])
            # A duplicate may be a retry after an earlier process crash. It is safe to replay.
            delivery_results = await asyncio.gather(*(
                deliver_one(request.app, provider_name, change) for provider_name in enabled
            ))
            provider_failures += sum(1 for ok in delivery_results if not ok)
        else:
            conflicts.append({
                "changeId": change["changeId"],
                "entityType": change["entityType"],
                "entityId": change["entityId"],
                "serverVersion": server_version,
                "reason": ("This changeId was already used for different content." if state == "idempotency_mismatch" else "The server has a newer version. Keep this edit for manual conflict resolution."),
            })

    await request.app.state.security_store.append_audit(
        actor, "sync.changes_pushed", details={
            "acceptedCount": len(accepted), "conflictCount": len(conflicts), "providerFailures": provider_failures
        }
    )
    return {
        "acceptedChangeIds": accepted,
        "conflicts": conflicts,
        "providerFailures": provider_failures,
        "gatewayDurable": True,
    }


@app.get("/v1/sync/pull")
async def pull_changes(
    request: Request,
    cursor: int = Query(default=0, ge=0),
    limit: int = Query(default=200, ge=1, le=500),
    _: str = Depends(require_roles("owner", "administrator", "results_editor", "read_only")),
):
    rows = await request.app.state.ledger.get_changes(cursor, limit)
    cursor_next = int(rows[-1]["cursor"]) if rows else cursor
    for row in rows:
        row.pop("cursor", None)
    return {
        "changes": rows,
        "cursorNext": cursor_next,
        "hasMore": len(rows) == limit,
    }


@app.get("/v1/sync/entity/{entity_type}/{entity_id}")
async def current_entity_state(
    entity_type: str,
    entity_id: str,
    request: Request,
    _: str = Depends(require_roles("owner", "administrator")),
):
    """Fetch the latest server version for an explicit admin conflict decision."""
    if entity_type not in ENTITY_FIELDS:
        raise HTTPException(status_code=404, detail="Unknown synchronized entity")
    state = await request.app.state.ledger.get_entity_state(entity_type, entity_id)
    if state is None:
        raise HTTPException(status_code=404, detail="Server entity was not found")
    return state


@app.get("/v1/sync/status")
async def sync_status(request: Request, _: str = Depends(require_roles("owner", "administrator", "results_editor", "read_only"))):
    return {
        "latestCursor": await request.app.state.ledger.latest_cursor(),
        "providers": await provider_statuses(request, _),
    }


@app.post("/v1/sync/retry")
async def retry_all(request: Request, actor: AdminPrincipal = Depends(require_roles("owner", "administrator"))):
    totals = {}
    for name in request.app.state.providers.providers:
        if await request.app.state.ledger.provider_enabled(name):
            succeeded, failed = await retry_provider(request.app, name, 100)
            totals[name] = {"succeeded": succeeded, "failed": failed}
    await request.app.state.security_store.append_audit(actor, "sync.retry_requested", details={
        "retrySuccess": sum(x["succeeded"] for x in totals.values()),
        "retryFailed": sum(x["failed"] for x in totals.values()),
    })
    return {"providers": totals}
