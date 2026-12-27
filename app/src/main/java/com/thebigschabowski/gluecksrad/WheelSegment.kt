package com.thebigschabowski.gluecksrad

/**
 * All 8 segments of the wheel in clockwise order starting at 12 o'clock (0°).
 */
enum class WheelSegment(
    val index: Int,
    val title: String,
    val subtitle: String? = null,
    val isRed: Boolean,
) {
    SLAPPING(0, "SLAPPING", null, isRed = true),
    SPANK(1, "SPANK", null, isRed = false),
    KISS(2, "KISS", null, isRed = true),
    BLINDFOLDED(3, "BLINDFOLDED", null, isRed = false),
    BITING(4, "BITING", null, isRed = true),
    TWISTING(5, "TWISTING", null, isRed = false),
    SQUEEZING(6, "SQUEEZING", null, isRed = true),
    SCRATCHING(7, "SCRATCHING", null, isRed = false);

    val displayText: String
        get() = if (subtitle != null) "$title\n$subtitle" else title

    companion object {
        const val COUNT = 8
        const val DEGREES_PER_SEGMENT = 360f / COUNT // 45°

        fun fromIndex(index: Int): WheelSegment {
            val normalized = ((index % COUNT) + COUNT) % COUNT
            return entries[normalized]
        }

        fun defaultLabels(): List<String> = listOf(
            "SLAPPING",
            "SPANK",
            "KISS",
            "BLINDFOLDED",
            "BITING",
            "TWISTING",
            "SQUEEZING",
            "SCRATCHING",
        )
    }
}
