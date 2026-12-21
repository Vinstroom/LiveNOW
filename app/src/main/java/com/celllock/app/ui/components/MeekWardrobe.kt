package com.celllock.app.ui.components

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.celllock.app.domain.model.MeekOutfit
import com.celllock.app.domain.model.WearItem
import com.celllock.app.domain.model.WearSlot

/**
 * Process-wide outfit state. Every [CellLockMascot] reads [outfit], so a change made
 * in the wardrobe shows up instantly on Home, heroes, the lock gate, alarms…
 */
object MeekWardrobe {
    private const val PREFS = "meek_wardrobe"
    private const val KEY_OUTFIT = "outfit"

    @Volatile
    private var loaded = false

    var outfit: MeekOutfit by mutableStateOf(MeekOutfit())
        private set

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val raw = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_OUTFIT, null)
            outfit = MeekOutfit.parse(raw)
            loaded = true
        }
    }

    fun toggle(context: Context, item: WearItem) = save(context, outfit.toggle(item))

    fun takeOff(context: Context, slot: WearSlot) = save(context, MeekOutfit(outfit.items - slot))

    fun takeOffAll(context: Context) = save(context, MeekOutfit())

    private fun save(context: Context, next: MeekOutfit) {
        outfit = next
        loaded = true
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_OUTFIT, next.serialize())
            .apply()
    }
}
