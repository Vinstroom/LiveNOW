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
        CoachChatMessageEntity::class
    ],
    version = 3,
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

        @Volatile
        private var INSTANCE: CellLockDatabase? = null

        fun getInstance(context: Context): CellLockDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CellLockDatabase::class.java,
                    "cell_lock.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
