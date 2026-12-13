package com.visionguide.ai.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GuidanceEngineTest {
    private fun detection(label: String = "chair", x: Float = 0.5f) = DetectedObject(
        trackingId = 1, label = label, confidence = 0.9f,
        left = x * 640f - 40f, top = 100f, right = x * 640f + 40f, bottom = 200f,
        sourceWidth = 640, sourceHeight = 480
    )

    @Test fun classifiesImageRegions() {
        assertEquals(SpatialZone.LEFT, SpatialZone.fromCenter(0.2f))
        assertEquals(SpatialZone.CENTRE, SpatialZone.fromCenter(0.5f))
        assertEquals(SpatialZone.RIGHT, SpatialZone.fromCenter(0.8f))
    }

    @Test fun parsesCommonVoiceCommands() {
        assertEquals(VoiceCommand.DESCRIBE, VoiceCommandParser.parse("Describe my surroundings"))
        assertEquals(VoiceCommand.LEFT, VoiceCommandParser.parse("What is on my left?"))
        assertEquals(VoiceCommand.RIGHT, VoiceCommandParser.parse("What is on my right?"))
        assertEquals(VoiceCommand.FIND_DOOR, VoiceCommandParser.parse("Find a door"))
        assertEquals(VoiceCommand.HINDI, VoiceCommandParser.parse("Switch to Hindi"))
        assertEquals(VoiceCommand.REPEAT, VoiceCommandParser.parse("Repeat that"))
    }

    @Test fun alertGateAppliesCooldown() {
        val gate = AlertGate(cooldownMillis = 1_000)
        assertNotNull(gate.nextAnnouncement(listOf(detection()), 10_000))
        assertNull(gate.nextAnnouncement(listOf(detection()), 10_500))
        assertNotNull(gate.nextAnnouncement(listOf(detection()), 11_100))
    }

    @Test fun sceneSummaryStatesThatEmptyDetectionDoesNotMeanClearPath() {
        assert(SceneSummary.describe(emptyList()).contains("does not mean the area is clear"))
    }
}
