package com.nikhil.yt.orb

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

/** Permission gate only: the orb lives exclusively in the floating window. */
class OrbHomeActivity : ComponentActivity() {
    private val overlayPermission =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (Settings.canDrawOverlays(this)) {
                startOrbService()
                finish()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Settings.canDrawOverlays(this)) {
            startOrbService()
            finish()
            return
        }
        window.statusBarColor = android.graphics.Color.rgb(5, 6, 10)
        window.navigationBarColor = android.graphics.Color.rgb(5, 6, 10)
        setContent {
            MaterialTheme { PermissionGate() }
        }
        overlayPermission.launch(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName"),
            ),
        )
    }

    private fun startOrbService() {
        ContextCompat.startForegroundService(this, Intent(this, MusicOrbService::class.java))
    }
}

@Composable
private fun PermissionGate() {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFF05060A)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Allow display over other apps to use the floating music window",
            color = Color.White,
            fontSize = 14.sp,
        )
    }
}
