package com.museagent.launcher.ai

import com.museagent.launcher.audio.AudioVisualizerController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentActionParserTest {

    @Test
    fun parsePlan_extractsFencedJsonAndActions() {
        val raw = """
            ```json
            {
              "reply": "جاري فتح يوتيوب والبحث",
              "actions": [
                {"type": "open_app", "target": "YouTube"},
                {"type": "wait", "ms": 1200},
                {"type": "tap_text", "target": "Search"},
                {"type": "input_text", "target": "Search", "text": "الذهب"},
                {"type": "scroll_down"},
                {"type": "done"}
              ]
            }
            ```
        """.trimIndent()

        val plan = AgentActionParser.parsePlan(raw)
        assertEquals("جاري فتح يوتيوب والبحث", plan.reply)
        assertEquals(6, plan.actions.size)
        assertEquals(AgentAction.OpenApp("YouTube"), plan.actions[0])
        assertEquals(AgentAction.WaitMs(1200L), plan.actions[1])
        assertEquals(AgentAction.TapText("Search"), plan.actions[2])
        assertEquals(AgentAction.InputText("Search", "الذهب"), plan.actions[3])
        assertEquals(AgentAction.ScrollDown, plan.actions[4])
        assertEquals(AgentAction.Done, plan.actions[5])
    }

    @Test
    fun parseOfflineCommand_handlesArabicOpenApp() {
        val plan = AgentActionParser.parseOfflineCommand("افتح واتساب")
        assertNotNull(plan)
        assertEquals(listOf(AgentAction.OpenApp("واتساب")), plan?.actions)
    }

    @Test
    fun visualizerRms_returnsZeroOnSilenceAndPositiveOnSpeech() {
        val silence = ByteArray(64) { 128.toByte() }
        assertEquals(0f, AudioVisualizerController.computeNormalizedRms(silence), 0.001f)

        val loud = ByteArray(64) { idx -> if (idx % 2 == 0) 190.toByte() else 66.toByte() }
        val amp = AudioVisualizerController.computeNormalizedRms(loud)
        assertTrue("Expected positive amplitude on loud signal, got $amp", amp > 0.7f)
    }
}
