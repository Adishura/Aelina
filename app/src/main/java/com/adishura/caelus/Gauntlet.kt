package com.adishura.caelus

import com.adishura.design.*
import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * The Aelina Gauntlet: an ESP32 that pairs with the panel as a Bluetooth keyboard and sends
 * four keys. With this service switched on (Settings → Accessibility → Aelina Gauntlet) the keys
 * work anywhere on the panel, even when Aelina is closed or another app is in front:
 *
 *  F9  → open Aelina
 *  F10 → open Aelina and listen
 *  F11 → stop whatever Aelina is doing (speaking, listening, answering)
 *  F12 → open Aelina and switch conversation mode on or off (Listen button held for a second)
 *
 * The keys are consumed, so they never reach other apps. Without the service they still work
 * while Aelina is on screen (handled in MainActivity).
 */
class GauntletService : AccessibilityService() {
    override fun onKeyEvent(event: KeyEvent): Boolean {
        val cmd = Gauntlet.commandFor(event.keyCode) ?: return false
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) return true
        when (cmd) {
            Gauntlet.Cmd.Launch, Gauntlet.Cmd.Listen, Gauntlet.Cmd.Converse -> startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(Gauntlet.EXTRA, cmd.name),
            )
            Gauntlet.Cmd.Stop -> Gauntlet.commands.tryEmit(cmd)
        }
        return true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
}

object Gauntlet {
    enum class Cmd { Launch, Listen, Stop, Converse }

    const val EXTRA = "aelina.gauntlet"
    const val KEY_LAUNCH = KeyEvent.KEYCODE_F9
    const val KEY_LISTEN = KeyEvent.KEYCODE_F10
    const val KEY_STOP = KeyEvent.KEYCODE_F11
    const val KEY_CONVERSE = KeyEvent.KEYCODE_F12

    /** Commands for a running Aelina (the Stop key). */
    val commands = MutableSharedFlow<Cmd>(extraBufferCapacity = 8)

    fun commandFor(keyCode: Int) = when (keyCode) {
        KEY_LAUNCH -> Cmd.Launch
        KEY_LISTEN -> Cmd.Listen
        KEY_STOP -> Cmd.Stop
        KEY_CONVERSE -> Cmd.Converse
        else -> null
    }

    /** True when the user has switched the service on in the accessibility settings. */
    fun enabled(context: Context): Boolean {
        val me = ComponentName(context, GauntletService::class.java)
        val on = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        return on.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    fun openSettings(context: Context) {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
