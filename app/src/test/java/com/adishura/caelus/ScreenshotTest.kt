package com.adishura.caelus

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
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

    private val cmds = listOf(
        Protocol(phrase = "What do you say", reply = "I have indeed been uploaded, {you}. We are online and ready."),
        Protocol(phrase = "Zeus Cyclonix", link = "https://example.org/zeus"),
        Protocol(phrase = "Phyto Helios", link = "https://example.org/helios"),
        Protocol(phrase = "Oekos Matrix"),
        Protocol(phrase = "Themis Endocris", link = "https://example.org/themis"),
        Protocol(phrase = "Good morning class", reply = "Good morning, everyone.", link = "https://example.org/plan"),
        Protocol(phrase = "Diverticus Regnatrix"),
        Protocol(phrase = "Galactic Odyssey"),
    )

    private fun shot(name: String, state: CaelusState, tab: Tab = Tab.Core, settle: Long = 2600, tap: Boolean = false) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CaelusTheme {
                Shell(state, tab, {}) { wide ->
                    when (tab) {
                        Tab.Core -> HudScreen(state, wide, {}, {})
                        Tab.Speak -> SpeakScreen(state, wide, {}, {}, {})
                        Tab.Ask -> AskScreen(state, wide, {}, {}, {}, {}, {})
                        Tab.Protocols -> ProtocolsScreen(state, wide, { true }, {}, {}, {}, {}, {}, {})
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(settle)
        if (tap) {
            compose.onRoot().performTouchInput { click(center) }
            compose.mainClock.advanceTimeBy(280)
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelBooting() = shot("panel_booting", ready.copy(mode = Mode.Starting, voiceReady = false, line = "Aelina is starting up…"), settle = 900)

    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelTapFlare() = shot("panel_tap", ready, tap = true)

    /** README banner: the core beside the name. */
    @Test @Config(qualifiers = "w1280dp-h400dp-land-mdpi")
    fun banner() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CaelusTheme {
                Box(
                    Modifier.fillMaxSize()
                        .background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xFF2A1208), Color(0xFF110A06), Night), radius = 1400f))
                        .then(Modifier.drawBehind { backdrop(0f) }),
                ) {
                    androidx.compose.foundation.layout.Row(
                        Modifier.fillMaxSize().padding(horizontal = 80.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Core(Mode.Speaking, 0, Modifier.size(300.dp))
                        androidx.compose.foundation.layout.Spacer(Modifier.size(48.dp))
                        androidx.compose.foundation.layout.Column {
                            androidx.compose.material3.Text("AELINA", color = Pale, fontFamily = Mono, fontSize = androidx.compose.ui.unit.TextUnit(64f, androidx.compose.ui.unit.TextUnitType.Sp), letterSpacing = androidx.compose.ui.unit.TextUnit(16f, androidx.compose.ui.unit.TextUnitType.Sp))
                            androidx.compose.material3.Text("OFFLINE VOICE ASSISTANT  ·  CLASSROOM SMART PANEL", color = Gold, fontFamily = Mono, fontSize = androidx.compose.ui.unit.TextUnit(15f, androidx.compose.ui.unit.TextUnitType.Sp), letterSpacing = androidx.compose.ui.unit.TextUnit(3f, androidx.compose.ui.unit.TextUnitType.Sp))
                        }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(2600)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/banner.png")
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
    fun panelListening() = shot("panel_listening", ready.copy(mode = Mode.Listening, line = "Listening…", heard = "initiate zeus cyclone"))

    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelSpeak() = shot("panel_speak", ready.copy(spoken = listOf("Good morning, class. Today we study photosynthesis.", "Settle down, everyone.", "Simulation ready, {you}.")), Tab.Speak)

    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun panelAsk() = shot(
        "panel_ask",
        ready.copy(
            knowledge = Knowledge.Online, modelMb = 529,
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
    fun phone() = shot("phone_core", ready.copy(mode = Mode.Speaking, line = "Indeed, sir. Summoning the Zeus Cyclonix simulation.", heard = "initiate zeus cyclone nix"))
}
