package com.celllock.app.enforcement

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.foundation.layout.ColumnScope
import com.celllock.app.ui.components.MeadowHero
import com.celllock.app.ui.components.MeadowInk
import com.celllock.app.ui.components.MeadowSpeech
import com.celllock.app.ui.components.PixelProgress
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
    var weighedTodayState by remember(request.requestNonce) { mutableStateOf(true) }
    // Ticks every 15 s so Meek's line keeps changing while you are on the gate.
    var meekTick by remember(request.requestNonce) { mutableIntStateOf(0) }
    LaunchedEffect(request.requestNonce) {
        while (true) {
            delay(15_000L)
            meekTick++
        }
    }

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
            weighedTodayState = weighedToday
            // Only use the AI insight while it is fresh; otherwise Meek talks about what's happening now.
            val freshInsight = cachedInsight?.takeIf {
                System.currentTimeMillis() - it.timestampMillis < 3 * 60 * 60 * 1000L &&
                    java.time.Instant.ofEpochMilli(it.timestampMillis).atZone(java.time.ZoneId.systemDefault())
                        .toLocalDate() == java.time.LocalDate.now()
            }
            mascotInsight = freshInsight ?: run {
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
                .navigationBarsPadding()
                .imePadding(),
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
                        Column(modifier = Modifier.fillMaxSize()) {
                            GateHero(
                                appName = lockedApp?.appName ?: request.appName,
                                packageName = request.packageName,
                                tag = when {
                                    lastAwardedXp != null -> "+${lastAwardedXp} XP"
                                    isDemo -> "DEMO"
                                    else -> null
                                },
                                tagColor = if (lastAwardedXp != null) StatusLiveGreen else InkMuted,
                                speech = if (showMascotOnGate) {
                                    val line = gateMeekLine(
                                        stage = currentStage,
                                        tasks = tasks,
                                        appName = lockedApp?.appName ?: request.appName,
                                        usedMinutes = ((lockedApp?.usedTodaySeconds ?: 0L) / 60L).toInt(),
                                        weighedToday = weighedTodayState,
                                        messagesTotal = messages.size,
                                        messageIndex = currentMessageIndex,
                                        passwordDone = passwordCompletedCount,
                                        passwordTotal = gateConfig.passwordRepeatCount,
                                        aiInsight = mascotInsight,
                                        tick = meekTick
                                    )
                                    MeadowSpeech(message = line.message, mood = line.mood, name = mascotName)
                                } else null,
                                sky = { GateStageStrip(stages = activeStages, currentStageIndex = currentStageIndex) }
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 8.dp)
                            ) {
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
                                    text = if (canEarnResistXp) "Cerrar app · +25 XP" else "Cerrar app",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                                    color = InkSecondary
                                )
                            }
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
                text = "▚ TAREAS DE HOY",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                color = InkPrimary
            )
            Text(
                text = "$completedCount/${tasks.size}",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = if (allCompleted) StatusLiveGreen else InkMuted
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        PixelProgress(
            fraction = if (tasks.isEmpty()) 1f else completedCount.toFloat() / tasks.size.toFloat(),
            color = if (allCompleted) StatusLiveGreen else InkPrimary,
            trackColor = Hairline,
            segments = tasks.size.coerceIn(4, 24),
            height = 7.dp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(PaperSubtle)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp)
        ) {
            tasks.forEachIndexed { i, task ->
                if (i > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Hairline)
                    )
                }
                GateFlatTaskRow(
                    task = task,
                    onClick = { onToggleTask(task) }
                )
            }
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

        GateCtaButton(
            text = if (canContinue) "Continuar" else "Completá tus tareas",
            enabled = canContinue,
            onClick = onContinue
        )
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
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (checked) StatusLiveGreen else PaperWhite),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Completada",
                    tint = PaperWhite,
                    modifier = Modifier.size(16.dp)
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

        Text(
            text = "+${task.xpReward} XP",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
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
                text = "▚ MENSAJE ${safeIndex + 1} DE ${messages.size}",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                color = InkPrimary,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(PaperSubtle)
                    .padding(horizontal = 18.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = currentMessage.text,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        lineHeight = 29.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = InkPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = if (remainingSeconds > 0) "${remainingSeconds}s" else "✓",
                    style = MaterialTheme.typography.displaySmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = if (remainingSeconds > 0) InkPrimary else StatusLiveGreen
                )
                Spacer(modifier = Modifier.height(8.dp))
                PixelProgress(
                    fraction = if (totalWait <= 0) 1f else 1f - remainingSeconds.toFloat() / totalWait,
                    color = if (remainingSeconds > 0) InkPrimary else StatusLiveGreen,
                    trackColor = Hairline,
                    segments = 24,
                    height = 8.dp
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        GateCtaButton(
            text = when {
                !isReady -> "Esperá ${remainingSeconds}s"
                isLastMessage -> "Continuar"
                else -> "Siguiente mensaje"
            },
            enabled = isReady,
            onClick = onNext
        )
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

        GateCtaButton(
            text = if (isVerifying) "Verificando…" else "Confirmar",
            enabled = input.isNotEmpty() && !isVerifying,
            onClick = onSubmit
        )
    }
}

/** Stage CTA: dark green pixel button; soft grey while disabled. */
@Composable
private fun GateCtaButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .gatePressable(enabled = enabled, base = if (enabled) Color(0xFF1E3A2E) else PaperSubtle, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (enabled) Color(0xFF9FE0B5) else Hairline),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "▶",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (enabled) Color(0xFF1E3A2E) else InkMuted
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
            color = if (enabled) PaperWhite else InkMuted,
            modifier = Modifier.weight(1f)
        )
        Text("›", style = MaterialTheme.typography.titleLarge, color = if (enabled) Color(0xFF9FE0B5) else InkMuted)
    }
}

/** Gate version of the Home meadow: app icon + name on the sky, Meek on the grass. */
@Composable
private fun GateHero(
    appName: String,
    packageName: String,
    tag: String?,
    tagColor: Color,
    speech: MeadowSpeech?,
    sky: @Composable ColumnScope.() -> Unit = {},
    ground: @Composable ColumnScope.() -> Unit = {}
) {
    MeadowHero(
        title = appName,
        onOpenMenu = null,
        sidePadding = 0.dp,
        speech = speech,
        mascotSize = 88.dp,
        topBar = {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xE6FFFFFF)),
                contentAlignment = Alignment.Center
            ) {
                AppIcon(packageName = packageName, appName = appName, size = 26.dp)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = appName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MeadowInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (tag != null) {
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = tagColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xE6FFFFFF))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        },
        sky = sky,
        ground = ground
    )
}

/** "ANTES DE ENTRAR" + one pixel bar per gate stage. */
@Composable
private fun GateStageStrip(stages: List<GateStage>, currentStageIndex: Int) {
    if (stages.isEmpty()) return
    Text(
        text = "ANTES DE ENTRAR · ${(currentStageIndex + 1).coerceAtMost(stages.size)}/${stages.size}",
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
        color = MeadowInk.copy(alpha = 0.85f)
    )
    Spacer(modifier = Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        stages.forEachIndexed { idx, stage ->
            val done = idx < currentStageIndex
            val active = idx == currentStageIndex
            Column(modifier = Modifier.weight(1f)) {
                PixelProgress(
                    fraction = when {
                        done -> 1f
                        active -> 0.5f
                        else -> 0f
                    },
                    color = if (done) Color(0xFF1E7A4C) else MeadowInk,
                    trackColor = Color(0x80FFFFFF),
                    segments = 10,
                    height = 7.dp
                )
                Text(
                    text = (if (done) "✓ " else "") + stage.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFont,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                    ),
                    color = MeadowInk.copy(alpha = if (active || done) 1f else 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
    }
}

/** Dark primary action, same family as the Focus/Alimentación CTAs. */
@Composable
private fun GatePrimaryButton(text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .gatePressable(enabled = true, base = Color(0xFF1E3A2E), onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF9FE0B5)),
            contentAlignment = Alignment.Center
        ) {
            Text("⌂", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color(0xFF1E3A2E))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
            color = PaperWhite,
            modifier = Modifier.weight(1f)
        )
        Text("›", style = MaterialTheme.typography.titleLarge, color = Color(0xFF9FE0B5))
    }
}

@Composable
private fun GateSecondaryButton(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
        color = InkPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .gatePressable(enabled = true, base = PaperSubtle, onClick = onClick)
            .padding(vertical = 14.dp)
    )
}

/** Shared layout for the end states: meadow hero on top, a stat card and the actions below. */
@Composable
private fun GateEndState(
    appName: String,
    packageName: String,
    tag: String,
    tagColor: Color,
    headline: String,
    detail: String?,
    meekLine: String,
    meekMood: MascotMood,
    progress: Float?,
    progressColor: Color,
    actions: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        GateHero(
            appName = appName,
            packageName = packageName,
            tag = tag,
            tagColor = tagColor,
            speech = MeadowSpeech(message = meekLine, mood = meekMood),
            sky = {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold,
                        shadow = Shadow(color = Color(0x66FFFFFF), offset = Offset(0f, 3f), blurRadius = 0f)
                    ),
                    color = MeadowInk
                )
                if (detail != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                        color = MeadowInk,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xD9FFFFFF))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (progress != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    PixelProgress(
                        fraction = progress,
                        color = progressColor,
                        trackColor = Color(0x80FFFFFF),
                        segments = 30,
                        height = 8.dp
                    )
                }
            }
        )
        Spacer(modifier = Modifier.weight(1f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = actions
        )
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
    GateEndState(
        appName = appName,
        packageName = packageName,
        tag = "TOPE DIARIO",
        tagColor = BrandVermilion,
        headline = "Límite diario alcanzado",
        detail = if (limitMinutes > 0) {
            "${formatDuration(usedSeconds)} de ${formatMinutesShort(limitMinutes)} hoy"
        } else formatDuration(usedSeconds),
        meekLine = "Ya cumpliste tu cupo de hoy en $appName. Mañana se reinicia solo: hoy, a otra cosa.",
        meekMood = MascotMood.STRICT,
        progress = 1f,
        progressColor = BrandVermilion
    ) {
        GatePrimaryButton(
            text = if (canEarnResistXp) "Volver al inicio · +25 XP" else "Volver al inicio",
            onClick = onGoHomeClick
        )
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
    GateEndState(
        appName = appName,
        packageName = packageName,
        tag = "SESIÓN FIN",
        tagColor = StatusWarnAmber,
        headline = "Se terminó tu sesión",
        detail = if (dailyLimitSec > 0L) {
            "usado ${formatDuration(usedToday)} · quedan ${formatDuration(remainingToday)}"
        } else null,
        meekLine = "Buen momento para frenar acá y seguir con tus objetivos del día. Cerrar ahora también suma.",
        meekMood = MascotMood.THINKING,
        progress = if (dailyLimitSec > 0L) (usedToday.toFloat() / dailyLimitSec.toFloat()).coerceIn(0f, 1f) else null,
        progressColor = MeadowInk
    ) {
        GatePrimaryButton(
            text = if (canEarnResistXp) "Cerrar app · +25 XP" else "Cerrar app",
            onClick = onCloseAndEarnXp
        )
        if (canStartNewSession) {
            GateSecondaryButton(text = "Iniciar nueva sesión", onClick = onStartNewSession)
        }
    }
}

@Composable
private fun DemoCompleteContent(
    appName: String,
    packageName: String,
    onReturnToApp: () -> Unit
) {
    GateEndState(
        appName = appName,
        packageName = packageName,
        tag = "DESBLOQUEADO",
        tagColor = StatusLiveGreen,
        headline = "Flujo completado",
        detail = null,
        meekLine = "¡Listo! En uso real, ahora arrancaría tu sesión con cuenta regresiva en segundo plano.",
        meekMood = MascotMood.HAPPY,
        progress = null,
        progressColor = MeadowInk
    ) {
        GatePrimaryButton(text = "Volver a Live NOW", onClick = onReturnToApp)
    }
}

/**
 * Button feel for the gate: no grey ripple over the dark green; instead the button sinks a
 * little and its colour deepens while pressed.
 */
@Composable
private fun Modifier.gatePressable(enabled: Boolean, base: Color, onClick: () -> Unit): Modifier {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        label = "gate_press"
    )
    val bg = if (pressed && enabled) androidx.compose.ui.graphics.lerp(base, Color.Black, 0.18f) else base
    return this
        .then(Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        })
        .background(bg)
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * What Meek says on the gate. It reacts to the current stage and to what you just did
 * (ticking a task, reading a message, typing the password) and rotates every [tick].
 */
private fun gateMeekLine(
    stage: GateStage?,
    tasks: List<DailyTask>,
    appName: String,
    usedMinutes: Int,
    weighedToday: Boolean,
    messagesTotal: Int,
    messageIndex: Int,
    passwordDone: Int,
    passwordTotal: Int,
    aiInsight: AiCoachInsight?,
    tick: Int
): AiCoachInsight {
    val total = tasks.size
    val done = tasks.count { it.isCompletedToday }
    val pending = total - done
    fun pick(vararg options: String): String = options[Math.floorMod(tick, options.size)]

    return when (stage) {
        GateStage.TASKS -> when {
            total == 0 -> AiCoachInsight(message = "No tenés tareas hoy. Seguimos.", mood = MascotMood.HAPPY)
            pending == 0 -> AiCoachInsight(
                message = pick(
                    "¡Las $total tareas listas! Tocá Continuar.",
                    "Todo tildado. Así me gusta. Dale a Continuar."
                ),
                mood = MascotMood.CHEERING
            )
            done == 0 -> AiCoachInsight(
                message = pick(
                    "Antes de entrar a $appName, tildá tus $total tareas de hoy.",
                    "Arrancá por la más fácil. Te quedan $pending.",
                    if (!weighedToday) "Todavía no te pesaste hoy. ¿Arrancamos por ahí?" else "Una tarea a la vez. Te quedan $pending.",
                    aiInsight?.message ?: "Primero lo importante, después $appName."
                ),
                mood = MascotMood.STRICT
            )
            else -> AiCoachInsight(
                message = pick(
                    "¡Bien! Ya hiciste $done de $total. ${if (pending == 1) "Falta 1." else "Faltan $pending."}",
                    "Vas $done/$total. No aflojes ahora.",
                    "${if (pending == 1) "Una sola tarea" else "$pending tareas"} y entrás. Vos podés."
                ),
                mood = MascotMood.PROUD
            )
        }

        GateStage.MESSAGES -> AiCoachInsight(
            message = pick(
                if (messagesTotal > 1) "Mensaje ${messageIndex + 1} de $messagesTotal. Lo escribiste vos para este momento." else "Leé tu mensaje con calma. Lo escribiste vos para este momento.",
                "Respirá hondo mientras corre el tiempo.",
                "¿De verdad necesitás $appName ahora?"
            ),
            mood = MascotMood.THINKING
        )

        GateStage.PASSWORD -> {
            val left = (passwordTotal - passwordDone).coerceAtLeast(0)
            AiCoachInsight(
                message = when {
                    left == 0 -> "¡Listo! Abriendo $appName."
                    passwordDone == 0 -> pick(
                        "Escribí tu contraseña${if (passwordTotal > 1) " $passwordTotal veces" else ""}.",
                        "Último paso: la contraseña."
                    )
                    else -> "Bien. ${if (left == 1) "Una vez más" else "$left veces más"}."
                },
                mood = if (left == 0) MascotMood.CHEERING else MascotMood.STRICT
            )
        }

        null -> AiCoachInsight(
            message = pick(
                if (usedMinutes >= 20) "Ya llevás ${usedMinutes}m en $appName hoy. Pensalo dos veces." else "¿Seguro que querés abrir $appName?",
                aiInsight?.message ?: "Cerrar ahora también suma XP."
            ),
            mood = MascotMood.STRICT
        )
    }
}
