package com.celllock.app.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.core.app.NotificationManagerCompat
import com.celllock.app.ai.CoachTelemetrySnapshot
import com.celllock.app.alarms.TaskAlarmNotifier
import com.celllock.app.alarms.TaskAlarmScheduler
import com.celllock.app.ai.MistralCoachClient
import com.celllock.app.ai.MistralResult
import com.celllock.app.domain.AppContainer
import com.celllock.app.domain.SessionStateProvider
import com.celllock.app.domain.model.Achievement
import com.celllock.app.domain.model.ActiveSessionState
import com.celllock.app.domain.model.AiCoachConfig
import com.celllock.app.domain.model.AiCoachInsight
import com.celllock.app.domain.model.BodyProfile
import com.celllock.app.domain.model.CoachChatMessage
import com.celllock.app.domain.model.DailyTask
import com.celllock.app.domain.model.DateUtils
import com.celllock.app.domain.model.GateConfig
import com.celllock.app.domain.model.GateMessage
import com.celllock.app.domain.model.InstalledAppInfo
import com.celllock.app.domain.model.LockedApp
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.domain.model.TaskAlarm
import com.celllock.app.domain.model.UserProgress
import com.celllock.app.domain.model.WeightRecord
import com.celllock.app.domain.repository.AiCoachRepository
import com.celllock.app.domain.repository.DailyTaskRepository
import com.celllock.app.domain.repository.GamificationRepository
import com.celllock.app.domain.repository.GateConfigRepository
import com.celllock.app.domain.repository.GateMessageRepository
import com.celllock.app.domain.repository.LockedAppRepository
import com.celllock.app.domain.repository.ScaleRepository
import com.celllock.app.domain.repository.TaskAlarmRepository
import com.celllock.app.enforcement.PermissionHelper
import com.celllock.app.enforcement.PermissionStatus
import com.celllock.app.scale.BleScaleScanState
import com.celllock.app.scale.BodyCompositionCalculator
import com.celllock.app.scale.OkokBleScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CellLockViewModelFactory(
    private val appContext: Context,
    private val appContainer: AppContainer
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(
                gamificationRepository = appContainer.gamificationRepository,
                taskRepository = appContainer.taskRepository,
                lockedAppRepository = appContainer.lockedAppRepository,
                scaleRepository = appContainer.scaleRepository,
                aiCoachRepository = appContainer.aiCoachRepository,
                sessionCoordinator = appContainer.sessionCoordinator,
                extraContext = { coachExtraContext() }
            ) as T

            modelClass.isAssignableFrom(TasksViewModel::class.java) -> TasksViewModel(
                taskRepository = appContainer.taskRepository,
                gateConfigRepository = appContainer.gateConfigRepository,
                gamificationRepository = appContainer.gamificationRepository,
                alarmRepository = appContainer.taskAlarmRepository
            ) as T

            modelClass.isAssignableFrom(AlarmsViewModel::class.java) -> AlarmsViewModel(
                appContext = appContext.applicationContext,
                alarmRepository = appContainer.taskAlarmRepository,
                taskRepository = appContainer.taskRepository
            ) as T

            modelClass.isAssignableFrom(MessagesViewModel::class.java) -> MessagesViewModel(
                messageRepository = appContainer.messageRepository,
                gateConfigRepository = appContainer.gateConfigRepository
            ) as T

            modelClass.isAssignableFrom(AppsViewModel::class.java) -> AppsViewModel(
                lockedAppRepository = appContainer.lockedAppRepository
            ) as T

            modelClass.isAssignableFrom(ScaleViewModel::class.java) -> ScaleViewModel(
                appContext = appContext.applicationContext,
                scaleRepository = appContainer.scaleRepository,
                taskRepository = appContainer.taskRepository,
                gamificationRepository = appContainer.gamificationRepository
            ) as T

            modelClass.isAssignableFrom(CoachViewModel::class.java) -> CoachViewModel(
                aiCoachRepository = appContainer.aiCoachRepository,
                gamificationRepository = appContainer.gamificationRepository,
                taskRepository = appContainer.taskRepository,
                lockedAppRepository = appContainer.lockedAppRepository,
                scaleRepository = appContainer.scaleRepository,
                extraContext = { coachExtraContext() }
            ) as T

            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(
                gateConfigRepository = appContainer.gateConfigRepository,
                gamificationRepository = appContainer.gamificationRepository,
                aiCoachRepository = appContainer.aiCoachRepository
            ) as T

            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }

    private suspend fun coachExtraContext(): String = buildString {
        runCatching { appendLine(appContainer.foodManager.coachContext()) }
        runCatching { appendLine(appContainer.usageTracker.coachContext()) }
    }
}

// ---------- Home (All-in-One Dashboard) ----------

data class HomeUiState(
    val progress: UserProgress = UserProgress(),
    val xpCurrentLevelFloor: Int = 0,
    val xpNextLevelTarget: Int = 100,
    val xpProgressFraction: Float = 0f,
    val tasks: List<DailyTask> = emptyList(),
    val lockedApps: List<LockedApp> = emptyList(),
    val activeSession: ActiveSessionState? = null,
    val weightRecords: List<WeightRecord> = emptyList(),
    val bodyProfile: BodyProfile = BodyProfile(),
    val aiConfig: AiCoachConfig = AiCoachConfig(),
    val latestInsight: AiCoachInsight? = null,
    val isRefreshingInsight: Boolean = false,
    val insightError: String? = null,
    val permissionStatus: PermissionStatus = PermissionStatus(
        isAccessibilityEnabled = false,
        hasUsageStatsPermission = false,
        hasOverlayPermission = false,
        hasNotificationPermission = false
    )
) {
    val activeProtectedAppsCount: Int
        get() = lockedApps.count { it.isEnabled }

    val enabledTasks: List<DailyTask>
        get() = tasks.filter { it.isEnabled }

    val completedTasksTodayCount: Int
        get() = enabledTasks.count { it.isCompletedToday }

    val totalUsageTodaySeconds: Long
        get() = lockedApps.filter { it.isEnabled }.sumOf { it.usedTodaySeconds }

    val latestWeight: WeightRecord?
        get() = weightRecords.firstOrNull()

    val weighedInToday: Boolean
        get() = weightRecords.any { it.dateKey == DateUtils.todayKey() }

    val weightDeltaKg: Double?
        get() {
            val newest = weightRecords.firstOrNull() ?: return null
            val baseline = weightRecords.take(14).lastOrNull() ?: return null
            return if (newest.id != baseline.id) newest.weightKg - baseline.weightKg else null
        }

    val muscleDeltaKg: Double?
        get() {
            val newest = weightRecords.firstOrNull() ?: return null
            val baseline = weightRecords.take(14).lastOrNull() ?: return null
            return if (newest.id != baseline.id) newest.muscleMassKg - baseline.muscleMassKg else null
        }
}

class HomeViewModel(
    private val gamificationRepository: GamificationRepository,
    private val taskRepository: DailyTaskRepository,
    private val lockedAppRepository: LockedAppRepository,
    private val scaleRepository: ScaleRepository,
    private val aiCoachRepository: AiCoachRepository,
    private val sessionCoordinator: SessionStateProvider,
    private val extraContext: suspend () -> String = { "" }
) : ViewModel() {

    private val permissionStatusFlow = MutableStateFlow(
        PermissionStatus(
            isAccessibilityEnabled = false,
            hasUsageStatsPermission = false,
            hasOverlayPermission = false,
            hasNotificationPermission = false
        )
    )
    private val refreshingInsightFlow = MutableStateFlow(false)
    private val insightErrorFlow = MutableStateFlow<String?>(null)

    private val coreFlow = combine(
        gamificationRepository.observeProgress(),
        taskRepository.observeTasksForDate(),
        lockedAppRepository.observeLockedApps(),
        sessionCoordinator.activeSession,
        permissionStatusFlow
    ) { progress, tasks, lockedApps, activeSession, permissions ->
        CoreDashboardData(progress, tasks, lockedApps, activeSession, permissions)
    }

    private val bodyAndAiFlow = combine(
        scaleRepository.observeWeightRecords(),
        scaleRepository.observeProfile(),
        aiCoachRepository.observeConfig(),
        aiCoachRepository.observeLatestInsight(),
        combine(refreshingInsightFlow, insightErrorFlow) { loading, err -> loading to err }
    ) { weights, profile, aiConfig, insight, statusPair ->
        BodyAndAiData(weights, profile, aiConfig, insight, statusPair.first, statusPair.second)
    }

    val uiState: StateFlow<HomeUiState> = combine(coreFlow, bodyAndAiFlow) { core, extra ->
        val fallbackInsight = extra.insight ?: MistralCoachClient.buildOfflineInsight(
            CoachTelemetrySnapshot(
                progress = core.progress,
                tasks = core.tasks,
                lockedApps = core.lockedApps,
                profile = extra.profile,
                recentWeights = extra.weights.take(14),
                weighedInToday = extra.weights.any { it.dateKey == DateUtils.todayKey() }
            )
        )
        HomeUiState(
            progress = core.progress,
            xpCurrentLevelFloor = gamificationRepository.xpForLevel(core.progress.level),
            xpNextLevelTarget = gamificationRepository.xpForNextLevel(core.progress.level),
            xpProgressFraction = gamificationRepository.xpProgressInCurrentLevel(core.progress),
            tasks = core.tasks,
            lockedApps = core.lockedApps,
            activeSession = core.activeSession,
            weightRecords = extra.weights,
            bodyProfile = extra.profile,
            aiConfig = extra.aiConfig,
            latestInsight = fallbackInsight,
            isRefreshingInsight = extra.isRefreshing,
            insightError = extra.error,
            permissionStatus = core.permissions
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    fun refreshPermissions(context: Context) {
        permissionStatusFlow.value = PermissionHelper.getPermissionStatus(context)
    }

    fun toggleTask(task: DailyTask) {
        viewModelScope.launch {
            val nowCompleted = taskRepository.toggleTaskCompletion(task.id)
            if (nowCompleted) {
                gamificationRepository.awardTaskXpOnce(task.id, task.xpReward)
            }
        }
    }

    fun addDose(task: DailyTask) {
        val dose = task.effectiveStep
        if (dose <= 0) return
        viewModelScope.launch {
            val update = taskRepository.addProgress(task.id, dose)
            if (update?.newlyCompleted == true) {
                gamificationRepository.awardTaskXpOnce(task.id, task.xpReward)
            }
        }
    }

    fun endActiveSession() {
        sessionCoordinator.endActiveSession()
    }

    fun refreshAiInsight() {
        if (refreshingInsightFlow.value) return
        viewModelScope.launch {
            refreshingInsightFlow.value = true
            insightErrorFlow.value = null
            val config = aiCoachRepository.getConfig()
            val state = uiState.value
            val snapshot = CoachTelemetrySnapshot(
                progress = state.progress,
                tasks = state.tasks,
                lockedApps = state.lockedApps,
                profile = state.bodyProfile,
                recentWeights = state.weightRecords.take(14),
                weighedInToday = state.weighedInToday,
                extraContext = extraContext()
            )
            when (val result = MistralCoachClient.generateDashboardInsight(config, snapshot)) {
                is MistralResult.Success -> aiCoachRepository.saveInsight(result.insight)
                is MistralResult.Error -> insightErrorFlow.value = result.message
            }
            refreshingInsightFlow.value = false
        }
    }

    private data class CoreDashboardData(
        val progress: UserProgress,
        val tasks: List<DailyTask>,
        val lockedApps: List<LockedApp>,
        val activeSession: ActiveSessionState?,
        val permissions: PermissionStatus
    )

    private data class BodyAndAiData(
        val weights: List<WeightRecord>,
        val profile: BodyProfile,
        val aiConfig: AiCoachConfig,
        val insight: AiCoachInsight?,
        val isRefreshing: Boolean,
        val error: String?
    )
}

// ---------- Scale (OKOK BLE + Body Composition) ----------

data class ScaleUiState(
    val profile: BodyProfile = BodyProfile(),
    val records: List<WeightRecord> = emptyList(),
    val scanState: BleScaleScanState = BleScaleScanState(),
    val hasBluetoothPermissions: Boolean = false
) {
    val latestRecord: WeightRecord? get() = records.firstOrNull()
    val weighedInToday: Boolean get() = records.any { it.dateKey == DateUtils.todayKey() }
}

class ScaleViewModel(
    private val appContext: Context,
    private val scaleRepository: ScaleRepository,
    private val taskRepository: DailyTaskRepository,
    private val gamificationRepository: GamificationRepository
) : ViewModel() {

    private val bleScanner = OkokBleScanner(appContext)
    private val btPermissionsFlow = MutableStateFlow(bleScanner.hasBluetoothPermissions())

    val uiState: StateFlow<ScaleUiState> = combine(
        scaleRepository.observeProfile(),
        scaleRepository.observeWeightRecords(),
        bleScanner.state,
        btPermissionsFlow
    ) { profile, records, scanState, hasBtPerms ->
        ScaleUiState(
            profile = profile,
            records = records,
            scanState = scanState,
            hasBluetoothPermissions = hasBtPerms
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ScaleUiState()
    )

    fun refreshBluetoothPermissions() {
        btPermissionsFlow.value = bleScanner.hasBluetoothPermissions()
    }

    fun startBleScan(onSaved: (WeightRecord, xpEarned: Int) -> Unit) {
        refreshBluetoothPermissions()
        val pairedMac = uiState.value.profile.pairedScaleMac
        bleScanner.startScan(pairedMac = pairedMac) { parsed, deviceName, mac ->
            viewModelScope.launch {
                val profile = scaleRepository.getProfile()
                if (!mac.isNullOrBlank() && mac != profile.pairedScaleMac) {
                    scaleRepository.updateProfile(
                        profile.copy(
                            pairedScaleMac = mac,
                            pairedScaleName = deviceName ?: "Balanza OKOK"
                        )
                    )
                }
                val record = BodyCompositionCalculator.calculate(
                    weightKg = parsed.weightKg,
                    impedanceOhm = parsed.impedanceOhm,
                    profile = profile,
                    source = parsed.protocolTag
                )
                val xp = persistWeighInAndCompleteDailyTask(record)
                onSaved(record, xp)
            }
        }
    }

    fun stopBleScan() {
        bleScanner.stopScan()
    }

    fun saveManualWeighIn(
        weightKg: Double,
        impedanceOhm: Double,
        onSaved: (WeightRecord, xpEarned: Int) -> Unit
    ) {
        if (weightKg !in 20.0..260.0) return
        viewModelScope.launch {
            val profile = scaleRepository.getProfile()
            val record = BodyCompositionCalculator.calculate(
                weightKg = weightKg,
                impedanceOhm = impedanceOhm,
                profile = profile,
                source = "Manual"
            )
            val xp = persistWeighInAndCompleteDailyTask(record)
            onSaved(record, xp)
        }
    }

    private suspend fun persistWeighInAndCompleteDailyTask(record: WeightRecord): Int {
        scaleRepository.saveWeightRecord(record)
        val completedTask = taskRepository.markWeighInTaskCompletedToday()
        return if (completedTask != null) {
            gamificationRepository.awardTaskXpOnce(completedTask.id, completedTask.xpReward)
        } else {
            0
        }
    }

    fun updateProfile(profile: BodyProfile) {
        viewModelScope.launch {
            scaleRepository.updateProfile(profile)
        }
    }

    fun deleteRecord(recordId: Long) {
        viewModelScope.launch {
            scaleRepository.deleteWeightRecord(recordId)
        }
    }

    override fun onCleared() {
        bleScanner.stopScan()
        super.onCleared()
    }
}

// ---------- Coach IA (Mistral + DeepSeek V4.1 Flash) ----------

data class CoachUiState(
    val config: AiCoachConfig = AiCoachConfig(),
    val latestInsight: AiCoachInsight? = null,
    val messages: List<CoachChatMessage> = emptyList(),
    val isThinking: Boolean = false,
    val errorMessage: String? = null
) {
    val hasApiKey: Boolean get() = config.mistralApiKey.isNotBlank()
    val currentMood: MascotMood
        get() = if (isThinking) MascotMood.THINKING else (latestInsight?.mood ?: MascotMood.HAPPY)
}

class CoachViewModel(
    private val aiCoachRepository: AiCoachRepository,
    private val gamificationRepository: GamificationRepository,
    private val taskRepository: DailyTaskRepository,
    private val lockedAppRepository: LockedAppRepository,
    private val scaleRepository: ScaleRepository,
    private val extraContext: suspend () -> String = { "" }
) : ViewModel() {

    private val isThinkingFlow = MutableStateFlow(false)
    private val errorFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<CoachUiState> = combine(
        aiCoachRepository.observeConfig(),
        aiCoachRepository.observeLatestInsight(),
        aiCoachRepository.observeChatMessages(),
        isThinkingFlow,
        errorFlow
    ) { config, insight, messages, thinking, error ->
        CoachUiState(
            config = config,
            latestInsight = insight,
            messages = messages,
            isThinking = thinking,
            errorMessage = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CoachUiState()
    )

    private suspend fun captureSnapshot(): CoachTelemetrySnapshot {
        val progress = gamificationRepository.getProgress()
        val tasks = taskRepository.observeTasksForDate().first()
        val apps = lockedAppRepository.observeLockedApps().first()
        val profile = scaleRepository.getProfile()
        val weights = scaleRepository.getRecentWeightRecords(14)
        val weighedToday = scaleRepository.hasWeighedInForDate()
        return CoachTelemetrySnapshot(
            progress = progress,
            tasks = tasks,
            lockedApps = apps,
            profile = profile,
            recentWeights = weights,
            weighedInToday = weighedToday,
            extraContext = extraContext()
        )
    }

    fun requestFreshAnalysis() {
        if (isThinkingFlow.value) return
        viewModelScope.launch {
            isThinkingFlow.value = true
            errorFlow.value = null
            val config = aiCoachRepository.getConfig()
            val snapshot = captureSnapshot()
            when (val res = MistralCoachClient.generateDashboardInsight(config, snapshot)) {
                is MistralResult.Success -> {
                    aiCoachRepository.saveInsight(res.insight)
                    aiCoachRepository.addChatMessage(
                        CoachChatMessage(isUser = false, text = res.insight.message)
                    )
                }

                is MistralResult.Error -> {
                    errorFlow.value = res.message
                }
            }
            isThinkingFlow.value = false
        }
    }

    fun sendQuestion(question: String) {
        val clean = question.trim()
        if (clean.isEmpty() || isThinkingFlow.value) return
        viewModelScope.launch {
            isThinkingFlow.value = true
            errorFlow.value = null
            val historyBefore = uiState.value.messages
            aiCoachRepository.addChatMessage(CoachChatMessage(isUser = true, text = clean))
            if (MeekEasterEggs.mentionsMaizels(clean)) {
                // Easter egg: Meek plays dumb, never asks the AI about it.
                kotlinx.coroutines.delay(900L)
                val previous = historyBefore.lastOrNull { !it.isUser }?.text
                aiCoachRepository.addChatMessage(
                    CoachChatMessage(isUser = false, text = MeekEasterEggs.maizelsReply(previous))
                )
                isThinkingFlow.value = false
                return@launch
            }
            val config = aiCoachRepository.getConfig()
            val snapshot = captureSnapshot()

            when (val res = MistralCoachClient.sendChatMessage(config, snapshot, historyBefore, clean)) {
                is MistralResult.Success -> {
                    aiCoachRepository.saveInsight(res.insight)
                    aiCoachRepository.addChatMessage(
                        CoachChatMessage(isUser = false, text = res.insight.message)
                    )
                }

                is MistralResult.Error -> {
                    errorFlow.value = res.message
                }
            }
            isThinkingFlow.value = false
        }
    }

    fun saveQuickApiKey(apiKey: String) {
        viewModelScope.launch {
            val current = aiCoachRepository.getConfig()
            aiCoachRepository.updateConfig(current.copy(mistralApiKey = apiKey.trim()))
            errorFlow.value = null
        }
    }

    fun clearChat() {
        viewModelScope.launch {
            aiCoachRepository.clearChat()
        }
    }
}

// ---------- Tasks ----------

data class TasksUiState(
    val tasks: List<DailyTask> = emptyList(),
    val requireAllTasksToContinue: Boolean = false,
    val alarmsByTask: Map<Long, List<TaskAlarm>> = emptyMap()
)

class TasksViewModel(
    private val taskRepository: DailyTaskRepository,
    private val gateConfigRepository: GateConfigRepository,
    private val gamificationRepository: GamificationRepository,
    alarmRepository: TaskAlarmRepository
) : ViewModel() {

    val uiState: StateFlow<TasksUiState> = combine(
        taskRepository.observeTasksForDate(),
        gateConfigRepository.observeConfig(),
        alarmRepository.observeAlarms()
    ) { tasks, config, alarms ->
        TasksUiState(
            tasks = tasks,
            requireAllTasksToContinue = config.requireAllTasksToContinue,
            alarmsByTask = alarms.groupBy { it.taskId }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TasksUiState()
    )

    fun addOrUpdateTask(
        id: Long,
        title: String,
        description: String,
        xpReward: Int,
        targetAmount: Int = 0,
        stepAmount: Int = 0,
        unit: String = ""
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return

        viewModelScope.launch {
            val currentTasks = uiState.value.tasks
            val existing = currentTasks.find { it.id == id }
            val nextOrder = (currentTasks.maxOfOrNull { it.orderIndex } ?: -1) + 1
            val task = DailyTask(
                id = if (existing != null) existing.id else 0L,
                title = cleanTitle,
                description = description.trim(),
                xpReward = xpReward.coerceIn(5, 500),
                orderIndex = existing?.orderIndex ?: nextOrder,
                isEnabled = existing?.isEnabled ?: true,
                isCompletedToday = existing?.isCompletedToday ?: false,
                isWeighInTask = existing?.isWeighInTask ?: false,
                targetAmount = targetAmount.coerceAtLeast(0),
                stepAmount = if (targetAmount > 0) stepAmount.coerceAtLeast(0) else 0,
                unit = if (targetAmount > 0) unit.trim() else ""
            )
            taskRepository.upsertTask(task)
        }
    }

    /** "+500 ml" on a quantified task. */
    fun addDose(task: DailyTask) {
        val dose = task.effectiveStep
        if (dose <= 0) return
        viewModelScope.launch {
            val update = taskRepository.addProgress(task.id, dose)
            if (update?.newlyCompleted == true) {
                gamificationRepository.awardTaskXpOnce(task.id, task.xpReward)
            }
        }
    }

    fun undoDose(task: DailyTask) {
        viewModelScope.launch { taskRepository.undoLastProgress(task.id) }
    }

    fun deleteTask(id: Long) {
        viewModelScope.launch {
            taskRepository.deleteTask(id)
        }
    }

    fun toggleTaskEnabled(task: DailyTask) {
        viewModelScope.launch {
            taskRepository.upsertTask(task.copy(isEnabled = !task.isEnabled))
        }
    }

    fun toggleTaskCompletion(task: DailyTask) {
        viewModelScope.launch {
            val nowCompleted = taskRepository.toggleTaskCompletion(task.id)
            if (nowCompleted) {
                gamificationRepository.awardTaskXpOnce(task.id, task.xpReward)
            }
        }
    }

    fun moveTaskUp(index: Int) {
        val current = uiState.value.tasks.toMutableList()
        if (index <= 0 || index >= current.size) return
        val item = current.removeAt(index)
        current.add(index - 1, item)
        viewModelScope.launch {
            taskRepository.reorderTasks(current.map { it.id })
        }
    }

    fun moveTaskDown(index: Int) {
        val current = uiState.value.tasks.toMutableList()
        if (index < 0 || index >= current.lastIndex) return
        val item = current.removeAt(index)
        current.add(index + 1, item)
        viewModelScope.launch {
            taskRepository.reorderTasks(current.map { it.id })
        }
    }

    fun setRequireAllTasks(required: Boolean) {
        viewModelScope.launch {
            val config = gateConfigRepository.getConfig()
            gateConfigRepository.updateConfig(config.copy(requireAllTasksToContinue = required))
        }
    }
}

// ---------- Messages ----------

data class MessagesUiState(
    val messages: List<GateMessage> = emptyList(),
    val defaultWaitSeconds: Int = 5
)

class MessagesViewModel(
    private val messageRepository: GateMessageRepository,
    private val gateConfigRepository: GateConfigRepository
) : ViewModel() {

    val uiState: StateFlow<MessagesUiState> = combine(
        messageRepository.observeMessages(),
        gateConfigRepository.observeConfig()
    ) { messages, config ->
        MessagesUiState(
            messages = messages,
            defaultWaitSeconds = config.defaultMessageWaitSeconds
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MessagesUiState()
    )

    fun addOrUpdateMessage(
        id: Long,
        text: String,
        waitSeconds: Int
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return

        viewModelScope.launch {
            val currentMessages = uiState.value.messages
            val existing = currentMessages.find { it.id == id }
            val nextOrder = (currentMessages.maxOfOrNull { it.orderIndex } ?: -1) + 1
            val message = GateMessage(
                id = if (existing != null) existing.id else 0L,
                text = cleanText,
                waitSeconds = waitSeconds.coerceIn(1, 120),
                orderIndex = existing?.orderIndex ?: nextOrder,
                isEnabled = existing?.isEnabled ?: true
            )
            messageRepository.upsertMessage(message)
        }
    }

    fun deleteMessage(id: Long) {
        viewModelScope.launch {
            messageRepository.deleteMessage(id)
        }
    }

    fun toggleMessageEnabled(message: GateMessage) {
        viewModelScope.launch {
            messageRepository.upsertMessage(message.copy(isEnabled = !message.isEnabled))
        }
    }

    fun moveMessageUp(index: Int) {
        val current = uiState.value.messages.toMutableList()
        if (index <= 0 || index >= current.size) return
        val item = current.removeAt(index)
        current.add(index - 1, item)
        viewModelScope.launch {
            messageRepository.reorderMessages(current.map { it.id })
        }
    }

    fun moveMessageDown(index: Int) {
        val current = uiState.value.messages.toMutableList()
        if (index < 0 || index >= current.lastIndex) return
        val item = current.removeAt(index)
        current.add(index + 1, item)
        viewModelScope.launch {
            messageRepository.reorderMessages(current.map { it.id })
        }
    }

    fun setDefaultWaitSeconds(seconds: Int) {
        viewModelScope.launch {
            val config = gateConfigRepository.getConfig()
            gateConfigRepository.updateConfig(config.copy(defaultMessageWaitSeconds = seconds.coerceIn(1, 120)))
        }
    }
}

// ---------- Apps ----------

enum class AppsFilter {
    ALL,
    LOCKED
}

data class ManagedAppItem(
    val appInfo: InstalledAppInfo,
    val lockedApp: LockedApp?
) {
    val isLocked: Boolean
        get() = lockedApp != null && lockedApp.isEnabled
}

data class AppsUiState(
    val items: List<ManagedAppItem> = emptyList(),
    val searchQuery: String = "",
    val filter: AppsFilter = AppsFilter.ALL,
    val isLoading: Boolean = true,
    val totalLockedCount: Int = 0
)

class AppsViewModel(
    private val lockedAppRepository: LockedAppRepository
) : ViewModel() {

    private val installedAppsFlow = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val isLoadingFlow = MutableStateFlow(true)
    private val searchQueryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(AppsFilter.ALL)

    val uiState: StateFlow<AppsUiState> = combine(
        installedAppsFlow,
        lockedAppRepository.observeLockedApps(),
        searchQueryFlow,
        filterFlow,
        isLoadingFlow
    ) { installedApps, lockedApps, query, filter, isLoading ->
        val lockedMap = lockedApps.associateBy { it.packageName }
        val installedPackages = installedApps.mapTo(mutableSetOf()) { it.packageName }

        val merged = mutableListOf<ManagedAppItem>()
        for (info in installedApps) {
            merged.add(ManagedAppItem(info, lockedMap[info.packageName]))
        }
        for (locked in lockedApps) {
            if (locked.packageName !in installedPackages) {
                merged.add(
                    ManagedAppItem(
                        appInfo = InstalledAppInfo(locked.packageName, locked.appName),
                        lockedApp = locked
                    )
                )
            }
        }

        val normalizedQuery = query.trim().lowercase()
        val filtered = merged
            .filter { item ->
                val matchesFilter = when (filter) {
                    AppsFilter.ALL -> true
                    AppsFilter.LOCKED -> item.isLocked
                }
                val matchesQuery = normalizedQuery.isEmpty() ||
                    item.appInfo.appName.lowercase().contains(normalizedQuery) ||
                    item.appInfo.packageName.lowercase().contains(normalizedQuery)
                matchesFilter && matchesQuery
            }
            .sortedWith(
                compareByDescending<ManagedAppItem> { it.isLocked }
                    .thenBy { it.appInfo.appName.lowercase() }
            )

        AppsUiState(
            items = filtered,
            searchQuery = query,
            filter = filter,
            isLoading = isLoading,
            totalLockedCount = lockedApps.count { it.isEnabled }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppsUiState()
    )

    fun loadInstalledApps(context: Context) {
        val appContext = context.applicationContext
        val ownPackage = appContext.packageName
        viewModelScope.launch {
            isLoadingFlow.value = true
            val apps = withContext(Dispatchers.IO) {
                PermissionHelper.getLaunchableInstalledApps(appContext)
                    .filterNot { it.packageName == ownPackage }
                    .sortedBy { it.appName.lowercase() }
            }
            installedAppsFlow.value = apps
            isLoadingFlow.value = false
        }
    }

    fun setSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun setFilter(filter: AppsFilter) {
        filterFlow.value = filter
    }

    fun toggleAppLocked(appInfo: InstalledAppInfo, currentlyLocked: Boolean) {
        viewModelScope.launch {
            val existing = lockedAppRepository.getLockedApp(appInfo.packageName)
            if (currentlyLocked) {
                if (existing != null) {
                    lockedAppRepository.setAppEnabled(appInfo.packageName, false)
                }
            } else {
                if (existing != null) {
                    lockedAppRepository.setAppEnabled(appInfo.packageName, true)
                } else {
                    lockedAppRepository.upsertLockedApp(
                        LockedApp(
                            packageName = appInfo.packageName,
                            appName = appInfo.appName,
                            isEnabled = true,
                            sessionLimitMinutes = 10,
                            dailyLimitMinutes = 60
                        )
                    )
                }
            }
        }
    }

    fun updateAppLimits(
        packageName: String,
        sessionMinutes: Int,
        dailyMinutes: Int
    ) {
        val safeSession = sessionMinutes.coerceIn(1, 180)
        val safeDaily = dailyMinutes.coerceAtLeast(safeSession).coerceAtMost(600)
        viewModelScope.launch {
            val existing = lockedAppRepository.getLockedApp(packageName)
            if (existing != null) {
                lockedAppRepository.updateLimits(packageName, safeSession, safeDaily)
                if (!existing.isEnabled) {
                    lockedAppRepository.setAppEnabled(packageName, true)
                }
            } else {
                val appName = installedAppsFlow.value
                    .find { it.packageName == packageName }
                    ?.appName ?: packageName
                lockedAppRepository.upsertLockedApp(
                    LockedApp(
                        packageName = packageName,
                        appName = appName,
                        isEnabled = true,
                        sessionLimitMinutes = safeSession,
                        dailyLimitMinutes = safeDaily
                    )
                )
            }
        }
    }

    fun removeLockedApp(packageName: String) {
        viewModelScope.launch {
            lockedAppRepository.deleteLockedApp(packageName)
        }
    }
}

// ---------- Settings ----------

data class SettingsUiState(
    val config: GateConfig = GateConfig(),
    val aiConfig: AiCoachConfig = AiCoachConfig(),
    val achievements: List<Achievement> = emptyList(),
    val progress: UserProgress = UserProgress(),
    val permissionStatus: PermissionStatus = PermissionStatus(
        isAccessibilityEnabled = false,
        hasUsageStatsPermission = false,
        hasOverlayPermission = false,
        hasNotificationPermission = false
    )
) {
    val hasPasswordConfigured: Boolean
        get() = config.passwordHash.isNotBlank()

    val unlockedAchievementsCount: Int
        get() = achievements.count { it.isUnlocked }
}

class SettingsViewModel(
    private val gateConfigRepository: GateConfigRepository,
    gamificationRepository: GamificationRepository,
    private val aiCoachRepository: AiCoachRepository
) : ViewModel() {

    private val permissionStatusFlow = MutableStateFlow(
        PermissionStatus(
            isAccessibilityEnabled = false,
            hasUsageStatsPermission = false,
            hasOverlayPermission = false,
            hasNotificationPermission = false
        )
    )

    val uiState: StateFlow<SettingsUiState> = combine(
        gateConfigRepository.observeConfig(),
        aiCoachRepository.observeConfig(),
        gamificationRepository.observeAchievements(),
        gamificationRepository.observeProgress(),
        permissionStatusFlow
    ) { config, aiConfig, achievements, progress, permissions ->
        SettingsUiState(
            config = config,
            aiConfig = aiConfig,
            achievements = achievements,
            progress = progress,
            permissionStatus = permissions
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun refreshPermissions(context: Context) {
        permissionStatusFlow.value = PermissionHelper.getPermissionStatus(context)
    }

    fun setPassword(rawPassword: String) {
        if (rawPassword.isBlank()) return
        viewModelScope.launch {
            gateConfigRepository.setPassword(rawPassword)
        }
    }

    fun clearPassword() {
        viewModelScope.launch {
            gateConfigRepository.clearPassword()
        }
    }

    fun setPasswordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val current = gateConfigRepository.getConfig()
            gateConfigRepository.updateConfig(current.copy(isPasswordEnabled = enabled))
        }
    }

    fun setPasswordRepeatCount(count: Int) {
        val safeCount = count.coerceIn(1, 10)
        viewModelScope.launch {
            val current = gateConfigRepository.getConfig()
            gateConfigRepository.updateConfig(current.copy(passwordRepeatCount = safeCount))
        }
    }

    fun setStrictDailyLimit(strict: Boolean) {
        viewModelScope.launch {
            val current = gateConfigRepository.getConfig()
            gateConfigRepository.updateConfig(current.copy(strictDailyLimit = strict))
        }
    }

    fun updateAiConfig(
        apiKey: String,
        modelId: String,
        mascotName: String,
        showOnGate: Boolean
    ) {
        viewModelScope.launch {
            aiCoachRepository.updateConfig(
                AiCoachConfig(
                    mistralApiKey = apiKey.trim(),
                    modelId = com.celllock.app.ai.MistralModels.resolve(modelId),
                    mascotName = mascotName.trim().ifBlank { "Meek" },
                    showMascotOnGate = showOnGate
                )
            )
        }
    }

    fun setShowMascotOnGate(show: Boolean) {
        viewModelScope.launch {
            val current = aiCoachRepository.getConfig()
            aiCoachRepository.updateConfig(current.copy(showMascotOnGate = show))
        }
    }
}

// ---------- Alarms (recurring task reminders) ----------

data class AlarmsUiState(
    val alarms: List<TaskAlarm> = emptyList(),
    val tasks: List<DailyTask> = emptyList(),
    val canScheduleExactAlarms: Boolean = true,
    val notificationsEnabled: Boolean = true,
    /** "Display over other apps" → the ring screen can take over the whole display. */
    val canShowFullScreen: Boolean = true
) {
    val activeCount: Int
        get() = alarms.count { it.isEnabled }
}

class AlarmsViewModel(
    private val appContext: Context,
    private val alarmRepository: TaskAlarmRepository,
    private val taskRepository: DailyTaskRepository
) : ViewModel() {

    private val permissionsFlow = MutableStateFlow(Triple(true, true, true))

    val uiState: StateFlow<AlarmsUiState> = combine(
        alarmRepository.observeAlarms(),
        taskRepository.observeTasksForDate(),
        permissionsFlow
    ) { alarms, tasks, permissions ->
        AlarmsUiState(
            alarms = alarms,
            tasks = tasks,
            canScheduleExactAlarms = permissions.first,
            notificationsEnabled = permissions.second,
            canShowFullScreen = permissions.third
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AlarmsUiState()
    )

    init {
        refreshPermissions()
    }

    fun refreshPermissions() {
        permissionsFlow.value = Triple(
            TaskAlarmScheduler.canScheduleExactAlarms(appContext),
            NotificationManagerCompat.from(appContext).areNotificationsEnabled(),
            android.provider.Settings.canDrawOverlays(appContext)
        )
    }

    /** Saves (or edits) a single reminder. */
    fun saveAlarm(
        alarmId: Long,
        taskId: Long,
        hour: Int,
        minute: Int,
        daysMask: Int,
        promptText: String,
        snoozeMinutes: Int,
        amount: Int,
        sound: com.celllock.app.alarms.AlarmSound = com.celllock.app.alarms.AlarmSounds.DEFAULT
    ) {
        viewModelScope.launch {
            val existing = uiState.value.alarms.find { it.id == alarmId }
            val savedId = alarmRepository.upsertAlarm(
                TaskAlarm(
                    id = existing?.id ?: 0L,
                    taskId = taskId,
                    hour = hour,
                    minute = minute,
                    daysMask = daysMask,
                    promptText = promptText,
                    snoozeMinutes = snoozeMinutes,
                    isEnabled = existing?.isEnabled ?: true,
                    amount = amount,
                    soundUri = sound.uri,
                    soundTitle = sound.title
                )
            )
            alarmRepository.getAlarm(savedId)?.let { TaskAlarmScheduler.schedule(appContext, it) }
        }
    }

    /**
     * Saves a whole reminder plan: the task (created if [plan].taskId is null) with its daily
     * goal, plus one alarm per time. With [ReminderPlan.replaceExisting] the task's previous
     * alarms are removed first.
     */
    fun savePlan(plan: ReminderPlan) {
        viewModelScope.launch {
            val existingTask = plan.taskId?.let { id -> uiState.value.tasks.find { it.id == id } }
            val nextOrder = (uiState.value.tasks.maxOfOrNull { it.orderIndex } ?: -1) + 1
            val title = plan.newTaskTitle.trim().ifBlank { existingTask?.title.orEmpty() }
            if (title.isBlank()) return@launch

            val taskId = taskRepository.upsertTask(
                (existingTask ?: DailyTask(title = title, xpReward = 20, orderIndex = nextOrder)).copy(
                    title = title,
                    targetAmount = plan.targetAmount.coerceAtLeast(0),
                    stepAmount = if (plan.targetAmount > 0) plan.amountPerReminder.coerceAtLeast(0) else 0,
                    unit = if (plan.targetAmount > 0) plan.unit.trim() else ""
                )
            )

            if (plan.replaceExisting) {
                alarmRepository.deleteAlarmsForTask(taskId).forEach { oldId ->
                    TaskAlarmScheduler.cancel(appContext, oldId)
                    TaskAlarmNotifier.dismiss(appContext, oldId)
                }
            }

            plan.times.distinct().sortedBy { it.first * 60 + it.second }.forEach { (hour, minute) ->
                val savedId = alarmRepository.upsertAlarm(
                    TaskAlarm(
                        taskId = taskId,
                        hour = hour,
                        minute = minute,
                        daysMask = plan.daysMask,
                        promptText = plan.promptText,
                        snoozeMinutes = plan.snoozeMinutes,
                        amount = if (plan.targetAmount > 0) plan.amountPerReminder else 0,
                        soundUri = plan.sound.uri,
                        soundTitle = plan.sound.title
                    )
                )
                alarmRepository.getAlarm(savedId)?.let { TaskAlarmScheduler.schedule(appContext, it) }
            }
        }
    }

    fun toggleEnabled(alarm: TaskAlarm) {
        viewModelScope.launch {
            alarmRepository.setAlarmEnabled(alarm.id, !alarm.isEnabled)
            alarmRepository.getAlarm(alarm.id)?.let { TaskAlarmScheduler.schedule(appContext, it) }
        }
    }

    fun deleteAlarm(alarm: TaskAlarm) {
        viewModelScope.launch {
            TaskAlarmScheduler.cancel(appContext, alarm.id)
            TaskAlarmNotifier.dismiss(appContext, alarm.id)
            alarmRepository.deleteAlarm(alarm.id)
        }
    }

    fun testAlarm(alarm: TaskAlarm) {
        TaskAlarmScheduler.fireNowForTest(appContext, alarm.id)
    }

    /** One-tap example: drink 2.5 L of water as 5 × 500 ml between 9:00 and 21:00. */
    fun createWaterExample() {
        val waterTask = uiState.value.tasks.firstOrNull { it.title.contains("agua", ignoreCase = true) }
        savePlan(
            ReminderPlan(
                taskId = waterTask?.id,
                newTaskTitle = waterTask?.title ?: "Tomar agua",
                targetAmount = 2500,
                amountPerReminder = 500,
                unit = "ml",
                times = listOf(9 to 0, 12 to 0, 15 to 0, 18 to 0, 21 to 0),
                daysMask = TaskAlarm.EVERY_DAY_MASK,
                promptText = "¿Tomaste tus 500 ml de agua?",
                snoozeMinutes = 10,
                replaceExisting = true
            )
        )
    }
}

/** Everything the "Plan de recordatorios" editor produces. */
data class ReminderPlan(
    val taskId: Long?,
    val newTaskTitle: String,
    val targetAmount: Int,
    val amountPerReminder: Int,
    val unit: String,
    val times: List<Pair<Int, Int>>,
    val daysMask: Int,
    val promptText: String,
    val snoozeMinutes: Int,
    val replaceExisting: Boolean,
    val sound: com.celllock.app.alarms.AlarmSound = com.celllock.app.alarms.AlarmSounds.DEFAULT
)
