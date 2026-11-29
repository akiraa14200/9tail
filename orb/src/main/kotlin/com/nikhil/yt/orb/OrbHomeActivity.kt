package com.nikhil.yt.orb

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

class OrbHomeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(13, 17, 27)
        window.navigationBarColor = android.graphics.Color.rgb(13, 17, 27)
        setContent { MaterialTheme { BrowserOrbScreen() } }
    }
}

@Composable
private fun BrowserOrbScreen() {
    var expanded by remember { mutableStateOf(false) }
    var orbOffset by remember { mutableStateOf(IntOffset.Zero) }
    var selectedTab by remember { mutableStateOf("Home") }
    var playing by remember { mutableStateOf(false) }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color(0xFF0D111B))
    ) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val maxX = with(density) { (maxWidth - 88.dp).roundToPx() }
        val maxY = with(density) { (maxHeight - 112.dp).roundToPx() }

        Column(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
            Spacer(Modifier.height(28.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FakePill("☆  Bookmarks", Modifier.weight(1f))
                FakePill("◷  History", Modifier.weight(1f))
                FakePill("♫  Music", Modifier.weight(1f))
            }
            Spacer(Modifier.height(42.dp))
            Text("YOUR ANIME & MANGA DESTINATION", color = Color(0xFF79AEEB), fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            Spacer(Modifier.height(18.dp))
            Text("Explore your world.", color = Color(0xFFF2F4FA), fontSize = 38.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Pick a collection and visit your favourite sites.", color = Color(0xFF9BA8BD), fontSize = 17.sp)
            Spacer(Modifier.height(26.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FakePill("Search", Modifier.weight(1f))
                FakePill("Library", Modifier.weight(1f))
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.weight(1f).height(190.dp).clip(RoundedCornerShape(28.dp)).background(Color(0xFF203650)))
                Box(Modifier.weight(1f).height(190.dp).clip(RoundedCornerShape(28.dp)).background(Color(0xFF382843)))
            }
            Spacer(Modifier.height(28.dp))
            Text("YOUR COLLECTION", color = Color(0xFF9BA8BD), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            FakeSite("mangafire.to", "https://mangafire.to/")
            Spacer(Modifier.height(12.dp))
            FakeSite("mkissa.to", "https://mkissa.to/manga")
        }

        if (expanded) {
            Box(
                Modifier.fillMaxSize().background(Color(0x66070B13)).clickable { expanded = false },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 34.dp)
                        .clip(RoundedCornerShape(34.dp))
                        .background(Color(0xC8101521))
                        .border(1.dp, Color(0xAFFFFFFF), RoundedCornerShape(34.dp))
                        .padding(18.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf("Home", "Library", "Search", "Settings").forEach { tab ->
                            Box(
                                Modifier.weight(1f).clip(RoundedCornerShape(13.dp))
                                    .background(if (selectedTab == tab) Color(0xFF33445E) else Color(0x442B3547))
                                    .clickable { selectedTab = tab }.padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(tab, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(selectedTab, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("⌄", color = Color(0xFFB8C3D6), fontSize = 24.sp, modifier = Modifier.clickable { expanded = false })
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                            .background(Color(0x332B3B55))
                            .border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(26.dp))
                            .padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(78.dp).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(Color(0xFF5D79B5), Color(0xFF8B668D)))), contentAlignment = Alignment.Center) {
                            Text("♫", color = Color.White, fontSize = 31.sp)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Song name", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                            Text("Artist name", color = Color(0xFF9BA8BD), fontSize = 12.sp)
                            Spacer(Modifier.height(15.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                                Text("◀◀", color = Color(0xFFD0B5B2), fontSize = 18.sp)
                                Text(if (playing) "Ⅱ" else "▶", color = Color(0xFFD0B5B2), fontSize = 24.sp, modifier = Modifier.clickable { playing = !playing })
                                Text("▶▶", color = Color(0xFFD0B5B2), fontSize = 18.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Tap outside to collapse", color = Color(0xFF8996AA), fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                }
            }
        }

        Box(
            Modifier.offset { orbOffset }
                .align(Alignment.BottomEnd).padding(22.dp)
                .size(64.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF7D70F5), Color(0xFF263C68), Color(0xFF39B9B0))))
                .border(1.5.dp, Color(0xCCFFFFFF), CircleShape)
                .pointerInput(maxX, maxY) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        orbOffset = IntOffset(
                            (orbOffset.x + drag.x.roundToInt()).coerceIn(-maxX, 0),
                            (orbOffset.y + drag.y.roundToInt()).coerceIn(-maxY, 0)
                        )
                    }
                }
                .clickable { expanded = !expanded },
            contentAlignment = Alignment.Center
        ) {
            Text("♫", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FakePill(label: String, modifier: Modifier = Modifier) {
    Box(modifier.height(58.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF222D40)), contentAlignment = Alignment.Center) {
        Text(label, color = Color(0xFFEAF0FA), fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun FakeSite(title: String, url: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF1B2535)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF26364E)), contentAlignment = Alignment.Center) {
            Text("M", color = Color(0xFF79AEEB), fontSize = 25.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color(0xFFF1F4FA), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(url, color = Color(0xFF9BA8BD), fontSize = 12.sp)
        }
        Text("↗", color = Color(0xFF79AEEB), fontSize = 26.sp)
    }
}
