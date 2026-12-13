package com.visionguide.ai.domain

enum class SpatialZone(val spokenName: String) {
    LEFT("left"), CENTRE("centre"), RIGHT("right");
    companion object {
        fun fromCenter(normalizedX: Float): SpatialZone = when {
            normalizedX < 0.34f -> LEFT
            normalizedX > 0.66f -> RIGHT
            else -> CENTRE
        }
    }
}

enum class VoiceCommand {
    DESCRIBE, LEFT, CENTRE, RIGHT, FIND_DOOR, READ_TEXT,
    REPEAT, STOP, HINDI, ENGLISH, HELP, UNKNOWN
}

object VoiceCommandParser {
    fun parse(raw: String): VoiceCommand {
        val text = raw.lowercase().trim()
        return when {
            text.contains("switch to hindi") || text == "hindi" || text.contains("हिंदी") -> VoiceCommand.HINDI
            text.contains("switch to english") || text == "english" -> VoiceCommand.ENGLISH
            text.contains("stop speaking") || text == "stop" || text.contains("चुप") -> VoiceCommand.STOP
            text.contains("repeat") || text.contains("say that again") -> VoiceCommand.REPEAT
            text == "help" || text.contains("what can you do") -> VoiceCommand.HELP
            text.contains("read this text") || text.contains("read the text") || text.contains("read sign") -> VoiceCommand.READ_TEXT
            text.contains("find a door") || text.contains("find door") -> VoiceCommand.FIND_DOOR
            text.contains("on my left") || text.contains("what is left") || text.contains("to my left") -> VoiceCommand.LEFT
            text.contains("on my right") || text.contains("what is right") || text.contains("to my right") -> VoiceCommand.RIGHT
            text.contains("in front") || text.contains("centre") || text.contains("center") -> VoiceCommand.CENTRE
            text.contains("describe") || text.contains("surroundings") || text.contains("what can you see") || text.contains("what is around") || text.contains("what is in front of me") -> VoiceCommand.DESCRIBE
            else -> VoiceCommand.UNKNOWN
        }
    }
}

class AlertGate(private val cooldownMillis: Long = 12_000L) {
    private val lastAnnouncedAt = mutableMapOf<String, Long>()

    fun nextAnnouncement(detections: List<DetectedObject>, nowMillis: Long): String? {
        val candidate = detections
            .filter { it.label.isNotBlank() && it.confidence >= 0.55f }
            .maxByOrNull { it.confidence * (1f + it.area.coerceAtMost(1f)) }
            ?: return null
        val zone = SceneSummary.zoneOf(candidate)
        val key = "${candidate.label.lowercase()}:${zone.name}"
        val last = lastAnnouncedAt[key]
        if (last != null && nowMillis - last < cooldownMillis) return null
        lastAnnouncedAt[key] = nowMillis
        lastAnnouncedAt.entries.removeAll { nowMillis - it.value > cooldownMillis * 4 }
        return "A ${candidate.label} appears on the ${zone.spokenName} side of your camera view."
    }
}

object SceneSummary {
    fun describe(detections: List<DetectedObject>, zoneFilter: SpatialZone? = null): String {
        val items = detections
            .filter { zoneFilter == null || zoneOf(it) == zoneFilter }
            .distinctBy { "${it.label.lowercase()}:${zoneOf(it)}" }
            .take(8)
        if (items.isEmpty()) {
            val region = zoneFilter?.spokenName?.let { " in the $it region" }.orEmpty()
            return "I cannot identify any objects$region in the current camera view. This does not mean the area is clear."
        }
        val description = items.joinToString { "${it.label} on the ${zoneOf(it).spokenName}" }
        return "I can identify: $description. These are positions in the camera image, not verified walking-path locations."
    }

    fun zoneOf(item: DetectedObject): SpatialZone {
        val normalized = if (item.sourceWidth <= 0) 0.5f else item.centerX / item.sourceWidth.toFloat()
        return SpatialZone.fromCenter(normalized)
    }

    fun forAssistant(detections: List<DetectedObject>): String {
        val facts = detections.take(8).joinToString("; ") {
            "${it.label} (${(it.confidence * 100).toInt()}% label confidence, ${zoneOf(it).spokenName} image region)"
        }.ifBlank { "No objects were confidently labelled in the latest frame." }
        return "Current on-device camera observations: $facts. Do not infer distance, a safe route, or a clear path."
    }
}
