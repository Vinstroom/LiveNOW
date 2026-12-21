package com.celllock.app.domain.model

/** Where an item sits on Meek. One item per slot can be worn at a time. */
enum class WearSlot(val id: String, val label: String) {
    HEAD("head", "Gorros"),
    EYES("eyes", "Lentes"),
    FACE("face", "Bigotes"),
    NECK("neck", "Cuello"),
    FEET("feet", "Zapatillas");

    companion object {
        fun fromId(id: String): WearSlot? = entries.find { it.id == id }
    }
}

/**
 * Clothes for Meek. Each one is unlocked by reaching [level] (1 = Hierro … 10 = Retador)
 * in the achievement [category]. Colours are ARGB longs used by the mascot renderer.
 */
enum class WearItem(
    val id: String,
    val slot: WearSlot,
    val displayName: String,
    val category: BadgeCategory,
    val level: Int,
    val primary: Long,
    val secondary: Long
) {
    // Gorros
    BEANIE("beanie", WearSlot.HEAD, "Gorro de lana", BadgeCategory.RESIST, 1, 0xFFE5533D, 0xFFF6F1E7),
    CAP("cap", WearSlot.HEAD, "Gorra", BadgeCategory.TASKS, 2, 0xFF2E5FA8, 0xFFF6F1E7),
    BUCKET("bucket", WearSlot.HEAD, "Piluso", BadgeCategory.STREAK, 3, 0xFF6E8B3D, 0xFF4E6A2A),
    TOP_HAT("top_hat", WearSlot.HEAD, "Galera", BadgeCategory.FOCUS, 4, 0xFF23262B, 0xFFB23A3A),
    CROWN("crown", WearSlot.HEAD, "Corona", BadgeCategory.LEVEL, 6, 0xFFF2C14E, 0xFFE5533D),

    // Lentes
    ROUND_GLASSES("round_glasses", WearSlot.EYES, "Lentes redondos", BadgeCategory.FOCUS, 1, 0xFF5A3A22, 0x33BFE3F5),
    SUNGLASSES("sunglasses", WearSlot.EYES, "Lentes de sol", BadgeCategory.MINDFUL, 2, 0xFF1C1B1F, 0xFF3A4A5C),
    PIXEL_SHADES("pixel_shades", WearSlot.EYES, "Lentes pixel", BadgeCategory.RESIST, 4, 0xFF111111, 0xFFFFFFFF),
    STAR_GLASSES("star_glasses", WearSlot.EYES, "Lentes estrella", BadgeCategory.STREAK, 5, 0xFFE84A8A, 0x66FFD1E3),

    // Bigotes
    MUSTACHE("mustache", WearSlot.FACE, "Bigote", BadgeCategory.NUTRITION, 1, 0xFF4A2E1C, 0xFF6B4329),
    HANDLEBAR("handlebar", WearSlot.FACE, "Bigote manubrio", BadgeCategory.NUTRITION, 3, 0xFF2B1A10, 0xFF4A2E1C),

    // Cuello
    PEARLS("pearls", WearSlot.NECK, "Collar de perlas", BadgeCategory.BODY, 1, 0xFFF7F3EA, 0xFFCFC6B4),
    BOWTIE("bowtie", WearSlot.NECK, "Moño", BadgeCategory.REMINDERS, 1, 0xFFE5533D, 0xFFA8321F),
    GOLD_CHAIN("gold_chain", WearSlot.NECK, "Cadena de oro", BadgeCategory.STREAK, 4, 0xFFF2C14E, 0xFFA87A1E),
    ICE_CHAIN("ice_chain", WearSlot.NECK, "Cadena con dije", BadgeCategory.LEVEL, 8, 0xFFE1E8EE, 0xFF8CC4FF),

    // Zapatillas (altas retro de básquet)
    HIGHTOP_RED("hightop_red", WearSlot.FEET, "Altas retro · Rojas", BadgeCategory.FOCUS, 2, 0xFFD7263D, 0xFF1C1B1F),
    HIGHTOP_ROYAL("hightop_royal", WearSlot.FEET, "Altas retro · Azules", BadgeCategory.TASKS, 3, 0xFF1F57C3, 0xFF1C1B1F),
    HIGHTOP_SHADOW("hightop_shadow", WearSlot.FEET, "Altas retro · Negras", BadgeCategory.MINDFUL, 4, 0xFF2A2D33, 0xFFD7263D),
    HIGHTOP_GOLD("hightop_gold", WearSlot.FEET, "Altas retro · Doradas", BadgeCategory.RESIST, 6, 0xFFF2C14E, 0xFFF6F1E7);

    /** "Resistencia II · Bronce". */
    val requirementLabel: String
        get() = "${category.rankTitle(level)} · ${BadgeTier.forLevel(level)?.displayName.orEmpty()}"

    companion object {
        fun fromId(id: String): WearItem? = entries.find { it.id == id }

        fun forSlot(slot: WearSlot): List<WearItem> = entries.filter { it.slot == slot }

        /** Items a given badge rank unlocks. */
        fun rewardsFor(category: BadgeCategory, level: Int): List<WearItem> =
            entries.filter { it.category == category && it.level == level }
    }
}

/** What Meek is wearing right now: at most one item per slot. */
data class MeekOutfit(val items: Map<WearSlot, WearItem> = emptyMap()) {
    operator fun get(slot: WearSlot): WearItem? = items[slot]

    fun wearing(item: WearItem): Boolean = items[item.slot] == item

    /** Puts [item] on, or takes it off if it was already worn. */
    fun toggle(item: WearItem): MeekOutfit =
        if (wearing(item)) MeekOutfit(items - item.slot) else MeekOutfit(items + (item.slot to item))

    fun serialize(): String = items.values.joinToString(",") { it.id }

    companion object {
        fun parse(raw: String?): MeekOutfit {
            val worn = raw.orEmpty().split(',').mapNotNull { WearItem.fromId(it.trim()) }
            return MeekOutfit(worn.associateBy { it.slot })
        }
    }
}

object WardrobeRules {
    fun isUnlocked(item: WearItem, statuses: List<BadgeStatus>): Boolean =
        (statuses.find { it.category == item.category }?.level ?: 0) >= item.level

    fun unlockedCount(statuses: List<BadgeStatus>): Int =
        WearItem.entries.count { isUnlocked(it, statuses) }
}
