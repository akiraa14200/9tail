package com.nikhil.yt.orb

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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

@Composable
fun BrowserOrbHost(content: @Composable () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var orbOffset by remember { mutableStateOf(IntOffset.Zero) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF0D111B))) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val maxDragX = with(density) { (maxWidth - 88.dp).roundToPx().coerceAtLeast(0) }
        val maxDragY = with(density) { (maxHeight - 112.dp).roundToPx().coerceAtLeast(0) }

        FakeBrowserBackground(Modifier.fillMaxSize())

        if (expanded) {
            Box(
                Modifier.align(Alignment.Center)
                    .fillMaxWidth(0.94f)
                    .fillMaxHeight(0.82f)
                    .clip(RoundedCornerShape(32.dp))
                    .background(Color(0xF20F1521))
                    .border(1.dp, Color(0xBFFFFFFF), RoundedCornerShape(32.dp))
            ) {
                content()
            }
        }

        Box(
            Modifier.offset { orbOffset }
                .align(Alignment.BottomEnd)
                .padding(22.dp)
                .size(62.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF8A78FF), Color(0xFF263C68), Color(0xFF39B9B0))))
                .border(1.5.dp, Color(0xDDFFFFFF), CircleShape)
                .pointerInput(maxDragX, maxDragY) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        orbOffset = IntOffset(
                            (orbOffset.x + drag.x.roundToInt()).coerceIn(-maxDragX, 0),
                            (orbOffset.y + drag.y.roundToInt()).coerceIn(-maxDragY, 0)
                        )
                    }
                }
                .clickable { expanded = !expanded },
            contentAlignment = Alignment.Center
        ) {
            Text("♫", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FakeBrowserBackground(modifier: Modifier = Modifier) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(34.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BrowserPill("☆  Bookmarks", Modifier.weight(1f))
            BrowserPill("◷  History", Modifier.weight(1f))
            BrowserPill("♫  Music", Modifier.weight(1f))
        }
        Spacer(Modifier.height(42.dp))
        Text("YOUR ANIME & MANGA DESTINATION", color = Color(0xFF79AEEB), fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
        Spacer(Modifier.height(18.dp))
        Text("Explore your world.", color = Color(0xFFF2F4FA), fontSize = 36.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Pick a collection and visit your favourite sites.", color = Color(0xFF9BA8BD), fontSize = 16.sp)
        Spacer(Modifier.height(26.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BrowserPill("Search", Modifier.weight(1f))
            BrowserPill("Library", Modifier.weight(1f))
        }
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.weight(1f).height(180.dp).clip(RoundedCornerShape(26.dp)).background(Color(0xFF203650)))
            Box(Modifier.weight(1f).height(180.dp).clip(RoundedCornerShape(26.dp)).background(Color(0xFF382843)))
        }
        Spacer(Modifier.height(28.dp))
        Text("YOUR COLLECTION", color = Color(0xFF9BA8BD), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        BrowserSite("mangafire.to", "https://mangafire.to/")
        Spacer(Modifier.height(12.dp))
        BrowserSite("mkissa.to", "https://mkissa.to/manga")
        Spacer(Modifier.height(90.dp))
    }
}

@Composable
private fun BrowserPill(label: String, modifier: Modifier = Modifier) {
    Box(modifier.height(58.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF222D40)), contentAlignment = Alignment.Center) {
        Text(label, color = Color(0xFFEAF0FA), fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun BrowserSite(title: String, url: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF1B2535)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(17.dp)).background(Color(0xFF26364E)), contentAlignment = Alignment.Center) {
            Text("M", color = Color(0xFF79AEEB), fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(15.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color(0xFFF1F4FA), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(url, color = Color(0xFF9BA8BD), fontSize = 12.sp)
        }
        Text("↗", color = Color(0xFF79AEEB), fontSize = 25.sp)
    }
}
