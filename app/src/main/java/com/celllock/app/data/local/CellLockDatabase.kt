package com.celllock.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DailyTaskEntity::class,
        DailyTaskCompletionEntity::class,
        DailyTaskXpClaimEntity::class,
        GateMessageEntity::class,
        LockedAppEntity::class,
        DailyAppUsageEntity::class,
        AppSessionLogEntity::class,
        GateConfigEntity::class,
        UserProgressEntity::class,
        AchievementEntity::class,
        BodyProfileEntity::class,
        WeightRecordEntity::class,
        AiCoachConfigEntity::class,
        AiCoachInsightEntity::class,
        CoachChatMessageEntity::class,
        TaskAlarmEntity::class,
        TaskAlarmLogEntity::class,
        TaskProgressEntryEntity::class,
        FocusSessionEntity::class,
        BadgeUnlockEntity::class,
        MealEntity::class,
        MealItemEntity::class,
        AppUsageDailyEntity::class,
        UsageDaySummaryEntity::class
    ],
    version = 12,
    exportSchema = false
)
abstract class CellLockDatabase : RoomDatabase() {
    abstract fun dailyTaskDao(): DailyTaskDao
    abstract fun gateMessageDao(): GateMessageDao
    abstract fun lockedAppDao(): LockedAppDao
    abstract fun gateConfigDao(): GateConfigDao
    abstract fun gamificationDao(): GamificationDao
    abstract fun scaleDao(): ScaleDao
    abstract fun aiCoachDao(): AiCoachDao
    abstract fun taskAlarmDao(): TaskAlarmDao
    abstract fun focusDao(): FocusDao
    abstract fun badgeDao(): BadgeDao
    abstract fun foodDao(): FoodDao
    abstract fun usageDao(): UsageDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_task_xp_claims` (
                        `taskId` INTEGER NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `claimedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`taskId`, `dateKey`),
                        FOREIGN KEY(`taskId`) REFERENCES `daily_tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_daily_task_xp_claims_dateKey` ON `daily_task_xp_claims` (`dateKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_daily_task_xp_claims_taskId` ON `daily_task_xp_claims` (`taskId`)"
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `daily_task_xp_claims` (`taskId`, `dateKey`, `claimedAtMillis`)
                    SELECT `taskId`, `dateKey`, `completedAtMillis` FROM `daily_task_completions`
                    """.trimIndent()
                )
                db.execSQL(
                    "ALTER TABLE `app_session_logs` ADD COLUMN `xpAwarded` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `daily_tasks` ADD COLUMN `isWeighInTask` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `body_profile` (
                        `id` INTEGER NOT NULL,
                        `heightCm` REAL NOT NULL,
                        `age` INTEGER NOT NULL,
                        `isMale` INTEGER NOT NULL,
                        `isAthlete` INTEGER NOT NULL,
                        `targetWeightKg` REAL,
                        `pairedScaleMac` TEXT NOT NULL,
                        `pairedScaleName` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `weight_records` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `weightKg` REAL NOT NULL,
                        `impedanceOhm` REAL NOT NULL,
                        `bodyFatPercent` REAL NOT NULL,
                        `muscleMassKg` REAL NOT NULL,
                        `musclePercent` REAL NOT NULL,
                        `waterPercent` REAL NOT NULL,
                        `boneMassKg` REAL NOT NULL,
                        `bmi` REAL NOT NULL,
                        `visceralFat` INTEGER NOT NULL,
                        `bmrKcal` INTEGER NOT NULL,
                        `source` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_weight_records_dateKey` ON `weight_records` (`dateKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_weight_records_timestampMillis` ON `weight_records` (`timestampMillis`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_coach_config` (
                        `id` INTEGER NOT NULL,
                        `mistralApiKey` TEXT NOT NULL,
                        `modelId` TEXT NOT NULL,
                        `mascotName` TEXT NOT NULL,
                        `showMascotOnGate` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_coach_insights` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        `message` TEXT NOT NULL,
                        `mood` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `coach_chat_messages` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `isUser` INTEGER NOT NULL,
                        `text` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `task_alarms` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `taskId` INTEGER NOT NULL,
                        `hour` INTEGER NOT NULL,
                        `minute` INTEGER NOT NULL,
                        `daysMask` INTEGER NOT NULL,
                        `promptText` TEXT NOT NULL,
                        `snoozeMinutes` INTEGER NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        FOREIGN KEY(`taskId`) REFERENCES `daily_tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_task_alarms_taskId` ON `task_alarms` (`taskId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `task_alarm_logs` (
                        `alarmId` INTEGER NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `taskId` INTEGER NOT NULL,
                        `response` TEXT NOT NULL,
                        `respondedAtMillis` INTEGER NOT NULL,
                        `snoozeCount` INTEGER NOT NULL,
                        PRIMARY KEY(`alarmId`, `dateKey`),
                        FOREIGN KEY(`alarmId`) REFERENCES `task_alarms`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_task_alarm_logs_dateKey` ON `task_alarm_logs` (`dateKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_task_alarm_logs_alarmId` ON `task_alarm_logs` (`alarmId`)"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `daily_tasks` ADD COLUMN `targetAmount` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `daily_tasks` ADD COLUMN `stepAmount` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `daily_tasks` ADD COLUMN `unit` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `task_alarms` ADD COLUMN `amount` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `task_progress_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `taskId` INTEGER NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `amount` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `alarmId` INTEGER,
                        FOREIGN KEY(`taskId`) REFERENCES `daily_tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_task_progress_entries_taskId` ON `task_progress_entries` (`taskId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_task_progress_entries_dateKey` ON `task_progress_entries` (`dateKey`)"
                )
            }
        }

        /** The mascot is called "Meek" now: rename the old default name, keep custom names. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE `ai_coach_config` SET `mascotName` = 'Meek' WHERE `mascotName` = 'Bit' OR `mascotName` = ''")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `focus_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `startedAtMillis` INTEGER NOT NULL,
                        `endedAtMillis` INTEGER NOT NULL,
                        `plannedMinutes` INTEGER NOT NULL,
                        `completed` INTEGER NOT NULL,
                        `xpDelta` INTEGER NOT NULL,
                        `dateKey` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `badge_unlocks` (
                        `categoryId` TEXT NOT NULL,
                        `level` INTEGER NOT NULL,
                        `unlockedAtMillis` INTEGER NOT NULL,
                        `xpAwarded` INTEGER NOT NULL,
                        `seen` INTEGER NOT NULL,
                        PRIMARY KEY(`categoryId`, `level`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `task_alarms` ADD COLUMN `soundUri` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `task_alarms` ADD COLUMN `soundTitle` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `daily_tasks` ADD COLUMN `mealType` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `body_profile` ADD COLUMN `birthDate` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `meals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`dateKey` TEXT NOT NULL, `mealType` TEXT NOT NULL, `loggedAtMillis` INTEGER NOT NULL, " +
                        "`rawText` TEXT NOT NULL, `comment` TEXT NOT NULL, `aiParsed` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_meals_dateKey` ON `meals` (`dateKey`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `meal_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`mealId` INTEGER NOT NULL, `name` TEXT NOT NULL, `quantity` REAL NOT NULL, `unit` TEXT NOT NULL, " +
                        "`grams` REAL NOT NULL, `kcal` REAL NOT NULL, `protein` REAL NOT NULL, `carbs` REAL NOT NULL, " +
                        "`fat` REAL NOT NULL, `sugar` REAL NOT NULL, `fiber` REAL NOT NULL, `recognized` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`mealId`) REFERENCES `meals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_meal_items_mealId` ON `meal_items` (`mealId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `app_usage_daily` (`dateKey` TEXT NOT NULL, `packageName` TEXT NOT NULL, " +
                        "`appName` TEXT NOT NULL, `category` TEXT NOT NULL, `foregroundMs` INTEGER NOT NULL, " +
                        "`launches` INTEGER NOT NULL, PRIMARY KEY(`dateKey`, `packageName`))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_app_usage_daily_dateKey` ON `app_usage_daily` (`dateKey`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `usage_day_summary` (`dateKey` TEXT NOT NULL, `totalMs` INTEGER NOT NULL, " +
                        "`unlocks` INTEGER NOT NULL, `launches` INTEGER NOT NULL, `hourlyCsv` TEXT NOT NULL, " +
                        "`syncedAtMillis` INTEGER NOT NULL, PRIMARY KEY(`dateKey`))"
                )
            }
        }

        /** The old default model ID doesn't exist on Mistral (HTTP 400 "Invalid model"). */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "UPDATE `ai_coach_config` SET `modelId` = 'mistral-small-latest' " +
                        "WHERE `modelId` LIKE 'deepseek%' OR TRIM(`modelId`) = ''"
                )
            }
        }

        /** Switch everyone to Mistral 5 Flash (falls back to small automatically if unavailable). */
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "UPDATE `ai_coach_config` SET `modelId` = 'mistral-5-flash' " +
                        "WHERE `modelId` IN ('mistral-small-latest', '') OR `modelId` LIKE 'deepseek%'"
                )
            }
        }

        /** Vitamins and minerals per meal item. */
        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `meal_items` ADD COLUMN `micros` TEXT NOT NULL DEFAULT ''")
            }
        }

        @Volatile
        private var INSTANCE: CellLockDatabase? = null

        fun getInstance(context: Context): CellLockDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CellLockDatabase::class.java,
                    "cell_lock.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
