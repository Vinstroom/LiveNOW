package com.celllock.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.PaperSubtle
import kotlinx.coroutines.delay

@Stable
class MascotSpeechState(val fullText: String, alreadySpoken: Boolean) {
    var visibleCount by mutableIntStateOf(if (alreadySpoken) fullText.length else 0)
        internal set

    val isTalking: Boolean
        get() = visibleCount < fullText.length

    /** Jump to the end of the sentence (tap while the mascot is talking). */
    fun skip() {
        visibleCount = fullText.length
    }
}

/**
 * Types [text] out letter by letter while playing the babble voice. A text that was already
 * spoken in this session appears instantly (so going back to a screen doesn't replay it).
 */
@Composable
fun rememberMascotSpeech(
    text: String,
    enabled: Boolean = true,
    replay: Boolean = false
): MascotSpeechState {
    val context = LocalContext.current
    val state = remember(text) {
        MascotSpeechState(
            fullText = text,
            alreadySpoken = !enabled || text.isBlank() || (!replay && MascotVoice.wasSpoken(text))
        )
    }
    LaunchedEffect(state) {
        if (!state.isTalking) return@LaunchedEffect
        MascotVoice.warmUp(context)
        MascotVoice.markSpoken(text)
        delay(180L)
        while (state.visibleCount < text.length) {
            val ch = text[state.visibleCount]
            state.visibleCount += 1
            MascotVoice.babble(context, ch)
            delay(
                when (ch) {
                    '.', '!', '?', '¡', '¿' -> 230L
                    ',', ';', ':' -> 140L
                    ' ', '\n' -> 22L
                    else -> 36L
                }
            )
        }
    }
    return state
}

/**
 * Renders the whole sentence but keeps the not-yet-said part transparent, so the layout
 * never jumps while the mascot is talking.
 */
@Composable
fun SpeechText(
    speech: MascotSpeechState,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    onOverflowChange: ((Boolean) -> Unit)? = null
) {
    val annotated: AnnotatedString = remember(speech.fullText, speech.visibleCount, color) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = color)) {
                append(speech.fullText.take(speech.visibleCount))
            }
            withStyle(SpanStyle(color = Color.Transparent)) {
                append(speech.fullText.drop(speech.visibleCount))
            }
        }
    }
    Text(
        text = annotated,
        style = style,
        modifier = modifier,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout -> onOverflowChange?.invoke(layout.hasVisualOverflow) }
    )
}

/** Big talking mascot with a comic speech bubble next to it. */
@Composable
fun MascotSpeechBubble(
    text: String,
    mood: MascotMood,
    modifier: Modifier = Modifier,
    mascotSize: Dp = 108.dp,
    bubbleColor: Color = PaperSubtle,
    header: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    maxLines: Int = 6,
    onClick: (() -> Unit)? = null
) {
    val speech = rememberMascotSpeech(text)
    // Long answers never get lost: "ver más" opens the full message inside the bubble.
    var expanded by remember(text) { mutableStateOf(false) }
    var overflowing by remember(text) { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CellLockMascot(
            mood = mood,
            size = mascotSize,
            talking = speech.isTalking,
            modifier = Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { if (speech.isTalking) speech.skip() else onClick?.invoke() }
        )
        // Bubble tail pointing at the mascot
        Box(
            modifier = Modifier
                .offset(x = 2.dp)
                .size(width = 10.dp, height = 16.dp)
                .background(bubbleColor, BubbleTailShape)
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(bubbleColor)
                .clickable { if (speech.isTalking) speech.skip() else onClick?.invoke() }
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            if (header != null || trailing != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.weight(1f)) { header?.invoke() }
                    trailing?.invoke()
                }
                Spacer(modifier = Modifier.height(2.dp))
            }
            SpeechText(
                speech = speech,
                style = MaterialTheme.typography.bodyMedium,
                color = InkPrimary,
                maxLines = if (expanded) Int.MAX_VALUE else maxLines,
                onOverflowChange = { if (!expanded) overflowing = it }
            )
            if (overflowing || expanded) {
                Text(
                    text = if (expanded) "ver menos ▴" else "ver más ▾",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = InkSecondary,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            speech.skip()
                            expanded = !expanded
                        }
                        .padding(vertical = 2.dp)
                )
            }
        }
    }
}

private val BubbleTailShape = GenericShape { size, _ ->
    moveTo(size.width, 0f)
    lineTo(0f, size.height / 2f)
    lineTo(size.width, size.height)
    close()
}
