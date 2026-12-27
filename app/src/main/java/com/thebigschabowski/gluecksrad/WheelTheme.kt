package com.thebigschabowski.gluecksrad

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color

/**
 * Visual themes (modes) for the wheel, each using its own 3-layer artwork
 * (static card background, blank rotating disc, pivoting pointer) and exact
 * normalized geometry measured from the 1512x2688 card assets.
 */
enum class WheelTheme(
    val id: String,
    val displayName: String,
    @param:DrawableRes val bgRes: Int,
    @param:DrawableRes val discRes: Int,
    @param:DrawableRes val pointerRes: Int,
    val sourceWidth: Float = 1512f,
    val sourceHeight: Float = 2688f,
    val centerXNorm: Float,
    val centerYNorm: Float,
    val discDiameterNorm: Float,
    val discScaleY: Float,
    val pointerLeftNorm: Float,
    val pointerTopNorm: Float,
    val pointerWidthNorm: Float,
    val pointerHeightNorm: Float,
    val pointerPivotXNorm: Float,
    val pointerPivotYNorm: Float,
    val textInnerRadiusFraction: Float,
    val textOuterRadiusFraction: Float,
    val evenWedgeTextColor: Color,
    val oddWedgeTextColor: Color,
    val screenBgColor: Color,
    val isDarkTheme: Boolean,
    val surfaceColor: Color,
    val borderColor: Color,
    val accentColor: Color,
    val textColor: Color,
    val primaryButtonColor: Color,
    val primaryButtonTextColor: Color,
    val secondaryButtonColor: Color,
) {
    TAROT_CLASSIC(
        id = "tarot_classic",
        displayName = "Tarot Klassik",
        bgRes = R.drawable.wheel_card_bg,
        discRes = R.drawable.wheel_disc,
        pointerRes = R.drawable.wheel_pointer,
        centerXNorm = 0.499636f,
        centerYNorm = 0.511097f,
        discDiameterNorm = 0.804233f,
        discScaleY = 1.019753f,
        pointerLeftNorm = 0.460317f,
        pointerTopNorm = 0.209821f,
        pointerWidthNorm = 0.079365f,
        pointerHeightNorm = 0.088914f,
        pointerPivotXNorm = 0.495417f,
        pointerPivotYNorm = 0.267782f,
        textInnerRadiusFraction = 0.26f,
        textOuterRadiusFraction = 0.90f,
        evenWedgeTextColor = Color(0xFF1C1A17),
        oddWedgeTextColor = Color(0xFFF4EDDC),
        screenBgColor = Color(0xFFF4EDDC),
        isDarkTheme = false,
        surfaceColor = Color(0xFFF4EDDC),
        borderColor = Color(0xFF1C1A17),
        accentColor = Color(0xFFD9A738),
        textColor = Color(0xFF1C1A17),
        primaryButtonColor = Color(0xFFC83E2B),
        primaryButtonTextColor = Color(0xFFF4EDDC),
        secondaryButtonColor = Color(0xFF1C1A17),
    ),
    TAROT_DARK_GOLD(
        id = "tarot_dark_gold",
        displayName = "Tarot Nachtgold",
        bgRes = R.drawable.wheel_dark_bg,
        discRes = R.drawable.wheel_dark_disc,
        pointerRes = R.drawable.wheel_dark_pointer,
        centerXNorm = 0.499669f,
        centerYNorm = 0.510603f,
        discDiameterNorm = 0.802910f,
        discScaleY = 1.015651f,
        pointerLeftNorm = 0.459656f,
        pointerTopNorm = 0.209821f,
        pointerWidthNorm = 0.080688f,
        pointerHeightNorm = 0.090030f,
        pointerPivotXNorm = 0.495902f,
        pointerPivotYNorm = 0.264463f,
        textInnerRadiusFraction = 0.27f,
        textOuterRadiusFraction = 0.81f,
        evenWedgeTextColor = Color(0xFFD8BE86),
        oddWedgeTextColor = Color(0xFFD8BE86),
        screenBgColor = Color(0xFF331F2B),
        isDarkTheme = true,
        surfaceColor = Color(0xFF2B1924),
        borderColor = Color(0xFFD8BE86),
        accentColor = Color(0xFFD8BE86),
        textColor = Color(0xFFF0DFB8),
        primaryButtonColor = Color(0xFFD8BE86),
        primaryButtonTextColor = Color(0xFF24141E),
        secondaryButtonColor = Color(0xFF4A2E3E),
    ),
    MATCHBOOK(
        id = "matchbook",
        displayName = "Streichholzschachtel",
        bgRes = R.drawable.wheel_matchbook_bg,
        discRes = R.drawable.wheel_matchbook_disc,
        pointerRes = R.drawable.wheel_matchbook_pointer,
        centerXNorm = 0.502139f,
        centerYNorm = 0.472718f,
        discDiameterNorm = 0.722647f,
        discScaleY = 1.000000f,
        pointerLeftNorm = 0.458333f,
        pointerTopNorm = 0.231771f,
        pointerWidthNorm = 0.093254f,
        pointerHeightNorm = 0.077009f,
        pointerPivotXNorm = 0.469745f,
        pointerPivotYNorm = 0.220000f,
        textInnerRadiusFraction = 0.28f,
        textOuterRadiusFraction = 0.88f,
        evenWedgeTextColor = Color(0xFFEAD6AC),
        oddWedgeTextColor = Color(0xFFEAD6AC),
        screenBgColor = Color(0xFFE7D2A5),
        isDarkTheme = false,
        surfaceColor = Color(0xFFEAD6AC),
        borderColor = Color(0xFF262019),
        accentColor = Color(0xFFA6342A),
        textColor = Color(0xFF262019),
        primaryButtonColor = Color(0xFFA6342A),
        primaryButtonTextColor = Color(0xFFF3E4C2),
        secondaryButtonColor = Color(0xFF262019),
    );

    val cardAspectRatio: Float
        get() = sourceWidth / sourceHeight

    fun next(): WheelTheme {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }

    fun previous(): WheelTheme {
        val list = entries
        return list[(ordinal - 1 + list.size) % list.size]
    }

    companion object {
        fun fromId(id: String?): WheelTheme =
            entries.firstOrNull { it.id == id } ?: TAROT_CLASSIC
    }
}
