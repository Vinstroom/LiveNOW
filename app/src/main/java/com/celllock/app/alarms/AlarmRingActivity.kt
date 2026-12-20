package com.celllock.app.alarms

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.celllock.app.domain.CellLockAppProvider
import com.celllock.app.domain.model.AlarmResponse
import com.celllock.app.domain.model.DailyTask
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.domain.model.TaskAlarm
import com.celllock.app.ui.components.CellLockMascot
import com.celllock.app.ui.components.CleanProgressTrack
import com.celllock.app.ui.components.SpeechText
import com.celllock.app.ui.components.rememberMascotSpeech
import com.celllock.app.ui.theme.CellLockTheme
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperWhite
import com.celllock.app.ui.theme.StatusLiveGreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Full-screen, immersive "EY! ¿Tomaste tus 500 ml?" prompt with Sí / No / Posponer. */
class AlarmRingActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_RING_IN_APP = "extra_ring_in_app"
        private const val RING_TIMEOUT_MS = 10 * 60_000L
        private const val SPEECH_HEAD_START_MS = 2_600L

        private const val ACTION_REFRONT = "com.celllock.app.alarm.REFRONT"
        private const val SPOTIFY_REFRONT_MS = 1_800L
        private const val SPOTIFY_FALLBACK_MS = 3_500L

        fun refrontIntent(context: Context): Intent =
            Intent(context, AlarmRingActivity::class.java)
                .setAction(ACTION_REFRONT)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)

        fun createIntent(context: Context, alarmId: Long, ringInApp: Boolean = false): Intent =
            Intent(context, AlarmRingActivity::class.java).apply {
                putExtra(TaskAlarmScheduler.EXTRA_ALARM_ID, alarmId)
                putExtra(EXTRA_RING_IN_APP, ringInApp)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_NO_USER_ACTION
                )
            }
    }

    private var alarm by mutableStateOf<TaskAlarm?>(null)
    private var task by mutableStateOf<DailyTask?>(null)
    private var mascotName by mutableStateOf("Meek")
    private var answered by mutableStateOf<AlarmResponse?>(null)

    private var mediaPlayer: MediaPlayer? = null
    private var spotifyStarted = false
    private var vibrator: Vibrator? = null
    private var ringJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        goImmersive()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            // Leaving without answering = "Posponer", so the reminder isn't lost.
            override fun handleOnBackPressed() = onAnswer(AlarmResponse.SNOOZED)
        })

        handleIntent(intent)

        setContent {
            CellLockTheme {
                AlarmRingScreen(
                    alarm = alarm,
                    task = task,
                    mascotName = mascotName,
                    answered = answered,
                    onAnswer = ::onAnswer,
                    onTellMeek = ::onTellMeek
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Just coming back to the front after starting Spotify: keep the current state.
        if (intent.action == ACTION_REFRONT) return
        setIntent(intent)
        answered = null
        handleIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) goImmersive()
    }

    private fun handleIntent(intent: Intent?) {
        val alarmId = intent?.getLongExtra(TaskAlarmScheduler.EXTRA_ALARM_ID, -1L) ?: -1L
        val ringInApp = intent?.getBooleanExtra(EXTRA_RING_IN_APP, false) ?: false
        val container = (application as? CellLockAppProvider)?.appContainer
        if (alarmId <= 0L || container == null) {
            finish()
            return
        }
        lifecycleScope.launch {
            val loaded = container.taskAlarmRepository.getAlarm(alarmId)
            if (loaded == null) {
                TaskAlarmNotifier.dismiss(this@AlarmRingActivity, alarmId)
                finish()
                return@launch
            }
            mascotName = runCatching { container.aiCoachRepository.getConfig().mascotName }
                .getOrNull()?.ifBlank { null } ?: "Meek"
            task = container.taskRepository.getTask(loaded.taskId)
            alarm = loaded
            if (ringInApp) startRinging()
        }
    }

    /** Lets the mascot say its line first, then rings until answered (max 10 min). */
    private fun startRinging() {
        ringJob?.cancel()
        ringJob = lifecycleScope.launch {
            delay(SPEECH_HEAD_START_MS)
            if (answered != null) return@launch
            playAlarmSound()
            delay(RING_TIMEOUT_MS)
            stopRinging()
        }
    }

    private fun playAlarmSound() {
        val sound = alarm?.sound ?: AlarmSounds.DEFAULT
        if (sound.isSpotify && AlarmSounds.launchSpotify(this, sound)) {
            spotifyStarted = true
            lifecycleScope.launch {
                // Spotify comes to the front to start the song; bring the alarm back on top.
                delay(SPOTIFY_REFRONT_MS)
                if (answered == null) {
                    runCatching { startActivity(refrontIntent(this@AlarmRingActivity)) }
                }
                delay(SPOTIFY_FALLBACK_MS)
                // Nothing playing (no Premium, logged out, phone locked…) → normal alarm.
                if (answered == null && !AlarmSounds.isMusicPlaying(this@AlarmRingActivity)) {
                    mediaPlayer = AlarmSounds.createPlayer(this@AlarmRingActivity, AlarmSounds.DEFAULT, asAlarm = true, loop = true)
                }
            }
        } else {
            mediaPlayer = AlarmSounds.createPlayer(this, sound, asAlarm = true, loop = true)
        }
        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Vibrator::class.java)
            }
            vibrator = vib
            vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 600L, 500L), 0))
        }
    }

    private fun stopRinging() {
        ringJob?.cancel()
        ringJob = null
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        runCatching { vibrator?.cancel() }
        vibrator = null
        if (spotifyStarted) {
            spotifyStarted = false
            runCatching { AlarmSounds.pauseMedia(this) }
        }
    }

    private fun onAnswer(response: AlarmResponse) {
        val current = alarm ?: run {
            finish()
            return
        }
        if (answered != null) return
        answered = response
        stopRinging()
        TaskAlarmNotifier.dismiss(this, current.id)
        TaskAlarmEngine.answerAsync(this, current.id, response)
        lifecycleScope.launch {
            delay(if (response == AlarmResponse.YES) 2_200L else 1_400L)
            finish()
        }
    }

    /** Meal reminder: stop ringing and open the voice capture in Alimentación. */
    private fun onTellMeek() {
        val current = alarm ?: run {
            finish()
            return
        }
        val mealType = task?.mealType?.ifBlank { null } ?: return onAnswer(AlarmResponse.YES)
        if (answered != null) return
        stopRinging()
        TaskAlarmNotifier.dismiss(this, current.id)
        // If the meal never gets logged the reminder comes back after the snooze;
        // once it's logged the snooze is skipped (task completed).
        TaskAlarmEngine.answerAsync(this, current.id, AlarmResponse.SNOOZED)
        runCatching { startActivity(com.celllock.app.MainActivity.mealIntent(this, mealType)) }
        finish()
    }

    override fun onDestroy() {
        stopRinging()
        super.onDestroy()
    }

    private fun goImmersive() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

@Composable
private fun AlarmRingScreen(
    alarm: TaskAlarm?,
    task: DailyTask?,
    mascotName: String,
    answered: AlarmResponse?,
    onAnswer: (AlarmResponse) -> Unit,
    onTellMeek: () -> Unit = {}
) {
    val isMeal = task?.isMealTask == true
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFFFFE3CC), Color(0xFFFFF1E6), PaperWhite)
                )
            )
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        if (alarm == null) {
            CircularProgressIndicator(color = InkPrimary, strokeWidth = 2.dp)
            return@Box
        }

        val dose = alarm.amount.takeIf { it > 0 } ?: task?.effectiveStep ?: 0
        val line = when (answered) {
            AlarmResponse.YES -> if (task?.isQuantified == true) {
                val newTotal = task.progressToday + dose
                if (newTotal >= task.targetAmount) "¡Meta cumplida! ${task.formatAmount(newTotal)} hoy 🎉"
                else "¡Bien ahí! Vas ${task.formatAmount(newTotal)} de ${task.formatAmount(task.targetAmount)}."
            } else "¡Bien ahí! Lo marco como hecho 🎉"
            AlarmResponse.NO -> "Ok, lo anoto. ¡La próxima seguro!"
            AlarmResponse.SNOOZED -> "Dale, te vuelvo a preguntar en ${alarm.snoozeMinutes} minutos."
            else -> "EY! ${alarm.question}"
        }
        val speech = rememberMascotSpeech(line, replay = true)

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = alarm.timeLabel,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 64.sp
                    ),
                    color = InkPrimary
                )
                Text(
                    text = "$mascotName · ${alarm.taskTitle}",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkSecondary,
                    textAlign = TextAlign.Center
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val mood = when (answered) {
                    AlarmResponse.YES -> MascotMood.CHEERING
                    AlarmResponse.NO -> MascotMood.SLEEPY
                    AlarmResponse.SNOOZED -> MascotMood.THINKING
                    else -> MascotMood.HAPPY
                }
                CellLockMascot(mood = mood, size = 250.dp, talking = speech.isTalking)
                Spacer(modifier = Modifier.height(16.dp))
                // Speech bubble
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(PaperWhite)
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SpeechText(
                        speech = speech,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            lineHeight = 32.sp,
                            textAlign = TextAlign.Center
                        ),
                        color = InkPrimary
                    )
                }
                if (task?.isQuantified == true && answered == null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Hoy: ${task.progressLabel}",
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFont),
                        color = InkSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    CleanProgressTrack(
                        progress = task.progressFraction,
                        color = InkPrimary,
                        trackColor = Color(0x1F111827),
                        height = 6.dp,
                        modifier = Modifier.fillMaxWidth(0.7f)
                    )
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                val enabled = answered == null
                Button(
                    onClick = { if (isMeal) onTellMeek() else onAnswer(AlarmResponse.YES) },
                    enabled = enabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(66.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusLiveGreen,
                        contentColor = PaperWhite
                    )
                ) {
                    Text(
                        when {
                            isMeal -> "🎤  Contarle a $mascotName"
                            dose > 0 && task?.isQuantified == true -> "Sí ✓  +${task.formatAmount(dose)}"
                            else -> "Sí ✓"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { onAnswer(AlarmResponse.NO) },
                        enabled = enabled,
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(if (isMeal) "No comí" else "No", color = InkPrimary, style = MaterialTheme.typography.titleMedium)
                    }
                    Button(
                        onClick = { onAnswer(AlarmResponse.SNOOZED) },
                        enabled = enabled,
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = InkPrimary,
                            contentColor = PaperWhite
                        )
                    ) {
                        Text("Posponer ${alarm.snoozeMinutes}m", style = MaterialTheme.typography.titleMedium)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
