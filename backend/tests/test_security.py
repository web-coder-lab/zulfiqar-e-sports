import asyncio
import sqlite3

import pytest

from app.security import AdminPrincipal, SecurityStore, decode_token, issue_token


def run(coro):
    return asyncio.run(coro)


def test_bootstrap_login_token_and_role_session(tmp_path):
    store = SecurityStore(str(tmp_path / "security.sqlite3"))
    run(store.initialize())
    owner = run(store.bootstrap_owner("setup-secret", "setup-secret", "main_owner", "A-long-and-unique-Password-2026"))
    assert owner["role"] == "owner"

    admin, session_id, expires_at = run(store.login("MAIN_OWNER", "A-long-and-unique-Password-2026"))
    assert admin.role == "owner"
    token = issue_token(admin, session_id, expires_at, "x" * 48)
    claims = decode_token(token, "x" * 48)
    assert claims["sub"] == owner["adminId"]
    assert run(store.validate_session(session_id, owner["adminId"])) is not None

    run(store.logout(AdminPrincipal(admin.admin_id, admin.username, admin.role, session_id)))
    assert run(store.validate_session(session_id, owner["adminId"])) is None


def test_bootstrap_is_one_time_and_owner_is_unique(tmp_path):
    store = SecurityStore(str(tmp_path / "security.sqlite3"))
    run(store.initialize())
    run(store.bootstrap_owner("setup-secret", "setup-secret", "owner_one", "A-long-and-unique-Password-2026"))
    with pytest.raises(RuntimeError):
        run(store.bootstrap_owner("setup-secret", "setup-secret", "owner_two", "Another-long-Password-2026"))


def test_admin_role_changes_are_audited_and_owner_protected(tmp_path):
    store = SecurityStore(str(tmp_path / "security.sqlite3"))
    run(store.initialize())
    run(store.bootstrap_owner("setup-secret", "setup-secret", "owner_one", "A-long-and-unique-Password-2026"))
    owner, _, _ = run(store.login("owner_one", "A-long-and-unique-Password-2026"))
    created = run(store.create_admin(owner, "editor_one", "Editor-Password-2026-Long", "results_editor"))
    updated = run(store.update_admin(owner, created["adminId"], "read_only", False))
    assert updated["role"] == "read_only" and updated["active"] is False
    with pytest.raises(ValueError):
        run(store.update_admin(owner, owner.admin_id, "administrator", None))
    events = run(store.audit_events(50))
    event_types = [item["event_type"] for item in events]
    assert "admin.created" in event_types
    assert "admin.updated" in event_types


def test_audit_table_rejects_update_and_delete(tmp_path):
    path = tmp_path / "security.sqlite3"
    store = SecurityStore(str(path))
    run(store.initialize())
    run(store.bootstrap_owner("setup-secret", "setup-secret", "owner_one", "A-long-and-unique-Password-2026"))
    events = run(store.audit_events())
    assert events
    conn = sqlite3.connect(path)
    try:
        with pytest.raises(sqlite3.IntegrityError):
            conn.execute("UPDATE audit_events SET event_type='changed' WHERE event_id=?", (events[0]["event_id"],))
        with pytest.raises(sqlite3.IntegrityError):
            conn.execute("DELETE FROM audit_events WHERE event_id=?", (events[0]["event_id"],))
    finally:
        conn.close()


def test_signed_token_rejects_tampering():
    token = issue_token(AdminPrincipal("a1", "admin", "administrator"), "s1", 4_000_000_000, "s" * 48)
    head, body, signature = token.split(".")
    tampered = f"{head}.{body[:-1]}A.{signature}"
    with pytest.raises(ValueError):
        decode_token(tampered, "s" * 48)


def test_login_lockout_after_five_invalid_attempts(tmp_path):
    store = SecurityStore(str(tmp_path / "security.sqlite3"))
    run(store.initialize())
    run(store.bootstrap_owner("setup-secret", "setup-secret", "owner_one", "A-long-and-unique-Password-2026"))
    for _ in range(5):
        with pytest.raises(PermissionError):
            run(store.login("owner_one", "definitely-wrong-password"))
    with pytest.raises(PermissionError, match="Too many"):
        run(store.login("owner_one", "A-long-and-unique-Password-2026"))


def test_disabling_admin_invalidates_active_session(tmp_path):
    store = SecurityStore(str(tmp_path / "security.sqlite3"))
    run(store.initialize())
    run(store.bootstrap_owner("setup-secret", "setup-secret", "owner_one", "A-long-and-unique-Password-2026"))
    owner, _, _ = run(store.login("owner_one", "A-long-and-unique-Password-2026"))
    created = run(store.create_admin(owner, "editor_one", "Editor-Password-2026-Long", "results_editor"))
    editor, session_id, _ = run(store.login("editor_one", "Editor-Password-2026-Long"))
    run(store.update_admin(owner, created["adminId"], None, False))
    assert run(store.validate_session(session_id, editor.admin_id)) is None


def test_wrong_bootstrap_secret_is_rejected(tmp_path):
    store = SecurityStore(str(tmp_path / "security.sqlite3"))
    run(store.initialize())
    with pytest.raises(PermissionError):
        run(store.bootstrap_owner("wrong", "expected", "owner_one", "A-long-and-unique-Password-2026"))


def test_admin_can_change_own_password_and_old_session_is_revoked(tmp_path):
    store = SecurityStore(str(tmp_path / "security.sqlite3"))
    run(store.initialize())
    run(store.bootstrap_owner("setup-secret", "setup-secret", "owner_one", "A-long-and-unique-Password-2026"))
    admin, session_id, _ = run(store.login("owner_one", "A-long-and-unique-Password-2026"))
    run(store.change_own_password(admin, "A-long-and-unique-Password-2026", "A-new-and-unique-Password-2026"))
    assert run(store.validate_session(session_id, admin.admin_id)) is None
    renewed, _, _ = run(store.login("owner_one", "A-new-and-unique-Password-2026"))
    assert renewed.role == "owner"
