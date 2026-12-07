-- Add this table/indexes in the host Room Migration from its ACTUAL current version.
-- Do not assume a migration number: Phase 1-5's merged Room schema is not available here.
CREATE TABLE IF NOT EXISTS admin_audit_log (
    eventId TEXT NOT NULL PRIMARY KEY,
    actorId TEXT NOT NULL,
    actorRole TEXT NOT NULL,
    action TEXT NOT NULL,
    targetType TEXT,
    targetId TEXT,
    safeMetadataJson TEXT NOT NULL,
    createdAtEpochMillis INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS index_admin_audit_log_createdAtEpochMillis
    ON admin_audit_log(createdAtEpochMillis);
CREATE INDEX IF NOT EXISTS index_admin_audit_log_actorId
    ON admin_audit_log(actorId);
