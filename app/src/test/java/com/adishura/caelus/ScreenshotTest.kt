package com.adishura.caelus

import com.adishura.design.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the HUD to PNG files in app/build/outputs/roborazzi, to check the design. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    // Dark mode unless a test asks for light, whatever ran before.
    @org.junit.Before fun dark() { Palette.light = false }

    private val cmds = listOf(
        Protocol(phrase = "What do you say", reply = "I have indeed been uploaded, {you}. We are online and ready.", hidden = true),
        Protocol(id = "zeus", phrase = "Zeus Cyclonix", link = "https://example.org/zeus", category = "Physics"),
        Protocol(id = "helios", phrase = "Phyto Helios", link = "https://example.org/helios", category = "Botany"),
        Protocol(phrase = "Oekos Matrix", category = "Ecology"),
        Protocol(phrase = "Themis Endocris", link = "https://example.org/themis", category = "Physiology"),
        Protocol(phrase = "Good morning class", reply = "Good morning, everyone.", link = "https://example.org/plan"),
        Protocol(phrase = "Diverticus Regnatrix"),
        Protocol(phrase = "Galactic Odyssey"),
    )

    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    private fun shot(name: String, state: CaelusState, tab: Tab = Tab.Core, settle: Long = 2600, tap: Boolean = false, click: String? = null, light: Boolean = false) {
        Palette.light = light
        compose.mainClock.autoAdvance = false
        compose.setContent {
            AelinaTheme {
                Shell(state, tab, {}) { wide ->
                    when (tab) {
                        Tab.Core -> HudScreen(state, wide, {}, {})
                        Tab.Speak -> SpeakScreen(state, wide, {}, {}, {})
                        Tab.Ask -> AskScreen(state, wide, {}, {}, {}, {})
                        Tab.Protocols -> ProtocolsScreen(state, wide, { true }, { _, _ -> }, {}, {}, { 0 }, {}, {}, {}, {}, {})
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(settle)
        if (tap) {
            compose.onRoot().performTouchInput { click(center) }
            compose.mainClock.advanceTimeBy(280)
        }
        if (click != null) {
            // "A > B > C" clicks each in turn, to reach a dialog opened from another.
            click.split(" > ").forEach { compose.onNodeWithText(it).performClick(); compose.mainClock.advanceTimeBy(600) }
            captureScreenRoboImage("build/outputs/roborazzi/$name.png")
            return
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    /** The Core logo loading screen, halfway (points assembling) and locked. */
    private fun boot(name: String, ms: Long, done: Boolean) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            AelinaTheme {
                CoreBoot(
                    "AELINA",
                    listOf("LOADING HEARING MODEL" to true, "LOADING VOICE CORE" to done, "IMPORTING 08 PROTOCOLS" to done, "SYNCING CLOUD PROTOCOLS" to done),
                    aelinaBootTint(), finished = done, onFinished = {},
                )
            }
        }
        compose.mainClock.advanceTimeBy(ms)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelBoot() = boot("panel_boot", 1100, false)

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi")
    fun phoneBoot() = boot("phone_boot", 1100, false)

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi")
    fun phoneBootLocked() = boot("phone_boot_locked", 3000, true)

    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelBooting() = shot("panel_booting", ready.copy(mode = Mode.Starting, voiceReady = false, line = "Aelina is starting up…"), settle = 900)

    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelTapFlare() = shot("panel_tap", ready, tap = true)

    /** The core on its own, for the README banner (assets/banner.png is composed from it). */
    @Test @Config(qualifiers = "w440dp-h440dp-land-xhdpi")
    fun bannerCore() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            Box(Modifier.background(Night).padding(20.dp)) {
                Core(Mode.Idle, 0, Modifier.size(400.dp))
            }
        }
        compose.mainClock.advanceTimeBy(5200)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/banner_core.png")
    }

    @Test @Config(qualifiers = "w600dp-h300dp-land-mdpi")
    fun icon() {
        compose.setContent {
            Row(Modifier.background(Color(0xFF2B2B2B)).padding(24.dp)) {
                // Circle and rounded-square masks, like launchers use, plus the themed one-colour icon.
                for (shape in listOf(CircleShape, RoundedCornerShape(36.dp))) {
                    Box(Modifier.padding(12.dp).size(216.dp).clip(shape)) {
                        Image(painterResource(R.drawable.ic_launcher_bg), null, Modifier.size(216.dp))
                        Image(painterResource(R.drawable.ic_launcher_fg), null, Modifier.size(216.dp))
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/icon.png")
    }

    private val ready = CaelusState(mode = Mode.Idle, voiceReady = true, protocols = cmds,
        line = "Good evening, sir. Aelina at your service. Importing all preferences to home interface.")

    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelCore() = shot("panel_core", ready)

    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelSettings() = shot("panel_settings", ready.copy(gate = 2), Tab.Protocols, click = "SETTINGS")

    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelAskFresh() = shot("panel_ask_fresh", ready.copy(knowledge = Knowledge.Online, modelMb = 2468, modelName = "GEMMA 4 E2B"), Tab.Ask)


    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelListening() = shot("panel_listening", ready.copy(mode = Mode.Listening, line = "Listening…", heard = "initiate zeus cyclone", gate = 2, micDb = -27f, roomDb = -55f))

    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelSpeak() = shot("panel_speak", ready.copy(spoken = listOf("Good morning, class. Today we study photosynthesis.", "Settle down, everyone.", "Simulation ready, {you}.")), Tab.Speak)

    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelAsk() = shot(
        "panel_ask",
        ready.copy(
            knowledge = Knowledge.Online, modelMb = 2468, modelName = "GEMMA 4 E2B", brainBackend = "GPU", answerSecs = 3.1f,
            smartSlot = SlotInfo(2468, "GEMMA 4 E2B", true), fastSlot = SlotInfo(529, "GEMMA 3 1B", true),
            question = "Why do insects have six legs?",
            answer = "Six legs let an insect always keep three on the ground, a stable tripod, while the other three move. " +
                "This gait is fast and steady on almost any surface, and it suits a small body with a hard exoskeleton.",
        ),
        Tab.Ask,
    )

    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelAskSetup() = shot("panel_ask_setup", ready, Tab.Ask)

    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelProtocols() = shot("panel_protocols", ready, Tab.Protocols)

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi")
    fun phoneAsk() = shot(
        "phone_ask",
        ready.copy(
            knowledge = Knowledge.Online, modelMb = 2468, modelName = "GEMMA 4 E2B", brainBackend = "GPU", answerSecs = 4.6f,
            deepThink = true, thinkBudget = 160,
            smartSlot = SlotInfo(2468, "GEMMA 4 E2B", true),
            question = "what are okazaki fragments",
            answer = "Okazaki fragments are short DNA fragments that are synthesized on the lagging strand during DNA replication. They are then joined by DNA ligase into one continuous strand.",
        ),
        Tab.Ask,
    )

    private val models = ready.copy(
        knowledge = Knowledge.Online, modelMb = 2468, modelName = "GEMMA 4 E2B", brainBackend = "CPU",
        smartSlot = SlotInfo(2468, "GEMMA 4 E2B", true), gpuNote = "OpenCL library not found.",
        notes = emptyList(),
    )

    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelAskModels() = shot("panel_ask_models", models, Tab.Ask, click = "Model settings")

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi")
    fun phoneAskModels() = shot("phone_ask_models", models, Tab.Ask, click = "Model settings")

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi")
    fun phoneCoreLight() = shot("phone_core_light", ready.copy(knowledge = Knowledge.Online, modelName = "GEMMA 3 1B", modelMb = 529, brainBackend = "CPU"), light = true)

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi")
    fun phoneAskLight() = shot(
        "phone_ask_light",
        ready.copy(
            knowledge = Knowledge.Online, modelMb = 529, modelName = "GEMMA 3 1B", brainBackend = "CPU", answerSecs = 2.4f, slot = Slot.Fast,
            question = "Why do insects have six legs?",
            answer = "Six legs give an insect a stable tripod: three stay on the ground while the other three move.",
        ),
        Tab.Ask, light = true,
    )

    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelCoreLight() = shot("panel_core_light", ready, light = true)

    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelListeningLight() = shot("panel_listening_light", ready.copy(mode = Mode.Listening, line = "Listening…", heard = "deploy sunshine", gate = 2, micDb = -27f, roomDb = -55f), light = true)

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi")
    fun phoneSpeak() = shot("phone_speak", ready.copy(spoken = listOf("Good morning, class. Today we study photosynthesis.", "Settle down, everyone.")), Tab.Speak)

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi")
    fun phoneProtocols() = shot("phone_protocols", ready.copy(recent = listOf("zeus" to System.currentTimeMillis() - 300_000)), Tab.Protocols)

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi")
    fun phoneData() {
        val st = ready.copy(
            memories = listOf(
                MemoryItem(text = "Class nine test on insect mouthparts on Friday.", time = 1765700000000),
                MemoryItem(text = "Insects have six legs and three body parts.", time = 1765600000000),
            ),
            conversations = listOf(Exchange(question = "What is metamorphosis", answer = "Metamorphosis is the change in body form…", time = 1765700000000)),
            storage = StorageInfo(voiceFiles = 42, voiceBytes = 18_400_000, freeBytes = 41_200_000_000),
            modelMb = 2468, modelName = "GEMMA 4 E2B",
        )
        compose.setContent { AelinaTheme { DataDialog(st, DataActions(), {}, {}, {}) } }
        compose.onNodeWithText("Memories").performClick()
        captureScreenRoboImage("build/outputs/roborazzi/phone_data.png")
    }

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi")
    fun phoneSettings() = shot("phone_settings", ready.copy(gate = 2), Tab.Protocols, click = "SETTINGS")

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi")
    fun phoneBooting() = shot("phone_booting", ready.copy(mode = Mode.Starting, voiceReady = false, line = "Aelina is starting up…"), settle = 900)

    @Test @Config(qualifiers = "w400dp-h860dp-port-xxhdpi")
    fun phone() = shot("phone_core", ready.copy(mode = Mode.Speaking, line = "Indeed, sir. Summoning the Zeus Cyclonix simulation.", heard = "initiate zeus cyclone nix"))
}
