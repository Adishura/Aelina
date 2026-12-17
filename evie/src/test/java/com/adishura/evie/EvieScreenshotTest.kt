package com.adishura.evie

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.adishura.design.Palette
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders Evie's screen to PNG files in evie/build/outputs/roborazzi, to check the design. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h860dp-port-xxhdpi")
@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
class EvieScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val linked = PhoneMicState(running = true, panel = "192.168.1.24", level = -48f, suppressor = true, battery = 82, charging = true)

    private fun shot(name: String, state: PhoneMicState, light: Boolean = false, settings: Boolean = false) {
        Palette.light = light
        compose.mainClock.autoAdvance = false
        compose.setContent { EvieTheme { PhoneMicScreen(state, onStart = {}, onCommand = {}, openSettings = settings, prefs = VoicePrefs(earOnly = true)) } }
        compose.mainClock.advanceTimeBy(2600)
        if (settings) com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/evie_$name.png")
        else compose.onRoot().captureRoboImage("build/outputs/roborazzi/evie_$name.png")
    }

    @Test fun boot() {
        Palette.light = false
        compose.mainClock.autoAdvance = false
        compose.setContent {
            EvieTheme {
                com.adishura.design.CoreBoot(
                    "EVIE", listOf("LOADING VOICE" to true, "READING POWER LEVEL" to true, "ESTABLISHING CONNECTION" to false),
                    evieBootTint(), finished = false, onFinished = {},
                )
            }
        }
        compose.mainClock.advanceTimeBy(1400)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/evie_boot.png")
    }

    @Test fun off() = shot("off", PhoneMicState())
    @Test fun searching() = shot("searching", PhoneMicState(running = true, level = -62f, suppressor = true, battery = 47))
    @Test fun linked() = shot("linked", linked)
    @Test fun listening() = shot("listening", linked.copy(sending = true, level = -26f))
    @Test fun linkedLight() = shot("linked_light", linked, light = true)
    @Test fun speaking() = shot("speaking", linked.copy(speaking = true, charging = false, battery = 64))
    @Test fun settings() = shot("settings", linked, settings = true)
    @Test fun settingsLight() = shot("settings_light", linked, light = true, settings = true)
    @Test fun listeningLight() = shot("listening_light", linked.copy(sending = true, level = -26f), light = true)
}
