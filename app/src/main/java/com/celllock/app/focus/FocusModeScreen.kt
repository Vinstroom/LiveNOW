package com.celllock.app.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.celllock.app.domain.model.FocusResult
import com.celllock.app.domain.model.FocusRules
import com.celllock.app.domain.model.FocusSession
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.ui.components.CellLockMascot
import com.celllock.app.ui.components.ConfettiBurstOverlay
import com.celllock.app.ui.components.GuardRequest
import com.celllock.app.ui.components.MeekPleas
import com.celllock.app.ui.components.ProtectionGuardDialog
import com.celllock.app.ui.components.SpeechText
import com.celllock.app.ui.components.rememberMascotSpeech
import com.celllock.app.ui.theme.MonoFont
import kotlinx.coroutines.delay
import kotlin.math.sin

private val ForestInk = Color(0xFF1E3A2E)

/**
 * The Focus Mode wall: a windy forest, Meek, and how much time is left. Shown when any app is
 * opened during Focus Mode and over Live NOW itself.
 *
 * @param blockedAppName app the user just tried to open, if any (Meek calls it out).
 * @param attemptKey changes on every new attempt so Meek speaks again.
 */
@Composable
fun FocusModeScreen(
    session: FocusSession?,
    result: FocusResult?,
    blockedAppName: String?,
    attemptKey: Int,
    onSessionExpired: () -> Unit,
    onAbortConfirmed: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val time by rememberSceneTime()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var guard by remember { mutableStateOf<GuardRequest?>(null) }

    LaunchedEffect(session) {
        while (session != null) {
            now = System.currentTimeMillis()
            if (session.isOver(now)) {
                onSessionExpired()
                break
            }
            delay(250L)
        }
    }

    val remaining = session?.remainingMillis(now) ?: 0L
    val line = remember(attemptKey, result, session?.startedAtMillis) {
        val left = FocusRules.formatMinutesLeft(session?.remainingMillis() ?: 0L)
        when {
            result is FocusResult.Completed ->
                "¡LO LOGRASTE! ${result.minutes} minutos de foco puro. Te ganaste ${result.xpEarned} XP."
            result is FocusResult.Aborted ->
                "Bueno... saliste antes y perdiste ${result.xpLost} XP. La próxima lo logramos juntos."
            blockedAppName != null ->
                "¿$blockedAppName? Nop. Todavía queda $left en Focus Mode."
            else -> "Todavía queda $left en Focus Mode. Respirá, yo cuido el teléfono."
        }
    }
    val speech = rememberMascotSpeech(line, replay = true)
    val mood = when (result) {
        is FocusResult.Completed -> MascotMood.CHEERING
        is FocusResult.Aborted -> MascotMood.SLEEPY
        null -> if (blockedAppName != null) MascotMood.STRICT else MascotMood.HAPPY
    }
    val wind = windStrength(time)

    Box(modifier = modifier.fillMaxSize()) {
        ForestScene(time = time, modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "/FOCUS MODE",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = ForestInk,
                    modifier = Modifier.weight(1f)
                )
                val minutes = session?.minutes ?: result?.minutes
                if (minutes != null) {
                    Text(
                        text = "$minutes min",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont),
                        color = ForestInk.copy(alpha = 0.7f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            when {
                result is FocusResult.Completed -> BigLabel("¡Completado!", "+${result.xpEarned} XP")
                result is FocusResult.Aborted -> BigLabel("Interrumpido", "−${result.xpLost} XP")
                session != null -> {
                    Text(
                        text = FocusRules.formatClock(remaining),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 72.sp
                        ),
                        color = ForestInk
                    )
                    Text(
                        text = "para volver al mundo",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ForestInk.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.55f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(session.progress(now))
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(ForestInk)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Speech bubble
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White.copy(alpha = 0.93f))
                    .clickable { speech.skip() }
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                SpeechText(
                    speech = speech,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ForestInk
                )
            }

            CellLockMascot(
                mood = mood,
                size = 210.dp,
                talking = speech.isTalking,
                modifier = Modifier
                    .graphicsLayer {
                        // Meek leans into the breeze a little.
                        rotationZ = sin(time * 1.3f) * 1.6f * wind
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { speech.skip() }
            )

            Spacer(modifier = Modifier.height(10.dp))

            val buttonLabel = if (result != null || session == null) "Volver" else "Deshabilitar"
            Text(
                text = buttonLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = ForestInk,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = if (result != null) 0.95f else 0.6f))
                    .clickable {
                        if (result != null || session == null) {
                            onLeave()
                        } else {
                            val left = FocusRules.formatMinutesLeft(session.remainingMillis())
                            val penalty = FocusRules.penaltyXp(session.minutes)
                            guard = GuardRequest(
                                pleas = MeekPleas.abortFocus(left, penalty),
                                confirmLabel = "Salir de Focus (−$penalty XP)",
                                noPasswordWaitSeconds = 60,
                                onConfirmed = onAbortConfirmed
                            )
                        }
                    }
                    .padding(vertical = 15.dp)
            )
        }

        if (result is FocusResult.Completed) {
            ConfettiBurstOverlay(burstKey = 1, modifier = Modifier.fillMaxSize())
        }
    }

    guard?.let { request ->
        ProtectionGuardDialog(request = request, onDismiss = { guard = null })
    }
}

@Composable
private fun BigLabel(title: String, subtitle: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            color = ForestInk
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
            color = ForestInk.copy(alpha = 0.8f)
        )
    }
}
