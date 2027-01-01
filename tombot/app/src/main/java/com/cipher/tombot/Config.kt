package com.cipher.tombot

// Screen fractions (portrait). Tune these for your phone.
object Config {
    val LANE_X = floatArrayOf(0.30f, 0.50f, 0.70f)
    const val LOOK_Y = 0.55f       // where obstacles are checked; lower value = earlier
    const val ROAD_X = 0.40f       // clean road sample between lanes
    const val ROAD_Y = 0.85f
    const val DIFF = 90            // color distance that counts as an obstacle
    const val TICK_MS = 30L
    const val COOLDOWN_MS = 350L
    const val SCALE = 4            // capture downscale
}
