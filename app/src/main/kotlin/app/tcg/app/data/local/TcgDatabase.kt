package app.tcg.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.room.RoomDatabase.Callback
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [CardEntity::class, CollectionItemEntity::class, CardPriceEntity::class, CardPriceObservationEntity::class, SyncBindingEntity::class, SyncOutboxEntity::class, SyncCursorEntity::class, SyncConflictEntity::class, BackupStateEntity::class, BackupGenerationEntity::class, BackupImportMarkerEntity::class, CardListEntity::class, CardListMemberEntity::class],
    version = 12,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class TcgDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao
    abstract fun collectionDao(): CollectionDao
    abstract fun cardListDao(): CardListDao

    companion object {
        val BACKUP_TRIGGERS = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("INSERT INTO backup_state (slot, treeUri, pendingRevision, savedRevision, failure, retentionWarning) VALUES (0, NULL, 0, -1, NULL, NULL)")
                installBackupTriggers(db)
            }

            override fun onOpen(db: SupportSQLiteDatabase) {
                installBackupTriggers(db)
            }
        }

        private fun installBackupTriggers(db: SupportSQLiteDatabase) {
            for (operation in listOf("INSERT", "UPDATE", "DELETE")) {
                db.execSQL("""CREATE TRIGGER IF NOT EXISTS backup_collection_${operation.lowercase()}
                    AFTER $operation ON collection_items BEGIN
                    UPDATE backup_state SET pendingRevision = pendingRevision + 1 WHERE slot = 0;
                    END""".trimIndent())
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE IF NOT EXISTS `backup_state` (
                    `slot` INTEGER NOT NULL, `treeUri` TEXT, `pendingRevision` INTEGER NOT NULL,
                    `savedRevision` INTEGER NOT NULL, `failure` TEXT, `retentionWarning` TEXT,
                    PRIMARY KEY(`slot`))""".trimIndent())
                db.execSQL("""INSERT INTO `backup_state` (`slot`, `treeUri`, `pendingRevision`, `savedRevision`, `failure`, `retentionWarning`)
                    VALUES (0, NULL, CASE WHEN EXISTS(SELECT 1 FROM collection_items) THEN 1 ELSE 0 END, -1, NULL, NULL)""".trimIndent())
                db.execSQL("""CREATE TABLE IF NOT EXISTS `backup_generations` (
                    `documentUri` TEXT NOT NULL, `treeUri` TEXT NOT NULL,
                    `sha256` TEXT NOT NULL, `createdAt` INTEGER NOT NULL,
                    PRIMARY KEY(`documentUri`))""".trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_backup_generations_treeUri_createdAt` ON `backup_generations` (`treeUri`, `createdAt`)")
                db.execSQL("""CREATE TABLE IF NOT EXISTS `backup_import_markers` (
                    `itemId` TEXT NOT NULL, `signature` TEXT NOT NULL, PRIMARY KEY(`itemId`))""".trimIndent())
                installBackupTriggers(db)
            }
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cards ADD COLUMN setTotal INTEGER")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `card_price_observations` (
                        `cardId` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        `variant` TEXT NOT NULL,
                        `currency` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `observedAt` INTEGER NOT NULL,
                        `utcDay` TEXT NOT NULL,
                        PRIMARY KEY(`cardId`, `source`, `variant`, `currency`, `utcDay`)
                    )""".trimIndent(),
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `collection_items` ADD COLUMN `revision` INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `sync_binding` (
                        `slot` INTEGER NOT NULL,
                        `identity` TEXT NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        PRIMARY KEY(`slot`)
                    )""".trimIndent(),
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `sync_outbox` (
                        `sequence` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `opId` TEXT NOT NULL,
                        `identity` TEXT NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        `itemId` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `baseRevision` INTEGER,
                        `revision` INTEGER NOT NULL,
                        `cardId` TEXT,
                        `quantity` INTEGER,
                        `condition` TEXT,
                        `variant` TEXT,
                        `pricePaidAmount` REAL,
                        `pricePaidCurrency` TEXT,
                        `addedAt` INTEGER
                    )""".trimIndent(),
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sync_outbox_opId` ON `sync_outbox` (`opId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_outbox_identity_sequence` ON `sync_outbox` (`identity`, `sequence`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `sync_cursor` (
                        `identity` TEXT NOT NULL,
                        `lastSequence` INTEGER NOT NULL,
                        PRIMARY KEY(`identity`)
                    )""".trimIndent(),
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `sync_conflict_records` (
                        `id` TEXT NOT NULL,
                        `identity` TEXT NOT NULL,
                        `sequence` INTEGER NOT NULL,
                        `itemId` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `localPayload` TEXT,
                        `remotePayload` TEXT NOT NULL,
                        `resolution` TEXT,
                        `resolutionOperationId` TEXT,
                        `resolutionOperation` TEXT,
                        `resolvedAt` INTEGER,
                        PRIMARY KEY(`id`)
                    )""".trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_conflict_records_identity` ON `sync_conflict_records` (`identity`)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sync_conflict_records` ADD COLUMN `source` TEXT NOT NULL DEFAULT 'pull'")
                db.execSQL("ALTER TABLE `sync_conflict_records` ADD COLUMN `serverConflictId` TEXT")
                db.execSQL("ALTER TABLE `sync_conflict_records` ADD COLUMN `opId` TEXT")
                db.execSQL("ALTER TABLE `sync_conflict_records` ADD COLUMN `rejectedOperation` TEXT")
                db.execSQL("ALTER TABLE `sync_conflict_records` ADD COLUMN `cloudItem` TEXT")
                db.execSQL("ALTER TABLE `sync_conflict_records` ADD COLUMN `conflictingItem` TEXT")
                db.execSQL("ALTER TABLE `sync_conflict_records` ADD COLUMN `observedHighWater` INTEGER")
                db.execSQL("ALTER TABLE `sync_conflict_records` ADD COLUMN `resolutionId` TEXT")
                db.execSQL("ALTER TABLE `sync_conflict_records` ADD COLUMN `resolutionChoice` TEXT")
                db.execSQL("ALTER TABLE `sync_conflict_records` ADD COLUMN `resolutionResult` TEXT")
                db.execSQL("ALTER TABLE `sync_conflict_records` ADD COLUMN `resolutionApplied` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE `sync_conflict_records_new` (
                        `id` TEXT NOT NULL,
                        `identity` TEXT NOT NULL,
                        `sequence` INTEGER NOT NULL,
                        `itemId` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `localPayload` TEXT,
                        `remotePayload` TEXT NOT NULL,
                        `resolution` TEXT,
                        `resolutionOperationId` TEXT,
                        `resolutionOperation` TEXT,
                        `resolvedAt` INTEGER,
                        `source` TEXT NOT NULL DEFAULT 'pull',
                        `serverConflictId` TEXT,
                        `opId` TEXT,
                        `rejectedOperation` TEXT,
                        `cloudItem` TEXT,
                        `conflictingItem` TEXT,
                        `observedHighWater` INTEGER,
                        `resolutionId` TEXT,
                        `resolutionChoice` TEXT,
                        `resolutionResult` TEXT,
                        `resolutionApplied` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )""".trimIndent(),
                )
                db.execSQL(
                    """INSERT INTO `sync_conflict_records_new` (
                        `id`, `identity`, `sequence`, `itemId`, `reason`, `localPayload`, `remotePayload`,
                        `resolution`, `resolutionOperationId`, `resolutionOperation`, `resolvedAt`, `source`,
                        `serverConflictId`, `opId`, `rejectedOperation`, `cloudItem`, `conflictingItem`,
                        `observedHighWater`, `resolutionId`, `resolutionChoice`, `resolutionResult`, `resolutionApplied`
                    ) SELECT
                        `id`, `identity`, `sequence`, `itemId`, `reason`, `localPayload`, `remotePayload`,
                        `resolution`, `resolutionOperationId`, `resolutionOperation`, `resolvedAt`, `source`,
                        `serverConflictId`, `opId`, `rejectedOperation`, `cloudItem`, `conflictingItem`,
                        `observedHighWater`, `resolutionId`, `resolutionChoice`, `resolutionResult`, `resolutionApplied`
                    FROM `sync_conflict_records`""".trimIndent(),
                )
                db.execSQL("DROP TABLE `sync_conflict_records`")
                db.execSQL("ALTER TABLE `sync_conflict_records_new` RENAME TO `sync_conflict_records`")
                db.execSQL("CREATE INDEX `index_sync_conflict_records_identity` ON `sync_conflict_records` (`identity`)")
            }
        }

        /** Card lists were built on version 8 in an unmerged branch; main reached 9 without them. */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `card_lists` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("""CREATE TABLE IF NOT EXISTS `card_list_members` (
                    `listId` TEXT NOT NULL, `cardId` TEXT NOT NULL, `addedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`listId`, `cardId`),
                    FOREIGN KEY(`listId`) REFERENCES `card_lists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)""".trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_card_list_members_cardId` ON `card_list_members` (`cardId`)")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `card_prices` ADD COLUMN `condition` TEXT")
                db.execSQL("ALTER TABLE `card_prices` ADD COLUMN `language` TEXT")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cards ADD COLUMN fallbackImageUrl TEXT")
            }
        }
    }
}
