package com.celllock.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.celllock.app.ui.components.MeadowHero
import com.celllock.app.ui.components.MeadowInk
import com.celllock.app.ui.components.MeadowSpeech
import com.celllock.app.ui.components.MeadowTopAction
import com.celllock.app.ui.components.PixelCard
import com.celllock.app.ui.components.SlashTag
import com.celllock.app.ui.components.SpeechText
import com.celllock.app.ui.components.rememberMascotSpeech
import com.celllock.app.ui.theme.InkMuted
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperSubtle
import com.celllock.app.ui.theme.PaperWhite
import com.celllock.app.ui.theme.StatusErrorRed
import com.celllock.app.ui.theme.StatusLiveGreen
import com.celllock.app.ui.viewmodel.CoachViewModel

private val CoachGreen = Color(0xFF1E3A2E)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoachScreen(
    viewModel: CoachViewModel,
    modifier: Modifier = Modifier,
    onOpenMenu: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var inputText by remember { mutableStateOf("") }
    var apiKeyDraft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val imeVisible = WindowInsets.isImeVisible
    val name = uiState.config.mascotName.ifBlank { "Meek" }

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    // The newest coach reply is "spoken" live in the chat (typewriter + babble voice),
    // while the Meek on the meadow moves his mouth in sync.
    val latestBotMessage = uiState.messages.lastOrNull { !it.isUser }
    val speech = rememberMascotSpeech(latestBotMessage?.text.orEmpty())

    val quickPrompts = listOf(
        "¿Cómo vengo hoy?",
        "Analizá mi peso y masa muscular",
        "¿Qué app me está robando más tiempo?",
        "Dame un plan simple para mañana"
    )

    val heroLine = when {
        uiState.isThinking -> "Dame un segundo, estoy mirando tus datos con ${uiState.config.modelId}..."
        uiState.errorMessage != null -> "Uy, algo falló. Mirá el aviso abajo y probá de nuevo."
        !uiState.hasApiKey -> "Conectá tu API key de Mistral y te analizo todo: peso, uso del celu, comidas y tareas."
        uiState.messages.isEmpty() -> "Preguntame sobre tu peso, masa muscular, tiempo en apps o tareas. Tengo todos tus registros."
        speech.isTalking -> "Te estoy contando abajo..."
        else -> "¿Algo más? Escribime abajo o tocá una idea."
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PaperWhite)
            .imePadding()
    ) {
        MeadowHero(
            title = "Coach",
            onOpenMenu = onOpenMenu,
            sidePadding = 0.dp,
            mascotSize = if (imeVisible) 64.dp else 88.dp,
            action = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (uiState.messages.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xE6FFFFFF))
                                .clickable(onClick = viewModel::clearChat),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteSweep,
                                contentDescription = "Limpiar chat",
                                tint = MeadowInk,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    MeadowTopAction(
                        label = "✦ Analizar",
                        onClick = { if (!uiState.isThinking) viewModel.requestFreshAnalysis() }
                    )
                }
            },
            speech = MeadowSpeech(
                message = heroLine,
                mood = uiState.currentMood,
                name = name,
                onClick = { speech.skip() },
                talking = speech.isTalking,
                headerExtras = {
                    Spacer(modifier = Modifier.width(6.dp))
                    SlashTag(
                        text = if (uiState.hasApiKey) "/MISTRAL" else "/OFFLINE",
                        color = if (uiState.hasApiKey) StatusLiveGreen else InkMuted
                    )
                }
            ),
            ground = {
                if (!imeVisible) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(quickPrompts) { prompt ->
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = InkPrimary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xEBFFFFFF))
                                    .clickable(enabled = !uiState.isThinking) { viewModel.sendQuestion(prompt) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        )

        // Chat feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Inline Mistral API key quick setup if not configured yet
            if (!uiState.hasApiKey) {
                item {
                    PixelCard {
                        Text(
                            text = "▚ CONECTAR MISTRAL",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                            color = InkPrimary
                        )
                        Text(
                            text = "Pegá tu API key (usa ${uiState.config.modelId}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(PaperWhite)
                                    .padding(horizontal = 12.dp, vertical = 11.dp)
                            ) {
                                if (apiKeyDraft.isEmpty()) {
                                    Text("Mistral API key", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
                                }
                                BasicTextField(
                                    value = apiKeyDraft,
                                    onValueChange = { apiKeyDraft = it },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
                                    cursorBrush = SolidColor(InkPrimary),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            val canSave = apiKeyDraft.trim().length >= 8
                            Text(
                                text = "Guardar",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                                color = if (canSave) PaperWhite else InkMuted,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (canSave) CoachGreen else PaperWhite)
                                    .clickable(enabled = canSave) {
                                        viewModel.saveQuickApiKey(apiKeyDraft)
                                        apiKeyDraft = ""
                                    }
                                    .padding(horizontal = 14.dp, vertical = 11.dp)
                            )
                        }
                    }
                }
            }

            uiState.errorMessage?.let { err ->
                item {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusErrorRed,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFDECEA))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            items(uiState.messages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 320.dp)
                            .clip(
                                RoundedCornerShape(
                                    topStart = 16.dp,
                                    topEnd = 16.dp,
                                    bottomStart = if (msg.isUser) 16.dp else 4.dp,
                                    bottomEnd = if (msg.isUser) 4.dp else 16.dp
                                )
                            )
                            .background(if (msg.isUser) CoachGreen else PaperSubtle)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        if (!msg.isUser) {
                            Text(
                                text = name.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                                color = MeadowInk
                            )
                        }
                        if (!msg.isUser && msg.id == latestBotMessage?.id) {
                            SpeechText(
                                speech = speech,
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkPrimary,
                                modifier = Modifier.clickable { speech.skip() }
                            )
                        } else {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (msg.isUser) PaperWhite else InkPrimary
                            )
                        }
                    }
                }
            }

            if (uiState.isThinking) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(PaperSubtle)
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        CircularProgressIndicator(
                            color = CoachGreen,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "$name está pensando...",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont),
                            color = InkSecondary
                        )
                    }
                }
            }
        }

        // Prompt bar
        val canSend = inputText.trim().isNotEmpty() && !uiState.isThinking
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(PaperSubtle)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (inputText.isEmpty()) {
                    Text(
                        text = "Preguntale a $name...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted
                    )
                }
                BasicTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    maxLines = 3,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
                    cursorBrush = SolidColor(InkPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (canSend) CoachGreen else PaperSubtle)
                    .clickable(enabled = canSend) {
                        val toSend = inputText
                        inputText = ""
                        viewModel.sendQuestion(toSend)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Enviar",
                    tint = if (canSend) Color(0xFF9FE0B5) else InkMuted,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
