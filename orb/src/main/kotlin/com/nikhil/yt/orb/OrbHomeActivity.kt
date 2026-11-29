package com.nikhil.yt.orb

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.nikhil.yt.MainActivity

class OrbHomeActivity : ComponentActivity() {
    private val overlayPermission =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (Settings.canDrawOverlays(this)) startOrbService()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(5, 6, 10)
        window.navigationBarColor = android.graphics.Color.rgb(5, 6, 10)
        setContent {
            MaterialTheme {
                OrbHome(
                    onEnableOrb = ::requestOverlayPermission,
                    onOpenMusic = {
                        startActivity(Intent(this, MainActivity::class.java))
                    },
                )
            }
        }
    }

    private fun requestOverlayPermission() {
        if (Settings.canDrawOverlays(this)) {
            startOrbService()
        } else {
            overlayPermission.launch(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName"),
                ),
            )
        }
    }

    private fun startOrbService() {
        ContextCompat.startForegroundService(
            this,
            Intent(this, MusicOrbService::class.java),
        )
    }
}

@Composable
private fun OrbHome(
    onEnableOrb: () -> Unit,
    onOpenMusic: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val transition = rememberInfiniteTransition(label = "orb-pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orb-scale",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05060A)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(164.dp)
                    .scale(pulse)
                    .background(
                        Brush.sweepGradient(
                            listOf(
                                Color(0xFF6C5CE7),
                                Color(0xFF1BC5BD),
                                Color(0xFFB56CFF),
                                Color(0xFF6C5CE7),
                            ),
                        ),
                        CircleShape,
                    )
                    .clickable { expanded = !expanded },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(148.dp)
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0xFF313653), Color(0xFF10121D), Color(0xFF080910)),
                            ),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "♫",
                        color = Color.White,
                        fontSize = 62.sp,
                        fontWeight = FontWeight.Light,
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Spacer(Modifier.height(18.dp))
                    Text("MUSIC ORB", color = Color(0xFFB9BED1), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Button(onClick = onEnableOrb) {
                        Text("Enable floating orb")
                    }
                    OutlinedButton(onClick = onOpenMusic) {
                        Text("Open full music system")
                    }
                }
            }
        }
    }
}
