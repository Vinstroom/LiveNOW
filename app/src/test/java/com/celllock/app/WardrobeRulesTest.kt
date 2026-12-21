package com.celllock.app

import com.celllock.app.domain.model.BadgeCategory
import com.celllock.app.domain.model.BadgeStatus
import com.celllock.app.domain.model.MeekOutfit
import com.celllock.app.domain.model.WardrobeRules
import com.celllock.app.domain.model.WearItem
import com.celllock.app.domain.model.WearSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WardrobeRulesTest {
    private fun status(category: BadgeCategory, level: Int) =
        BadgeStatus(category = category, value = 0, level = level, unlocks = emptyList())

    @Test
    fun `item unlocks once its badge rank is reached`() {
        val statuses = listOf(status(BadgeCategory.TASKS, 1))
        assertFalse(WardrobeRules.isUnlocked(WearItem.CAP, statuses))
        assertTrue(WardrobeRules.isUnlocked(WearItem.CAP, listOf(status(BadgeCategory.TASKS, 2))))
        assertFalse(WardrobeRules.isUnlocked(WearItem.CAP, emptyList()))
    }

    @Test
    fun `one item per slot and toggling takes it off`() {
        val hat = MeekOutfit().toggle(WearItem.BEANIE)
        val swapped = hat.toggle(WearItem.CAP)
        assertEquals(WearItem.CAP, swapped[WearSlot.HEAD])
        assertNull(swapped.toggle(WearItem.CAP)[WearSlot.HEAD])
    }

    @Test
    fun `outfit survives serialization`() {
        val outfit = MeekOutfit()
            .toggle(WearItem.GOLD_CHAIN)
            .toggle(WearItem.HIGHTOP_RED)
            .toggle(WearItem.MUSTACHE)
        assertEquals(outfit, MeekOutfit.parse(outfit.serialize()))
        assertTrue(MeekOutfit.parse("nope,,").items.isEmpty())
    }

    @Test
    fun `every item points at a real rank and ids are unique`() {
        assertEquals(WearItem.entries.size, WearItem.entries.map { it.id }.toSet().size)
        WearItem.entries.forEach { assertTrue(it.level in 1..10) }
        WearSlot.entries.forEach { assertTrue(WearItem.forSlot(it).isNotEmpty()) }
    }
}

class MeekEasterEggTest {
    @Test
    fun `maizels is detected in any casing or spelling`() {
        val egg = com.celllock.app.ui.viewmodel.MeekEasterEggs
        assertTrue(egg.mentionsMaizels("¿Quién es MAIZELS?"))
        assertTrue(egg.mentionsMaizels("che, maisels me dijo algo"))
        assertTrue(egg.mentionsMaizels("Máizels"))
        assertFalse(egg.mentionsMaizels("¿Cómo vengo hoy con el maíz?"))
        val first = egg.maizelsReply(null)
        repeat(10) { assertTrue(egg.maizelsReply(first) != first) }
    }
}
