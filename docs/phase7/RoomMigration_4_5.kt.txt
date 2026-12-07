// Add this migration to the host app's Room database builder.
// Phase 1-5 database source was not available here, so confirm the current version
// and table names before applying this migration.
val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS sync_queue (
                changeId TEXT NOT NULL PRIMARY KEY,
                deviceId TEXT NOT NULL,
                entityType TEXT NOT NULL,
                entityId TEXT NOT NULL,
                baseVersion INTEGER NOT NULL,
                version INTEGER NOT NULL,
                operation TEXT NOT NULL,
                payloadJson TEXT NOT NULL,
                createdAtEpochMillis INTEGER NOT NULL,
                state TEXT NOT NULL,
                lastError TEXT
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_sync_queue_state_createdAtEpochMillis ON sync_queue(state, createdAtEpochMillis)")
    }
}
