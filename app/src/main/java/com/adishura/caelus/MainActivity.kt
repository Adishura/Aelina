package com.adishura.caelus

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    private val caelus: Assistant by viewModels()
    private var tab by mutableStateOf(Tab.Core)
    private var pendingTeach: ((String) -> Unit)? = null

    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) return@registerForActivityResult
        val teach = pendingTeach
        pendingTeach = null
        if (teach != null) caelus.teach(teach) else caelus.listen()
    }

    // The knowledge-core model is picked with the system file picker and copied into the app.
    private val pickModel = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) caelus.installBrain(uri)
    }

    private fun hasMic() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** Listen, asking for the microphone the first time. */
    private fun listen() {
        if (hasMic()) caelus.listen() else askMic.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun teach(onHeard: (String) -> Unit) {
        if (hasMic()) caelus.teach(onHeard) else { pendingTeach = onHeard; askMic.launch(Manifest.permission.RECORD_AUDIO) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Assistant.installCrashLog(applicationContext)
        // A classroom panel shouldn't dim while Aelina is up.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            val s by caelus.state.collectAsStateWithLifecycle()
            CaelusTheme {
                BackHandler(enabled = tab != Tab.Core) { tab = Tab.Core }
                Shell(s, tab, onTab = { tab = it }) { wide ->
                    when (tab) {
                        Tab.Core -> HudScreen(s, wide, onListen = ::listen, onRun = caelus::run)
                        Tab.Speak -> SpeakScreen(s, wide, onSpeak = caelus::speak, onStop = caelus::stopTalking, onForget = caelus::forgetSpoken)
                        Tab.Ask -> AskScreen(
                            s, wide,
                            onAsk = caelus::ask, onStop = caelus::stopTalking,
                            onPick = { pickModel.launch(arrayOf("*/*")) },
                            onToggle = caelus::setBrainOn, onRemove = caelus::removeBrain,
                        )
                        Tab.Protocols -> ProtocolsScreen(
                            state = s, wide = wide,
                            onSave = caelus::saveProtocol,
                            onDelete = caelus::deleteProtocol,
                            onRun = caelus::run,
                            onPreview = caelus::preview,
                            onTeach = ::teach,
                            onCancelTeach = caelus::cancelTeach,
                            onAddress = caelus::setAddress,
                        )
                    }
                }
            }
        }
    }

    /**
     * On the Core screen, Space, Enter or a headset / media button starts listening. A Bluetooth
     * remote or an ESP32 acting as a Bluetooth keyboard can trigger Aelina this way, with no changes here.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (event.repeatCount == 0 && keyCode in TRIGGER_KEYS && tab == Tab.Core) {
            listen()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private companion object {
        val TRIGGER_KEYS = setOf(
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_F1,
        )
    }
}
