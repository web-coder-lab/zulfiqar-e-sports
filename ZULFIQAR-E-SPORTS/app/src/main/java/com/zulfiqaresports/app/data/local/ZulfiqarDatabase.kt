package com.zulfiqaresports.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PlayerEntity::class,
        RecordEntity::class,
        RecordPlayerSlotEntity::class,
        RecordSlotHistoryEntity::class,
        ScoringSettingsEntity::class,
        com.zulfiqaresports.app.sync.data.SyncQueueEntity::class,
        com.zulfiqaresports.app.security.audit.AdminAuditLogEntity::class,
        com.zulfiqaresports.app.sync.data.SyncEntityVersionEntity::class,
        com.zulfiqaresports.app.sync.data.SyncMetadataEntity::class
    ],
    version = 7,
    exportSchema = true
)
abstract class ZulfiqarDatabase : RoomDatabase() {
    abstract fun playerDao(): PlayerDao
    abstract fun recordDao(): RecordDao
    abstract fun scoringSettingsDao(): ScoringSettingsDao
    abstract fun syncQueueDao(): com.zulfiqaresports.app.sync.data.SyncQueueDao
    abstract fun adminAuditLogDao(): com.zulfiqaresports.app.security.audit.AdminAuditLogDao
    abstract fun syncStateDao(): com.zulfiqaresports.app.sync.data.SyncStateDao

    companion object {
        @Volatile
        private var INSTANCE: ZulfiqarDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `records` (
                        `id` TEXT NOT NULL,
                        `display_id` TEXT NOT NULL,
                        `record_name` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_records_display_id` ON `records` (`display_id`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `record_player_slots` (
                        `record_id` TEXT NOT NULL,
                        `slot_number` INTEGER NOT NULL,
                        `player_id` TEXT,
                        `assigned_at` INTEGER,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`record_id`, `slot_number`),
                        FOREIGN KEY(`record_id`) REFERENCES `records`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`player_id`) REFERENCES `players`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_record_player_slots_record_id_player_id` ON `record_player_slots` (`record_id`, `player_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_record_player_slots_player_id` ON `record_player_slots` (`player_id`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `record_slot_history` (
                        `id` TEXT NOT NULL,
                        `record_id` TEXT NOT NULL,
                        `slot_number` INTEGER NOT NULL,
                        `previous_player_id` TEXT,
                        `new_player_id` TEXT,
                        `changed_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`record_id`) REFERENCES `records`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`previous_player_id`) REFERENCES `players`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                        FOREIGN KEY(`new_player_id`) REFERENCES `players`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_record_slot_history_record_id_slot_number_changed_at` ON `record_slot_history` (`record_id`, `slot_number`, `changed_at`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_record_slot_history_previous_player_id` ON `record_slot_history` (`previous_player_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_record_slot_history_new_player_id` ON `record_slot_history` (`new_player_id`)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `record_player_slots` ADD COLUMN `kills` INTEGER")
                db.execSQL("ALTER TABLE `record_player_slots` ADD COLUMN `damage` INTEGER")
                db.execSQL("ALTER TABLE `record_player_slots` ADD COLUMN `survival_seconds` INTEGER")
                db.execSQL("ALTER TABLE `record_player_slots` ADD COLUMN `booyah` INTEGER")
                db.execSQL("ALTER TABLE `record_player_slots` ADD COLUMN `stats_updated_at` INTEGER")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `records` ADD COLUMN `kills_weight` INTEGER NOT NULL DEFAULT 50")
                db.execSQL("ALTER TABLE `records` ADD COLUMN `damage_weight` INTEGER NOT NULL DEFAULT 30")
                db.execSQL("ALTER TABLE `records` ADD COLUMN `survival_weight` INTEGER NOT NULL DEFAULT 20")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `scoring_settings` (
                        `id` TEXT NOT NULL,
                        `kills_weight` INTEGER NOT NULL,
                        `damage_weight` INTEGER NOT NULL,
                        `survival_weight` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO `scoring_settings` (`id`, `kills_weight`, `damage_weight`, `survival_weight`, `updated_at`) VALUES ('default', 50, 30, 20, CAST(strftime('%s','now') AS INTEGER) * 1000)"
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `sync_queue` (
                        `changeId` TEXT NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `entityId` TEXT NOT NULL,
                        `baseVersion` INTEGER NOT NULL,
                        `version` INTEGER NOT NULL,
                        `operation` TEXT NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `createdAtEpochMillis` INTEGER NOT NULL,
                        `state` TEXT NOT NULL,
                        `lastError` TEXT,
                        PRIMARY KEY(`changeId`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_queue_state_createdAtEpochMillis` ON `sync_queue` (`state`, `createdAtEpochMillis`)")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `admin_audit_log` (
                        `eventId` TEXT NOT NULL,
                        `actorId` TEXT NOT NULL,
                        `actorRole` TEXT NOT NULL,
                        `action` TEXT NOT NULL,
                        `targetType` TEXT,
                        `targetId` TEXT,
                        `safeMetadataJson` TEXT NOT NULL,
                        `createdAtEpochMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`eventId`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_admin_audit_log_createdAtEpochMillis` ON `admin_audit_log` (`createdAtEpochMillis`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_admin_audit_log_actorId` ON `admin_audit_log` (`actorId`)")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `sync_entity_versions` (
                        `entityType` TEXT NOT NULL,
                        `entityId` TEXT NOT NULL,
                        `version` INTEGER NOT NULL,
                        PRIMARY KEY(`entityType`, `entityId`)
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `sync_metadata` (
                        `key` TEXT NOT NULL,
                        `value` INTEGER NOT NULL,
                        PRIMARY KEY(`key`)
                    )
                """.trimIndent())
            }
        }

        fun getInstance(context: Context): ZulfiqarDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZulfiqarDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        private const val DATABASE_NAME = "zfq_local_database.db"
    }
}
