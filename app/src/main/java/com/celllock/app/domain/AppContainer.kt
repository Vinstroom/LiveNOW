package com.celllock.app.domain

import com.celllock.app.domain.model.ActiveSessionState
import com.celllock.app.domain.model.LockedApp
import com.celllock.app.domain.repository.AiCoachRepository
import com.celllock.app.domain.repository.DailyTaskRepository
import com.celllock.app.domain.repository.GamificationRepository
import com.celllock.app.domain.repository.GateConfigRepository
import com.celllock.app.domain.repository.GateMessageRepository
import com.celllock.app.domain.repository.LockedAppRepository
import com.celllock.app.domain.repository.ScaleRepository
import com.celllock.app.domain.repository.TaskAlarmRepository
import kotlinx.coroutines.flow.StateFlow

interface SessionStateProvider {
    val activeSession: StateFlow<ActiveSessionState?>
    fun startUnlockedSession(app: LockedApp)
    fun endActiveSession()
    fun markAppResisted(packageName: String)
    fun isAppCurrentlyUnlocked(packageName: String): Boolean
}

interface AppContainer {
    val taskRepository: DailyTaskRepository
    val messageRepository: GateMessageRepository
    val lockedAppRepository: LockedAppRepository
    val gateConfigRepository: GateConfigRepository
    val gamificationRepository: GamificationRepository
    val scaleRepository: ScaleRepository
    val aiCoachRepository: AiCoachRepository
    val taskAlarmRepository: TaskAlarmRepository
    val sessionCoordinator: SessionStateProvider
    val focusModeManager: com.celllock.app.focus.FocusModeManager
    val badgeManager: com.celllock.app.data.badges.BadgeManager
    val foodManager: com.celllock.app.food.FoodManager
    val usageTracker: com.celllock.app.usage.UsageTracker
}

interface CellLockAppProvider {
    val appContainer: AppContainer
}
