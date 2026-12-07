from typing import Any, Literal
from pydantic import BaseModel, Field, field_validator, model_validator

ENTITY_FIELDS: dict[str, set[str]] = {
    "player": {"displayName", "freeFireUid", "mobileNumber", "archived", "createdAt", "updatedAt"},
    "record": {"recordName", "displayId", "status", "createdAt", "updatedAt", "killsWeight", "damageWeight", "survivalWeight"},
    "slot_history": {"recordId", "slotNumber", "previousPlayerId", "newPlayerId", "changedAt"},
    "match_stat": {"playerId", "recordId", "slotNumber", "kills", "damage", "survivalSeconds", "booyah", "assignedAt", "updatedAt", "statsUpdatedAt"},
    "scoring_rule": {"killsWeight", "damageWeight", "survivalWeight"},
}


class SyncChangeIn(BaseModel):
    changeId: str = Field(min_length=8, max_length=80)
    deviceId: str = Field(min_length=1, max_length=120)
    entityType: str
    entityId: str = Field(min_length=1, max_length=120)
    baseVersion: int = Field(ge=0)
    version: int = Field(gt=0)
    operation: Literal["UPSERT", "DELETE"]
    payload: dict[str, Any] = Field(default_factory=dict)
    createdAtEpochMillis: int = Field(gt=0)

    @field_validator("entityType")
    @classmethod
    def known_entity(cls, value: str) -> str:
        if value not in ENTITY_FIELDS:
            raise ValueError("Unsupported entity type")
        return value

    @model_validator(mode="after")
    def validate_change(self):
        if self.version != self.baseVersion + 1:
            raise ValueError("version must equal baseVersion + 1")
        if self.operation == "DELETE" and self.payload:
            raise ValueError("DELETE changes must have an empty payload")
        allowed = ENTITY_FIELDS[self.entityType]
        extra = set(self.payload) - allowed
        if extra:
            raise ValueError(f"Unsupported payload fields: {', '.join(sorted(extra))}")
        return self


class SyncPushRequest(BaseModel):
    deviceId: str = Field(min_length=1, max_length=120)
    changes: list[SyncChangeIn] = Field(max_length=200)

    @model_validator(mode="after")
    def matching_device(self):
        if any(change.deviceId != self.deviceId for change in self.changes):
            raise ValueError("Every change must belong to the request deviceId")
        if len({change.changeId for change in self.changes}) != len(self.changes):
            raise ValueError("Duplicate changeId in batch")
        return self
