package com.celllock.app.ui.components

import android.content.Context
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.PaperSubtle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Launcher icons of installed apps, decoded once and kept in memory. */
object AppIconCache {
    private const val ICON_PX = 112
    private val cache = LruCache<String, ImageBitmap>(320)
    private val missing = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun peek(packageName: String): ImageBitmap? = cache.get(packageName)

    suspend fun load(context: Context, packageName: String): ImageBitmap? {
        cache.get(packageName)?.let { return it }
        if (packageName.isBlank() || packageName in missing) return null
        return withContext(Dispatchers.IO) {
            runCatching {
                context.packageManager
                    .getApplicationIcon(packageName)
                    .toBitmap(ICON_PX, ICON_PX)
                    .asImageBitmap()
            }.getOrNull()
        }.also { bitmap ->
            if (bitmap != null) {
                bitmap.prepareToDraw() // upload to the GPU now, not on the first scrolled frame
                cache.put(packageName, bitmap)
            } else missing += packageName
        }
    }

    /** Decodes icons ahead of time so scrolling a long list never waits on PackageManager. */
    suspend fun prefetch(context: Context, packageNames: List<String>) {
        packageNames.forEach { load(context, it) }
    }
}

/**
 * The real launcher icon of [packageName] (Instagram, X, …). While it loads, or if the
 * app is not installed, shows the first letter of [appName] on a soft tile instead.
 */
@Composable
fun AppIcon(
    packageName: String,
    appName: String,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    fallbackBackground: Color = PaperSubtle,
    fallbackColor: Color = InkSecondary
) {
    val context = LocalContext.current
    val icon by produceState(AppIconCache.peek(packageName), packageName) {
        value = AppIconCache.load(context.applicationContext, packageName)
    }
    val corner = RoundedCornerShape(size * 0.26f)

    if (icon != null) {
        Image(
            bitmap = icon!!,
            contentDescription = appName,
            modifier = modifier
                .size(size)
                .clip(corner)
        )
    } else {
        val fontSize = with(LocalDensity.current) { (size * 0.44f).toSp() }
        Box(
            modifier = modifier
                .size(size)
                .clip(corner)
                .background(fallbackBackground),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = appName.firstOrNull()?.uppercaseChar()?.toString() ?: "A",
                style = TextStyle(fontSize = fontSize, fontWeight = FontWeight.Bold),
                color = fallbackColor
            )
        }
    }
}
