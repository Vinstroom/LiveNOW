package com.celllock.app.enforcement

import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.celllock.app.domain.AppContainer
import com.celllock.app.domain.model.AiCoachInsight
import com.celllock.app.domain.model.DailyTask
import com.celllock.app.domain.model.GateConfig
import com.celllock.app.domain.model.GateMessage
import com.celllock.app.domain.model.GateTriggerReason
import com.celllock.app.domain.model.LockedApp
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.ui.components.AsciiSkyBackdrop
import com.celllock.app.ui.components.CelebrationSoundPlayer
import com.celllock.app.ui.components.AppIcon
import com.celllock.app.ui.components.CellLockMark
import com.celllock.app.ui.components.CellLockMascot
import com.celllock.app.ui.components.SpeechText
import com.celllock.app.ui.components.rememberMascotSpeech
import com.celllock.app.ui.components.CleanProgressTrack
import com.celllock.app.ui.components.ConfettiBurstOverlay
import com.celllock.app.ui.components.CountdownRing
import com.celllock.app.ui.components.HairlineDivider
import com.celllock.app.ui.components.QuietXpTag
import com.celllock.app.ui.components.SlashTag
import com.celllock.app.ui.components.formatDuration
import com.celllock.app.ui.components.formatMinutesShort
import com.celllock.app.ui.theme.BrandVermilion
import com.celllock.app.ui.theme.Hairline
import com.celllock.app.ui.theme.HairlineStrong
import com.celllock.app.ui.theme.InkMuted
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperHover
import com.celllock.app.ui.theme.PaperSubtle
import com.celllock.app.ui.theme.PaperWhite
import com.celllock.app.ui.theme.StatusErrorRed
import com.celllock.app.ui.theme.StatusLiveGreen
import com.celllock.app.ui.theme.StatusWarnAmber
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

private enum class GateStage(val label: String) {
    TASKS("Tareas"),
    MESSAGES("Mensajes"),
    PASSWORD("Contraseña")
}

private enum class GateScreenMode {
    LOADING,
    DAILY_LIMIT_BLOCK,
    SESSION_EXPIRED_PROMPT,
    PIPELINE,
    DEMO_COMPLETE
}

@Composable
internal fun LockGateScreen(
    request: GateLaunchRequest,
    appContainer: AppContainer,
    onResistAndGoHome: (isDemo: Boolean) -> Unit,
    onUnlockCompleted: () -> Unit,
    onCloseDemo: () -> Unit
) {
    val isDemo = request.reason == GateTriggerReason.DEMO_PREVIEW
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current

    var screenMode by remember(request.requestNonce) { mutableStateOf(GateScreenMode.LOADING) }
    var lockedApp by remember(request.requestNonce) { mutableStateOf<LockedApp?>(null) }
    var gateConfig by remember(request.requestNonce) { mutableStateOf(GateConfig()) }
    var tasks by remember(request.requestNonce) { mutableStateOf<List<DailyTask>>(emptyList()) }
    var messages by remember(request.requestNonce) { mutableStateOf<List<GateMessage>>(emptyList()) }
    var canEarnResistXp by remember(request.requestNonce) { mutableStateOf(true) }
    var confettiBurstKey by remember(request.requestNonce) { mutableIntStateOf(0) }
    var showMascotOnGate by remember(request.requestNonce) { mutableStateOf(true) }
    var mascotName by remember(request.requestNonce) { mutableStateOf("Meek") }
    var mascotInsight by remember(request.requestNonce) { mutableStateOf<AiCoachInsight?>(null) }

    var activeStages by remember(request.requestNonce) { mutableStateOf<List<GateStage>>(emptyList()) }
    var currentStageIndex by remember(request.requestNonce) { mutableIntStateOf(0) }
    var currentMessageIndex by remember(request.requestNonce) { mutableIntStateOf(0) }

    var lastAwardedXp by remember(request.requestNonce) { mutableStateOf<Int?>(null) }
    var awardedXpCounter by remember(request.requestNonce) { mutableIntStateOf(0) }

    var passwordInput by remember(request.requestNonce) { mutableStateOf("") }
    var passwordCompletedCount by remember(request.requestNonce) { mutableIntStateOf(0) }
    var passwordError by remember(request.requestNonce) { mutableStateOf<String?>(null) }
    var passwordSuccessFlash by remember(request.requestNonce) { mutableStateOf(false) }
    var isVerifyingPassword by remember(request.requestNonce) { mutableStateOf(false) }

    fun finishUnlock() {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        if (isDemo) {
            screenMode = GateScreenMode.DEMO_COMPLETE
        } else {
            val targetApp = lockedApp ?: LockedApp(
                packageName = request.packageName,
                appName = request.appName
            )
            val coordinator = appContainer.sessionCoordinator as? SessionCoordinator
            val allowOverDaily = !gateConfig.strictDailyLimit
            if (coordinator != null) {
                coordinator.startUnlockedSessionInternal(
                    app = targetApp,
                    allowOverDailyLimit = allowOverDaily
                )
            } else {
                appContainer.sessionCoordinator.startUnlockedSession(targetApp)
            }
            onUnlockCompleted()
        }
    }

    fun startPipeline(
        loadedTasks: List<DailyTask>,
        loadedMessages: List<GateMessage>,
        loadedConfig: GateConfig
    ) {
        val stages = buildList {
            if (loadedTasks.isNotEmpty()) add(GateStage.TASKS)
            if (loadedMessages.isNotEmpty()) add(GateStage.MESSAGES)
            val passwordActive = loadedConfig.isPasswordEnabled &&
                loadedConfig.passwordHash.isNotBlank() &&
                loadedConfig.passwordRepeatCount > 0
            if (passwordActive) add(GateStage.PASSWORD)
        }
        activeStages = stages
        currentStageIndex = 0
        currentMessageIndex = 0
        passwordInput = ""
        passwordCompletedCount = 0
        passwordError = null
        passwordSuccessFlash = false

        if (stages.isEmpty()) {
            finishUnlock()
        } else {
            screenMode = GateScreenMode.PIPELINE
        }
    }

    fun advanceStage() {
        val nextIndex = currentStageIndex + 1
        if (nextIndex >= activeStages.size) {
            finishUnlock()
        } else {
            currentStageIndex = nextIndex
            if (activeStages[nextIndex] == GateStage.MESSAGES) {
                currentMessageIndex = 0
            }
            if (activeStages[nextIndex] == GateStage.PASSWORD) {
                passwordInput = ""
                passwordError = null
                passwordSuccessFlash = false
            }
        }
    }

    LaunchedEffect(request.requestNonce) {
        try {
            val loadedConfig = appContainer.gateConfigRepository.getConfig()
            val loadedTasks = appContainer.taskRepository.getEnabledTasksForDate().filterNot { it.isMealTask }
            val loadedMessages = appContainer.messageRepository.getEnabledMessages()
            val loadedApp = if (isDemo) {
                LockedApp(
                    packageName = request.packageName,
                    appName = request.appName,
                    sessionLimitMinutes = 10,
                    dailyLimitMinutes = 60,
                    usedTodaySeconds = 18 * 60L
                )
            } else {
                appContainer.lockedAppRepository.getLockedApp(request.packageName)
            }
            val resistEligible = if (isDemo) {
                true
            } else {
                appContainer.gamificationRepository.canEarnResistXp(request.packageName)
            }

            val aiConfig = runCatching { appContainer.aiCoachRepository.getConfig() }.getOrNull()
            val cachedInsight = runCatching { appContainer.aiCoachRepository.getLatestInsight() }.getOrNull()
            val weighedToday = runCatching { appContainer.scaleRepository.hasWeighedInForDate() }.getOrDefault(false)

            // Never proceed into pipeline or unlock if this LaunchedEffect was cancelled
            coroutineContext.ensureActive()

            gateConfig = loadedConfig
            tasks = loadedTasks
            messages = loadedMessages
            lockedApp = loadedApp
            canEarnResistXp = resistEligible
            showMascotOnGate = aiConfig?.showMascotOnGate ?: true
            mascotName = aiConfig?.mascotName?.ifBlank { "Meek" } ?: "Meek"
            mascotInsight = cachedInsight ?: run {
                val pending = loadedTasks.count { !it.isCompletedToday }
                val usedMin = (loadedApp?.usedTodaySeconds ?: 0L) / 60L
                val fallbackMsg = when {
                    !weighedToday -> "Todavía no te pesaste hoy y te quedan $pending tareas. ¿Seguro querés entrar ahora?"
                    usedMin >= 20 -> "Ya llevás ${usedMin}m en ${loadedApp?.appName ?: request.appName} hoy. Pensalo dos veces."
                    pending > 0 -> "Te quedan $pending tareas diarias. Tildalas antes de seguir."
                    else -> "Venís prolijo hoy. Disfrutá tu sesión con límite."
                }
                val fallbackMood = if (usedMin >= 20 || pending > 0) MascotMood.STRICT else MascotMood.HAPPY
                AiCoachInsight(message = fallbackMsg, mood = fallbackMood)
            }

            val isDailyBlocked = !isDemo &&
                loadedConfig.strictDailyLimit &&
                (request.reason == GateTriggerReason.DAILY_LIMIT_REACHED ||
                    (loadedApp?.isDailyLimitReached == true))

            when {
                isDailyBlocked -> screenMode = GateScreenMode.DAILY_LIMIT_BLOCK
                request.reason == GateTriggerReason.SESSION_EXPIRED -> screenMode = GateScreenMode.SESSION_EXPIRED_PROMPT
                else -> startPipeline(loadedTasks, loadedMessages, loadedConfig)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Fail-closed: if loading fails for any reason, never auto-unlock the app.
            // Keep user on a safe daily-block/exit screen so they can close cleanly.
            screenMode = GateScreenMode.DAILY_LIMIT_BLOCK
        }
    }

    LaunchedEffect(awardedXpCounter) {
        if (awardedXpCounter > 0 && lastAwardedXp != null) {
            delay(1_500L)
            lastAwardedXp = null
        }
    }

    LaunchedEffect(passwordSuccessFlash) {
        if (passwordSuccessFlash) {
            delay(900L)
            passwordSuccessFlash = false
        }
    }

    // Full-bleed white sheet, edge to edge
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PaperWhite)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            color = PaperWhite
        ) {
            AnimatedContent(
                targetState = screenMode,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                label = "gate_mode",
                modifier = Modifier.fillMaxSize()
            ) { mode ->
                when (mode) {
                    GateScreenMode.LOADING -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                color = InkPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    GateScreenMode.DAILY_LIMIT_BLOCK -> {
                        DailyLimitReachedContent(
                            appName = lockedApp?.appName ?: request.appName,
                            packageName = request.packageName,
                            lockedApp = lockedApp,
                            canEarnResistXp = canEarnResistXp,
                            onGoHomeClick = { onResistAndGoHome(isDemo) }
                        )
                    }

                    GateScreenMode.SESSION_EXPIRED_PROMPT -> {
                        val canStartNewSession = !(gateConfig.strictDailyLimit &&
                            lockedApp?.isDailyLimitReached == true)
                        SessionExpiredContent(
                            appName = lockedApp?.appName ?: request.appName,
                            packageName = request.packageName,
                            lockedApp = lockedApp,
                            canEarnResistXp = canEarnResistXp,
                            canStartNewSession = canStartNewSession,
                            onCloseAndEarnXp = { onResistAndGoHome(isDemo) },
                            onStartNewSession = { startPipeline(tasks, messages, gateConfig) }
                        )
                    }

                    GateScreenMode.DEMO_COMPLETE -> {
                        DemoCompleteContent(
                            appName = request.appName,
                            packageName = request.packageName,
                            onReturnToApp = onCloseDemo
                        )
                    }

                    GateScreenMode.PIPELINE -> {
                        val currentStage = activeStages.getOrNull(currentStageIndex)
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 22.dp, vertical = 20.dp)
                        ) {
                            GateTopHeader(
                                appName = lockedApp?.appName ?: request.appName,
                                packageName = request.packageName,
                                isDemo = isDemo,
                                stages = activeStages,
                                currentStageIndex = currentStageIndex,
                                lastAwardedXp = lastAwardedXp
                            )

                            if (showMascotOnGate && mascotInsight != null) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(PaperSubtle)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val gateSpeech = rememberMascotSpeech(
                                        "${mascotName}: ${mascotInsight?.message.orEmpty()}"
                                    )
                                    CellLockMascot(
                                        mood = mascotInsight?.mood ?: MascotMood.STRICT,
                                        size = 64.dp,
                                        talking = gateSpeech.isTalking
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    // Full message, never ellipsized: scrolls inside a capped box if it is long
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(max = 150.dp)
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        SpeechText(
                                            speech = gateSpeech,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkSecondary
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            HairlineDivider()
                            Spacer(modifier = Modifier.height(16.dp))

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                AnimatedContent(
                                    targetState = currentStage,
                                    transitionSpec = {
                                        (fadeIn(tween(240)) + slideInHorizontally(
                                            animationSpec = tween(240, easing = FastOutSlowInEasing),
                                            initialOffsetX = { it / 6 }
                                        )) togetherWith (fadeOut(tween(160)) + slideOutHorizontally(
                                            animationSpec = tween(160),
                                            targetOffsetX = { -it / 6 }
                                        ))
                                    },
                                    label = "gate_stage"
                                ) { stage ->
                                    when (stage) {
                                        GateStage.TASKS -> {
                                            DailyTasksStage(
                                                tasks = tasks,
                                                requireAllTasks = gateConfig.requireAllTasksToContinue,
                                                onToggleTask = { task ->
                                                    scope.launch {
                                                        val newlyCompleted = if (isDemo) {
                                                            !task.isCompletedToday
                                                        } else {
                                                            runCatching {
                                                                appContainer.taskRepository
                                                                    .toggleTaskCompletion(task.id)
                                                            }.getOrDefault(!task.isCompletedToday)
                                                        }

                                                        tasks = tasks.map {
                                                            if (it.id == task.id) {
                                                                it.copy(isCompletedToday = newlyCompleted)
                                                            } else it
                                                        }

                                                        if (newlyCompleted) {
                                                            haptics.performHapticFeedback(
                                                                HapticFeedbackType.TextHandleMove
                                                            )
                                                            confettiBurstKey += 1
                                                            val allNowCompleted = tasks.all { it.isCompletedToday }
                                                            if (allNowCompleted) {
                                                                CelebrationSoundPlayer.playAllTasksCompleteFanfare(context)
                                                            } else {
                                                                CelebrationSoundPlayer.playTaskCompleteChime(context)
                                                            }

                                                            val earnedXp = if (!isDemo) {
                                                                runCatching {
                                                                    appContainer.gamificationRepository
                                                                        .awardTaskXpOnce(task.id, task.xpReward)
                                                                }.getOrDefault(0)
                                                            } else {
                                                                task.xpReward
                                                            }
                                                            if (earnedXp > 0) {
                                                                lastAwardedXp = earnedXp
                                                                awardedXpCounter += 1
                                                            }
                                                        }
                                                    }
                                                },
                                                onContinue = { advanceStage() }
                                            )
                                        }

                                        GateStage.MESSAGES -> {
                                            TimedMessagesStage(
                                                messages = messages,
                                                currentIndex = currentMessageIndex,
                                                onNext = {
                                                    if (currentMessageIndex + 1 < messages.size) {
                                                        currentMessageIndex += 1
                                                    } else {
                                                        advanceStage()
                                                    }
                                                }
                                            )
                                        }

                                        GateStage.PASSWORD -> {
                                            PasswordVerificationStage(
                                                input = passwordInput,
                                                completedCount = passwordCompletedCount,
                                                totalRequired = gateConfig.passwordRepeatCount.coerceAtLeast(1),
                                                errorText = passwordError,
                                                showSuccessFlash = passwordSuccessFlash,
                                                isVerifying = isVerifyingPassword,
                                                onInputChange = { newValue ->
                                                    passwordInput = newValue
                                                    if (passwordError != null) passwordError = null
                                                },
                                                onSubmit = {
                                                    if (isVerifyingPassword || passwordInput.isEmpty()) return@PasswordVerificationStage
                                                    val candidate = passwordInput
                                                    isVerifyingPassword = true
                                                    passwordError = null
                                                    scope.launch {
                                                        val matches = runCatching {
                                                            appContainer.gateConfigRepository
                                                                .verifyPassword(candidate)
                                                        }.getOrDefault(false)

                                                        if (matches) {
                                                            haptics.performHapticFeedback(
                                                                HapticFeedbackType.TextHandleMove
                                                            )
                                                            val nextCount = passwordCompletedCount + 1
                                                            passwordCompletedCount = nextCount
                                                            passwordInput = ""
                                                            passwordSuccessFlash = true
                                                            if (nextCount >= gateConfig.passwordRepeatCount.coerceAtLeast(1)) {
                                                                delay(180L)
                                                                isVerifyingPassword = false
                                                                advanceStage()
                                                            } else {
                                                                isVerifyingPassword = false
                                                            }
                                                        } else {
                                                            isVerifyingPassword = false
                                                            haptics.performHapticFeedback(
                                                                HapticFeedbackType.LongPress
                                                            )
                                                            passwordError = "Contraseña incorrecta"
                                                            passwordInput = ""
                                                        }
                                                    }
                                                }
                                            )
                                        }

                                        null -> Unit
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Quiet escape hatch on every stage
                            TextButton(
                                onClick = { onResistAndGoHome(isDemo) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            ) {
                                Text(
                                    text = if (canEarnResistXp) "Cerrar app (+25 XP)" else "Cerrar app",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = InkSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        ConfettiBurstOverlay(burstKey = confettiBurstKey)
    }
}

@Composable
private fun GateTopHeader(
    appName: String,
    packageName: String,
    isDemo: Boolean,
    stages: List<GateStage>,
    currentStageIndex: Int,
    lastAwardedXp: Int?
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(packageName = packageName, appName = appName, size = 28.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = appName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (lastAwardedXp != null) {
                SlashTag(text = "+${lastAwardedXp} XP", color = StatusLiveGreen)
            } else if (isDemo) {
                SlashTag(text = "/DEMO", color = InkMuted)
            }
        }

        if (stages.size > 1) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                stages.forEachIndexed { idx, stage ->
                    val done = idx < currentStageIndex
                    val active = idx == currentStageIndex
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    when {
                                        done -> StatusLiveGreen
                                        active -> InkPrimary
                                        else -> Hairline
                                    }
                                )
                        )
                        Text(
                            text = stage.label,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = when {
                                done -> StatusLiveGreen
                                active -> InkPrimary
                                else -> InkMuted
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyTasksStage(
    tasks: List<DailyTask>,
    requireAllTasks: Boolean,
    onToggleTask: (DailyTask) -> Unit,
    onContinue: () -> Unit
) {
    val completedCount = tasks.count { it.isCompletedToday }
    val allCompleted = tasks.all { it.isCompletedToday }
    val canContinue = !requireAllTasks || allCompleted

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = "Tareas de hoy",
                style = MaterialTheme.typography.headlineMedium,
                color = InkPrimary
            )
            Text(
                text = "$completedCount/${tasks.size}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = if (allCompleted) StatusLiveGreen else InkMuted
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        CleanProgressTrack(
            progress = if (tasks.isEmpty()) 1f else completedCount.toFloat() / tasks.size.toFloat(),
            color = if (allCompleted) StatusLiveGreen else InkPrimary,
            height = 3.dp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            tasks.forEach { task ->
                GateFlatTaskRow(
                    task = task,
                    onClick = { onToggleTask(task) }
                )
                HairlineDivider()
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (!canContinue) {
            Text(
                text = "Completá todas tus tareas para continuar",
                style = MaterialTheme.typography.bodySmall,
                color = StatusWarnAmber,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
        }

        Button(
            onClick = onContinue,
            enabled = canContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = InkPrimary,
                contentColor = PaperWhite,
                disabledContainerColor = PaperHover,
                disabledContentColor = InkMuted
            )
        ) {
            Text(
                text = "Continuar",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

@Composable
private fun GateFlatTaskRow(
    task: DailyTask,
    onClick: () -> Unit
) {
    val checked = task.isCompletedToday
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(21.dp)
                .clip(CircleShape)
                .background(if (checked) InkPrimary else HairlineStrong),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Completada",
                    tint = PaperWhite,
                    modifier = Modifier.size(13.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(PaperWhite)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (checked) InkMuted else InkPrimary,
                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
            )
            if (task.description.isNotBlank()) {
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        QuietXpTag(
            xp = task.xpReward,
            color = if (checked) StatusLiveGreen else InkMuted
        )
    }
}

@Composable
private fun TimedMessagesStage(
    messages: List<GateMessage>,
    currentIndex: Int,
    onNext: () -> Unit
) {
    val safeIndex = currentIndex.coerceIn(0, (messages.size - 1).coerceAtLeast(0))
    val currentMessage = messages.getOrNull(safeIndex) ?: return
    val totalWait = currentMessage.waitSeconds.coerceAtLeast(0)

    var remainingSeconds by remember(safeIndex, currentMessage.id) {
        mutableIntStateOf(totalWait)
    }

    LaunchedEffect(safeIndex, currentMessage.id) {
        remainingSeconds = totalWait
        while (remainingSeconds > 0) {
            delay(1_000L)
            remainingSeconds = (remainingSeconds - 1).coerceAtLeast(0)
        }
    }

    val isLastMessage = safeIndex >= messages.lastIndex
    val isReady = remainingSeconds == 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Mensaje ${safeIndex + 1} de ${messages.size}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = InkMuted
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = currentMessage.text,
                style = MaterialTheme.typography.headlineSmall.copy(
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = InkPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(34.dp))

            CountdownRing(
                remainingSeconds = remainingSeconds,
                totalSeconds = totalWait.coerceAtLeast(1),
                size = 136.dp
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onNext,
            enabled = isReady,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = InkPrimary,
                contentColor = PaperWhite,
                disabledContainerColor = PaperHover,
                disabledContentColor = InkMuted
            )
        ) {
            Text(
                text = when {
                    !isReady -> "Esperá ${remainingSeconds}s"
                    isLastMessage -> "Continuar"
                    else -> "Siguiente mensaje"
                },
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

@Composable
private fun PasswordVerificationStage(
    input: String,
    completedCount: Int,
    totalRequired: Int,
    errorText: String?,
    showSuccessFlash: Boolean,
    isVerifying: Boolean,
    onInputChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    var passwordVisible by remember { mutableStateOf(false) }
    val currentStepDisplay = (completedCount + 1).coerceAtMost(totalRequired)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Contraseña",
                style = MaterialTheme.typography.headlineMedium,
                color = InkPrimary
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Confirmación $currentStepDisplay de $totalRequired",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Clean minimal step dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(totalRequired) { idx ->
                    val done = idx < completedCount
                    val active = idx == completedCount
                    Box(
                        modifier = Modifier
                            .width(if (active) 24.dp else 8.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                when {
                                    done -> StatusLiveGreen
                                    active -> InkPrimary
                                    else -> Hairline
                                }
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            OutlinedTextField(
                value = input,
                onValueChange = onInputChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Ingresá tu contraseña") },
                singleLine = true,
                isError = errorText != null,
                shape = RoundedCornerShape(12.dp),
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Mostrar",
                            tint = InkMuted
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = InkPrimary,
                    unfocusedBorderColor = HairlineStrong,
                    errorBorderColor = StatusErrorRed,
                    focusedLabelColor = InkPrimary,
                    unfocusedLabelColor = InkSecondary,
                    cursorColor = InkPrimary,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary
                )
            )

            AnimatedVisibility(visible = errorText != null) {
                Text(
                    text = errorText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusErrorRed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            }

            AnimatedVisibility(visible = showSuccessFlash && errorText == null) {
                Text(
                    text = "Correcto. Seguí con la próxima confirmación.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusLiveGreen,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onSubmit,
            enabled = input.isNotEmpty() && !isVerifying,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = InkPrimary,
                contentColor = PaperWhite,
                disabledContainerColor = PaperHover,
                disabledContentColor = InkMuted
            )
        ) {
            if (isVerifying) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = PaperWhite
                )
            } else {
                Text(
                    text = "Confirmar",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}

@Composable
private fun DailyLimitReachedContent(
    appName: String,
    packageName: String,
    lockedApp: LockedApp?,
    canEarnResistXp: Boolean,
    onGoHomeClick: () -> Unit
) {
    val usedSeconds = lockedApp?.usedTodaySeconds ?: 0L
    val limitMinutes = lockedApp?.dailyLimitMinutes ?: 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(packageName = packageName, appName = appName, size = 28.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Text(text = appName, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Spacer(modifier = Modifier.weight(1f))
            SlashTag(text = "/TOPE DIARIO", color = BrandVermilion)
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Límite diario alcanzado",
                style = MaterialTheme.typography.headlineLarge,
                color = InkPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (limitMinutes > 0) {
                    "${formatDuration(usedSeconds)} de ${formatMinutesShort(limitMinutes)} usados hoy"
                } else {
                    formatDuration(usedSeconds)
                },
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = StatusErrorRed
            )
            Spacer(modifier = Modifier.height(16.dp))
            CleanProgressTrack(progress = 1f, color = BrandVermilion, height = 4.dp)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Ya cumpliste tu cupo de hoy en esta app. Mañana se reinicia automáticamente.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
                textAlign = TextAlign.Center
            )
        }

        Button(
            onClick = onGoHomeClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = InkPrimary,
                contentColor = PaperWhite
            )
        ) {
            Text(
                text = if (canEarnResistXp) "Volver al inicio (+25 XP)" else "Volver al inicio",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

@Composable
private fun SessionExpiredContent(
    appName: String,
    packageName: String,
    lockedApp: LockedApp?,
    canEarnResistXp: Boolean,
    canStartNewSession: Boolean,
    onCloseAndEarnXp: () -> Unit,
    onStartNewSession: () -> Unit
) {
    val usedToday = lockedApp?.usedTodaySeconds ?: 0L
    val dailyLimitSec = lockedApp?.dailyLimitSeconds ?: 0L
    val remainingToday = lockedApp?.remainingTodaySeconds ?: 0L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(packageName = packageName, appName = appName, size = 28.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Text(text = appName, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Spacer(modifier = Modifier.weight(1f))
            SlashTag(text = "/SESIÓN FIN", color = StatusWarnAmber)
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Se terminó tu sesión",
                style = MaterialTheme.typography.headlineLarge,
                color = InkPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (dailyLimitSec > 0L) {
                Text(
                    text = "Usado hoy: ${formatDuration(usedToday)} · Quedan ${formatDuration(remainingToday)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                    color = InkSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                CleanProgressTrack(
                    progress = (usedToday.toFloat() / dailyLimitSec.toFloat()).coerceIn(0f, 1f),
                    color = InkPrimary,
                    height = 4.dp
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Buen momento para frenar acá y seguir con tus objetivos del día.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
                textAlign = TextAlign.Center
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onCloseAndEarnXp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = InkPrimary,
                    contentColor = PaperWhite
                )
            ) {
                Text(
                    text = if (canEarnResistXp) "Cerrar app (+25 XP)" else "Cerrar app",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }
            if (canStartNewSession) {
                OutlinedButton(
                    onClick = onStartNewSession,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, HairlineStrong),
                    contentPadding = PaddingValues(horizontal = 16.dp)
                ) {
                    Text(
                        text = "Iniciar nueva sesión",
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun DemoCompleteContent(
    appName: String,
    packageName: String,
    onReturnToApp: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(packageName = packageName, appName = appName, size = 28.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Text(text = appName, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Spacer(modifier = Modifier.weight(1f))
            SlashTag(text = "/DESBLOQUEADO", color = StatusLiveGreen)
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Flujo completado",
                style = MaterialTheme.typography.headlineLarge,
                color = InkPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "En uso real, ahora arrancaría tu sesión con cuenta regresiva en segundo plano.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
                textAlign = TextAlign.Center
            )
        }

        Button(
            onClick = onReturnToApp,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = InkPrimary,
                contentColor = PaperWhite
            )
        ) {
            Text(
                text = "Volver a Live NOW",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        }
    }
}
