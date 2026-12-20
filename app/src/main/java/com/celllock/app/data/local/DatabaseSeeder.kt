package com.celllock.app.data.local

import androidx.room.withTransaction

object DatabaseSeeder {

    suspend fun seedIfEmpty(db: CellLockDatabase) {
        db.withTransaction {
            val taskDao = db.dailyTaskDao()
            if (taskDao.count() == 0) {
                taskDao.insertAll(defaultTasks)
            } else if (taskDao.getWeighInTask() == null) {
                taskDao.insert(weighInDailyTask)
            }

            val scaleDao = db.scaleDao()
            if (scaleDao.getProfile() == null) {
                scaleDao.upsertProfile(BodyProfileEntity())
            }

            val aiDao = db.aiCoachDao()
            if (aiDao.getConfig() == null) {
                aiDao.upsertConfig(AiCoachConfigEntity())
            }

            val messageDao = db.gateMessageDao()
            if (messageDao.count() == 0) {
                messageDao.insertAll(defaultMessages)
            }

            val configDao = db.gateConfigDao()
            if (configDao.get() == null) {
                configDao.upsert(defaultGateConfig)
            }

            val gamificationDao = db.gamificationDao()
            if (gamificationDao.getProgress() == null) {
                gamificationDao.upsertProgress(defaultUserProgress)
            }

            if (gamificationDao.countAchievements() == 0) {
                gamificationDao.insertAchievementsIgnore(defaultAchievements)
            }
        }
    }

    private val weighInDailyTask = DailyTaskEntity(
        title = "Pesarme en la balanza",
        description = "Subite a tu balanza OKOK para registrar peso y masa muscular.",
        xpReward = 25,
        orderIndex = 0,
        isEnabled = true,
        isWeighInTask = true
    )

    private val defaultTasks = listOf(
        weighInDailyTask,
        DailyTaskEntity(
            title = "Tomar un vaso de agua",
            description = "Hidratate antes de seguir con el celular.",
            xpReward = 15,
            orderIndex = 1,
            isEnabled = true
        ),
        DailyTaskEntity(
            title = "Revisar mi prioridad #1 del día",
            description = "Recordá cuál es tu meta más importante hoy.",
            xpReward = 20,
            orderIndex = 2,
            isEnabled = true
        ),
        DailyTaskEntity(
            title = "Hacer 15 min sin distracciones",
            description = "Completá un bloque corto de foco real.",
            xpReward = 25,
            orderIndex = 3,
            isEnabled = true
        )
    )

    private val defaultMessages = listOf(
        GateMessageEntity(
            text = "¿De verdad necesitás abrir esta app ahora mismo? Respirá hondo.",
            waitSeconds = 5,
            orderIndex = 0,
            isEnabled = true
        ),
        GateMessageEntity(
            text = "Pensá en tu objetivo de hoy. Si cerrás la app ahora ganás +25 XP.",
            waitSeconds = 8,
            orderIndex = 1,
            isEnabled = true
        )
    )

    private val defaultGateConfig = GateConfigEntity(
        id = 1,
        isPasswordEnabled = false,
        passwordRepeatCount = 2,
        requireAllTasksToContinue = false,
        strictDailyLimit = true,
        defaultMessageWaitSeconds = 5
    )

    private val defaultUserProgress = UserProgressEntity(
        id = 1,
        xp = 0,
        level = 1,
        currentStreakDays = 0,
        bestStreakDays = 0,
        lastActiveDate = "",
        totalResistedOpens = 0,
        totalTasksCompleted = 0,
        totalSessionsCompleted = 0
    )

    private val defaultAchievements = listOf(
        AchievementEntity(
            id = "first_resist",
            title = "Primer Escudo",
            description = "Resististe tu primera apertura impulsiva.",
            iconName = "shield",
            xpBonus = 50,
            isUnlocked = false
        ),
        AchievementEntity(
            id = "resist_5",
            title = "Mente de Acero",
            description = "Resististe 5 aperturas de apps bloqueadas.",
            iconName = "bolt",
            xpBonus = 100,
            isUnlocked = false
        ),
        AchievementEntity(
            id = "resist_20",
            title = "Maestro del Foco",
            description = "Resististe 20 aperturas impulsivas.",
            iconName = "trophy",
            xpBonus = 250,
            isUnlocked = false
        ),
        AchievementEntity(
            id = "first_task",
            title = "Primer Paso",
            description = "Completaste tu primera tarea diaria.",
            iconName = "check_circle",
            xpBonus = 30,
            isUnlocked = false
        ),
        AchievementEntity(
            id = "tasks_10",
            title = "Imparable",
            description = "Completaste 10 tareas diarias.",
            iconName = "star",
            xpBonus = 120,
            isUnlocked = false
        ),
        AchievementEntity(
            id = "streak_3",
            title = "Racha de Fuego",
            description = "Mantuviste una racha activa de 3 días seguidos.",
            iconName = "local_fire_department",
            xpBonus = 150,
            isUnlocked = false
        )
    )
}
