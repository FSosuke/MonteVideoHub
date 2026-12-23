package com.fsosuke.montevideohub

import android.Manifest
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fsosuke.montevideohub.ui.MonteVideoHubApp
import com.fsosuke.montevideohub.ui.theme.MonteTheme

class MainActivity : ComponentActivity() {

    private var pip by mutableStateOf(false)
    private var pipReady = false
    private var pipParams: PictureInPictureParams? = null

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        // Für die Wiedergabe-Benachrichtigung (Android 13+, also auch Xperia 5 V)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        addOnPictureInPictureModeChangedListener { pip = it.isInPictureInPictureMode }
        setContent {
            MonteTheme {
                MonteVideoHubApp(pip = pip, onPipReady = ::updatePip)
            }
        }
    }

    /** Ab Android 12 wechselt das System beim Verlassen selbst ins kleine Fenster, davor per onUserLeaveHint. */
    private fun updatePip(ready: Boolean, aspect: Float) {
        pipReady = ready
        // Android erlaubt nur Seitenverhältnisse zwischen 1:2,39 und 2,39:1
        val ratio = (if (aspect > 0) aspect else 16f / 9f).coerceIn(0.42f, 2.38f)
        val params = PictureInPictureParams.Builder().setAspectRatio(Rational((ratio * 1000).toInt(), 1000))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) params.setAutoEnterEnabled(ready).setSeamlessResizeEnabled(true)
        pipParams = params.build()
        runCatching { setPictureInPictureParams(pipParams!!) }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (pipReady && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            pipParams?.let { runCatching { enterPictureInPictureMode(it) } }
        }
    }
}
