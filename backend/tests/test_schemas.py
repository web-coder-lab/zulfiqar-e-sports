import pytest
from pydantic import ValidationError
from app.schemas import SyncChangeIn, SyncPushRequest


def make_change(**overrides):
    data = {
        "changeId": "change-000001",
        "deviceId": "admin-phone-1",
        "entityType": "match_stat",
        "entityId": "stat-1",
        "baseVersion": 0,
        "version": 1,
        "operation": "UPSERT",
        "payload": {"playerId": "p1", "recordId": "r1", "kills": 7, "damage": 1200, "survivalSeconds": 800, "booyah": False},
        "createdAtEpochMillis": 1765000000000,
    }
    data.update(overrides)
    return data


def test_valid_change_is_accepted():
    change = SyncChangeIn.model_validate(make_change())
    assert change.version == 1


def test_version_must_increment_by_one():
    with pytest.raises(ValidationError):
        SyncChangeIn.model_validate(make_change(baseVersion=4, version=8))


def test_financial_payload_fields_are_rejected():
    payload = make_change()["payload"] | {"contributionAmount": 25.0}
    with pytest.raises(ValidationError):
        SyncChangeIn.model_validate(make_change(payload=payload))


def test_unknown_entity_is_rejected():
    with pytest.raises(ValidationError):
        SyncChangeIn.model_validate(make_change(entityType="payout"))


def test_device_mismatch_in_batch_is_rejected():
    item = make_change()
    item["deviceId"] = "other-device"
    with pytest.raises(ValidationError):
        SyncPushRequest.model_validate({"deviceId": "admin-phone-1", "changes": [item]})


def test_delete_requires_empty_payload():
    with pytest.raises(ValidationError):
        SyncChangeIn.model_validate(make_change(operation="DELETE"))
