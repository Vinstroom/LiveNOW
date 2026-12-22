package com.celllock.app

import android.app.Application
import android.content.Context
import com.celllock.app.data.local.CellLockDatabase
import com.celllock.app.data.local.DatabaseSeeder
import com.celllock.app.data.repository.AiCoachRepositoryImpl
import com.celllock.app.data.repository.DailyTaskRepositoryImpl
import com.celllock.app.data.repository.GamificationRepositoryImpl
import com.celllock.app.data.repository.GateConfigRepositoryImpl
import com.celllock.app.data.repository.GateMessageRepositoryImpl
import com.celllock.app.data.repository.LockedAppRepositoryImpl
import com.celllock.app.data.repository.ScaleRepositoryImpl
import com.celllock.app.data.repository.TaskAlarmRepositoryImpl
import com.celllock.app.domain.AppContainer
import com.celllock.app.domain.CellLockAppProvider
import com.celllock.app.domain.SessionStateProvider
import com.celllock.app.domain.repository.AiCoachRepository
import com.celllock.app.domain.repository.DailyTaskRepository
import com.celllock.app.domain.repository.GamificationRepository
import com.celllock.app.domain.repository.GateConfigRepository
import com.celllock.app.domain.repository.GateMessageRepository
import com.celllock.app.domain.repository.LockedAppRepository
import com.celllock.app.domain.repository.ScaleRepository
import com.celllock.app.domain.repository.TaskAlarmRepository
import com.celllock.app.alarms.TaskAlarmScheduler
import com.celllock.app.enforcement.SessionCoordinator
import com.celllock.app.ui.components.CelebrationSoundPlayer
import com.celllock.app.ui.components.MascotVoice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext

    val database: CellLockDatabase by lazy {
        CellLockDatabase.getInstance(appContext)
    }

    override val taskRepository: DailyTaskRepository by lazy {
        DailyTaskRepositoryImpl(database)
    }

    override val messageRepository: GateMessageRepository by lazy {
        GateMessageRepositoryImpl(database)
    }

    override val lockedAppRepository: LockedAppRepository by lazy {
        LockedAppRepositoryImpl(database)
    }

    override val gateConfigRepository: GateConfigRepository by lazy {
        GateConfigRepositoryImpl(database)
    }

    override val gamificationRepository: GamificationRepository by lazy {
        GamificationRepositoryImpl(database)
    }

    override val scaleRepository: ScaleRepository by lazy {
        ScaleRepositoryImpl(database)
    }

    override val aiCoachRepository: AiCoachRepository by lazy {
        AiCoachRepositoryImpl(database)
    }

    override val taskAlarmRepository: TaskAlarmRepository by lazy {
        TaskAlarmRepositoryImpl(database)
    }

    override val focusModeManager: com.celllock.app.focus.FocusModeManager by lazy {
        com.celllock.app.focus.FocusModeManager(appContext, database, gamificationRepository)
    }

    override val badgeManager: com.celllock.app.data.badges.BadgeManager by lazy {
        com.celllock.app.data.badges.BadgeManager(database, gamificationRepository)
    }

    override val foodManager: com.celllock.app.food.FoodManager by lazy {
        com.celllock.app.food.FoodManager(
            appContext, database, taskRepository, taskAlarmRepository,
            gamificationRepository, scaleRepository, aiCoachRepository
        )
    }

    override val usageTracker: com.celllock.app.usage.UsageTracker by lazy {
        com.celllock.app.usage.UsageTracker(appContext, database)
    }

    override val sessionCoordinator: SessionStateProvider by lazy {
        SessionCoordinator(
            context = appContext,
            lockedAppRepository = lockedAppRepository,
            gamificationRepository = gamificationRepository
        )
    }
}

class CellLockApplication : Application(), CellLockAppProvider {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val defaultContainer: DefaultAppContainer by lazy {
        DefaultAppContainer(this)
    }

    override val appContainer: AppContainer
        get() = defaultContainer

    override fun onCreate() {
        super.onCreate()
        CelebrationSoundPlayer.warmUp(this)
        MascotVoice.warmUp(this)
        applicationScope.launch {
            DatabaseSeeder.seedIfEmpty(defaultContainer.database)
            com.celllock.app.food.ProfilePreset.applyOnce(this@CellLockApplication, defaultContainer)
            com.celllock.app.alarms.RoutinePreset.applyOnce(this@CellLockApplication, defaultContainer)
            // Re-arm every recurring alarm (covers app updates, force-stops and clock changes).
            TaskAlarmScheduler.rescheduleAll(this@CellLockApplication, defaultContainer.taskAlarmRepository)
        }
        // Resume a Focus Mode block that was running when the process died.
        defaultContainer.focusModeManager.restore()
        // Badges unlock on their own whenever any metric moves.
        defaultContainer.badgeManager.startAutoEvaluation(applicationScope)
        // Screen time of every app (needs "Acceso al uso").
        defaultContainer.usageTracker.syncAsync()
    }
}
