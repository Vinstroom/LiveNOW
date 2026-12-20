package com.celllock.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.celllock.app.data.security.PasswordHasher
import com.celllock.app.domain.CellLockAppProvider
import com.celllock.app.domain.model.GateConfig
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.ui.theme.InkMuted
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperSubtle
import com.celllock.app.ui.theme.PaperWhite
import com.celllock.app.ui.theme.StatusErrorRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Something that makes the protection weaker (unprotect an app, more minutes, password off…).
 * [pleas] are what Meek says: first the objection, then the second insistence shown next to
 * the password field.
 */
data class GuardRequest(
    val pleas: List<String>,
    val confirmLabel: String,
    /** Forced wait when there is no password to ask for. */
    val noPasswordWaitSeconds: Int = 15,
    val onConfirmed: () -> Unit
)

/** Meek's lines for each kind of loosening. */
object MeekPleas {
    val wrongPassword = listOf(
        "Esa no es. ¿Y si es una señal para dejarlo como está?",
        "Nop. Respirá hondo... ¿de verdad lo necesitás ahora?",
        "Otra vez mal. Yo que vos cierro esto y sigo con mi día.",
        "Mirá, hasta tus dedos están de mi lado."
    )

    fun removeApp(app: String) = listOf(
        "¡EY! ¿Sacar $app de las apps protegidas? La pusiste acá por algo.",
        "Sin protección, $app te va a comer horas sin que te des cuenta. Si estás seguro de verdad, poné tu contraseña."
    )

    fun pauseApp(app: String) = listOf(
        "¡Pará, pará! ¿Apagar la protección de $app? Es justo cuando más la necesitás.",
        "\"Solo un ratito\" nunca es un ratito. Si igual querés, contraseña."
    )

    fun raiseLimits(app: String, change: String) = listOf(
        "¡EY! ¿Más tiempo en $app? $change. Eso es tiempo que le sacás a tu vida.",
        "Hoy pedís 15 minutos más, mañana una hora. Si estás seguro, poné tu contraseña."
    )

    fun passwordOff() = listOf(
        "¿Sacar la contraseña del bloqueo? Es la última barrera entre vos y el scroll infinito.",
        "Sin contraseña, abrir esas apps va a ser demasiado fácil. Confirmá con la contraseña actual."
    )

    fun passwordRemove() = listOf(
        "¿Borrar tu contraseña? Así nadie, ni vos en un mal momento, la va a poder usar para frenarte.",
        "Pensalo dos veces. Si igual querés, escribí la contraseña actual."
    )

    fun passwordChange() = listOf(
        "¿Cambiar la contraseña? Ok, pero primero demostrame que sos vos.",
        "Escribí la contraseña actual y después elegís la nueva."
    )

    fun fewerRepeats(from: Int, to: Int) = listOf(
        "¿Bajar de $from a $to repeticiones? Cada vez que la escribís te da un segundo para pensarlo.",
        "Menos fricción, más tentación. Si igual querés, poné tu contraseña."
    )

    fun abortFocus(timeLeft: String, penaltyXp: Int) = listOf(
        "¡NO! Todavía queda $timeLeft. Si salís ahora perdés $penaltyXp XP... ¿todo eso por mirar el celular?",
        "Lo que sea que quieras ver puede esperar $timeLeft. Si de verdad es importante, poné tu contraseña."
    )

    fun strictOff() = listOf(
        "¿Apagar el bloqueo estricto? Cuando llegás al límite diario, ese es el punto.",
        "Sin bloqueo estricto, el límite es solo una sugerencia. Confirmá con tu contraseña."
    )
}


/**
 * Full-screen interception shown before any change that weakens the protection. Meek objects,
 * insists, and the change only goes through with the password (or, if none is set, after a
 * forced wait).
 */
@Composable
fun ProtectionGuardDialog(
    request: GuardRequest,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val container = remember(context) {
        (context.applicationContext as CellLockAppProvider).appContainer
    }
    val gateConfig by produceState<GateConfig?>(null) {
        value = runCatching { container.gateConfigRepository.getConfig() }.getOrNull() ?: GateConfig()
    }
    val mascotName by produceState("Meek") {
        value = runCatching { container.aiCoachRepository.getConfig().mascotName }
            .getOrNull()?.ifBlank { null } ?: "Meek"
    }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    var insisting by remember { mutableStateOf(false) }
    var wrongCount by remember { mutableIntStateOf(0) }
    var password by remember { mutableStateOf("") }
    var verifying by remember { mutableStateOf(false) }
    var waitLeft by remember { mutableIntStateOf(request.noPasswordWaitSeconds) }

    val config = gateConfig
    val hasPassword = config != null && config.passwordHash.isNotBlank()

    val line = when {
        !insisting -> request.pleas.firstOrNull().orEmpty()
        wrongCount > 0 -> MeekPleas.wrongPassword[(wrongCount - 1) % MeekPleas.wrongPassword.size]
        hasPassword -> request.pleas.getOrNull(1) ?: request.pleas.first()
        else -> "No tenés contraseña, así que te hago esperar ${request.noPasswordWaitSeconds} segundos. " +
            "Usalos para pensarlo... y configurá una contraseña en Ajustes."
    }
    val mood = when {
        !insisting -> MascotMood.STRICT
        wrongCount > 0 -> MascotMood.STRICT
        else -> MascotMood.THINKING
    }
    val speech = rememberMascotSpeech(line, replay = true)

    if (insisting && config != null && !hasPassword) {
        LaunchedEffect(Unit) {
            while (waitLeft > 0) {
                delay(1_000L)
                waitLeft -= 1
            }
        }
    }

    fun submitPassword() {
        val cfg = config ?: return
        if (verifying || password.isEmpty()) return
        val candidate = password
        verifying = true
        scope.launch {
            val ok = withContext(Dispatchers.Default) {
                runCatching { PasswordHasher.verify(candidate, cfg.passwordSalt, cfg.passwordHash) }
                    .getOrDefault(false)
            }
            verifying = false
            if (ok) {
                request.onConfirmed()
                onDismiss()
            } else {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                password = ""
                wrongCount += 1
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PaperWhite)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "/PROTECCIÓN",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = MonoFont,
                    fontWeight = FontWeight.Bold
                ),
                color = StatusErrorRed,
                modifier = Modifier.align(Alignment.Start)
            )

            Spacer(modifier = Modifier.height(12.dp))

            CellLockMascot(
                mood = mood,
                size = 190.dp,
                talking = speech.isTalking,
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { speech.skip() }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(PaperSubtle)
                    .clickable { speech.skip() }
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Text(
                    text = mascotName,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = InkSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                SpeechText(
                    speech = speech,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (!insisting) {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PaperWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Text("Tenés razón, lo dejo así", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = { insisting = true },
                    enabled = !speech.isTalking,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Igual quiero: ${request.confirmLabel.lowercase()}",
                        color = if (speech.isTalking) InkMuted else StatusErrorRed,
                        textAlign = TextAlign.Center
                    )
                }
            } else if (config == null) {
                Box(modifier = Modifier.size(1.dp))
            } else if (hasPassword) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Contraseña") },
                    singleLine = true,
                    enabled = !verifying,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitPassword() }),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (wrongCount > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Contraseña incorrecta ($wrongCount)",
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusErrorRed,
                        modifier = Modifier.align(Alignment.Start)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PaperWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Text("Mejor no", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = ::submitPassword,
                    enabled = password.isNotEmpty() && !verifying,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (verifying) "Verificando..." else "Confirmar: ${request.confirmLabel.lowercase()}",
                        color = if (password.isNotEmpty() && !verifying) StatusErrorRed else InkMuted
                    )
                }
            } else {
                Text(
                    text = if (waitLeft > 0) "${waitLeft}s" else "Listo",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold
                    ),
                    color = InkPrimary
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PaperWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Text("Mejor no", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        request.onConfirmed()
                        onDismiss()
                    },
                    enabled = waitLeft == 0,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Confirmar: ${request.confirmLabel.lowercase()}",
                        color = if (waitLeft == 0) StatusErrorRed else InkMuted
                    )
                }
            }
        }
    }
}
