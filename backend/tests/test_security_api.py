import os
from pathlib import Path

import pytest
from fastapi.testclient import TestClient

# The test runner supplies isolated database paths through environment variables.
os.environ.setdefault("REQUIRE_HTTPS", "false")
os.environ["ALLOWED_HOSTS"] = "testserver"
os.environ.setdefault("SECURITY_JWT_SECRET", "local-api-tests-secret-that-is-long-enough-123")
os.environ.setdefault("ZULFIQAR_SETUP_TOKEN", "one-time-test-setup-secret")
os.environ.setdefault("ZULFIQAR_ADMIN_TOKEN", "")

from app.main import app  # noqa: E402


@pytest.fixture
def api_client(tmp_path, monkeypatch):
    monkeypatch.setenv("SYNC_GATEWAY_DB", str(tmp_path / "sync.sqlite3"))
    monkeypatch.setenv("ADMIN_SECURITY_DB", str(tmp_path / "security.sqlite3"))
    monkeypatch.setenv("REQUIRE_HTTPS", "false")
    monkeypatch.setenv("ZULFIQAR_SETUP_TOKEN", "one-time-test-setup-secret")
    monkeypatch.setenv("SECURITY_JWT_SECRET", "local-api-tests-secret-that-is-long-enough-123")
    with TestClient(app, base_url="http://testserver") as client:
        yield client


def test_api_bootstrap_login_and_role_enforcement(api_client):
    setup = api_client.post(
        "/v1/security/bootstrap",
        headers={"X-Setup-Token": "one-time-test-setup-secret"},
        json={"username": "owner_one", "password": "A-long-and-unique-Password-2026"},
    )
    assert setup.status_code == 200

    login = api_client.post("/v1/security/login", json={
        "username": "owner_one", "password": "A-long-and-unique-Password-2026"
    })
    assert login.status_code == 200
    owner_token = login.json()["accessToken"]
    owner_headers = {"Authorization": f"Bearer {owner_token}"}

    create = api_client.post("/v1/security/admins", headers=owner_headers, json={
        "username": "results_one", "password": "Results-Editor-Password-2026", "role": "results_editor"
    })
    assert create.status_code == 200

    editor_login = api_client.post("/v1/security/login", json={
        "username": "results_one", "password": "Results-Editor-Password-2026"
    })
    editor_headers = {"Authorization": f"Bearer {editor_login.json()['accessToken']}"}

    assert api_client.get("/v1/security/me", headers=editor_headers).json()["role"] == "results_editor"
    assert api_client.get("/v1/security/admins", headers=editor_headers).status_code == 403
    assert api_client.post("/v1/sync/retry", headers=editor_headers).status_code == 403
    assert api_client.get("/v1/security/audit", headers=editor_headers).status_code == 403
    assert api_client.get("/v1/security/audit", headers=owner_headers).status_code == 200


def test_api_password_change_revokes_old_token(api_client):
    setup = api_client.post(
        "/v1/security/bootstrap",
        headers={"X-Setup-Token": "one-time-test-setup-secret"},
        json={"username": "owner_two", "password": "Another-long-unique-Password-2026"},
    )
    assert setup.status_code == 200, setup.text
    login = api_client.post("/v1/security/login", json={
        "username": "owner_two", "password": "Another-long-unique-Password-2026"
    })
    assert login.status_code == 200, login.text
    token = login.json()["accessToken"]
    headers = {"Authorization": f"Bearer {token}"}
    changed = api_client.post("/v1/security/me/password", headers=headers, json={
        "currentPassword": "Another-long-unique-Password-2026",
        "newPassword": "Changed-password-is-long-2026"
    })
    assert changed.status_code == 200
    assert api_client.get("/v1/security/me", headers=headers).status_code == 401


def test_bootstrap_rejects_wrong_setup_secret(api_client):
    response = api_client.post(
        "/v1/security/bootstrap",
        headers={"X-Setup-Token": "wrong"},
        json={"username": "owner_three", "password": "A-third-long-unique-Password-2026"},
    )
    assert response.status_code == 401


def test_sync_conflict_snapshot_is_admin_only_and_returns_latest_change(api_client):
    setup = api_client.post(
        "/v1/security/bootstrap",
        headers={"X-Setup-Token": "one-time-test-setup-secret"},
        json={"username": "snapshot_owner", "password": "Snapshot-owner-password-2026"},
    )
    assert setup.status_code == 200
    login = api_client.post("/v1/security/login", json={
        "username": "snapshot_owner", "password": "Snapshot-owner-password-2026"
    })
    owner_headers = {"Authorization": f"Bearer {login.json()['accessToken']}"}

    first = {
        "changeId": "snapshot-change-1", "deviceId": "device-one",
        "entityType": "player", "entityId": "player-1", "baseVersion": 0, "version": 1,
        "operation": "UPSERT", "payload": {
            "displayName": "Player One", "freeFireUid": "123456789",
            "mobileNumber": "03001234567", "archived": False,
            "createdAt": 1765000000000, "updatedAt": 1765000000000
        }, "createdAtEpochMillis": 1765000000000
    }
    pushed = api_client.post("/v1/sync/push", headers=owner_headers, json={
        "deviceId": "device-one", "changes": [first]
    })
    assert pushed.status_code == 200, pushed.text

    conflict = dict(first)
    conflict.update({
        "changeId": "snapshot-change-2", "deviceId": "device-two",
        "baseVersion": 0, "version": 1,
        "payload": first["payload"] | {"displayName": "Other Local Name"}
    })
    rejected = api_client.post("/v1/sync/push", headers=owner_headers, json={
        "deviceId": "device-two", "changes": [conflict]
    })
    assert rejected.status_code == 200
    assert len(rejected.json()["conflicts"]) == 1

    snapshot = api_client.get("/v1/sync/entity/player/player-1", headers=owner_headers)
    assert snapshot.status_code == 200
    assert snapshot.json()["version"] == 1
    assert snapshot.json()["change"]["payload"]["displayName"] == "Player One"

    editor = api_client.post("/v1/security/admins", headers=owner_headers, json={
        "username": "snapshot_editor", "password": "Snapshot-editor-password-2026", "role": "results_editor"
    })
    assert editor.status_code == 200
    editor_login = api_client.post("/v1/security/login", json={
        "username": "snapshot_editor", "password": "Snapshot-editor-password-2026"
    })
    editor_headers = {"Authorization": f"Bearer {editor_login.json()['accessToken']}"}
    assert api_client.get("/v1/sync/entity/player/player-1", headers=editor_headers).status_code == 403
