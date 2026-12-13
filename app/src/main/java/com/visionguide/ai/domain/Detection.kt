package com.visionguide.ai.domain

data class DetectedObject(
    val trackingId: Int?,
    val label: String,
    val confidence: Float,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val sourceWidth: Int,
    val sourceHeight: Int
) {
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    val area: Float get() = ((right - left).coerceAtLeast(0f) *
        (bottom - top).coerceAtLeast(0f))
}
