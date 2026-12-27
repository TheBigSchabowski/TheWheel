package com.thebigschabowski.gluecksrad

/**
 * Exact normalized geometry constants measured from the 1512x2688 tarot card artwork.
 * All horizontal/size fractions are relative to card width; vertical offsets relative to card height.
 */
object WheelGeometry {
    const val SOURCE_WIDTH = 1512f
    const val SOURCE_HEIGHT = 2688f
    const val CARD_ASPECT_RATIO = SOURCE_WIDTH / SOURCE_HEIGHT

    // Center of the wheel disc in normalized card coordinates
    const val CENTER_X_NORM = 0.499636f
    const val CENTER_Y_NORM = 0.511097f

    // Disc PNG diameter relative to card width, plus slight vertical stretch (RY/RX)
    // so the rotating circular disc matches the hand-drawn outer rim around all 360 degrees.
    const val DISC_DIAMETER_NORM = 0.804233f
    const val DISC_SCALE_Y = 1.019753f

    // Teardrop pointer bounds & pivot (rivet center) relative to card/pointer dimensions
    const val POINTER_LEFT_NORM = 0.460317f
    const val POINTER_TOP_NORM = 0.209821f
    const val POINTER_WIDTH_NORM = 0.079365f
    const val POINTER_HEIGHT_NORM = 0.088914f
    const val POINTER_PIVOT_X_NORM = 0.495417f
    const val POINTER_PIVOT_Y_NORM = 0.267782f
}
