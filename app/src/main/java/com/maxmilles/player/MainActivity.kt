package com.maxmilles.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Lime = Color(0xFFC6ED65)
private val Lavender = Color(0xFFB9A5F2)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MillesPlayerApp() }
    }
}

@Composable
private fun MillesPlayerApp() {
    var isDark by remember { mutableStateOf(true) }
    var selectedTab by remember { mutableStateOf("Home") }
    val bg = if (isDark) Color(0xFF151611) else Color(0xFFF7F7F2)
    val surface = if (isDark) Color(0xFF20211C) else Color(0xFFFFFFFF)
    val text = if (isDark) Color(0xFFF5F5EF) else Color(0xFF191A16)
    val muted = if (isDark) Color(0xFF92948A) else Color(0xFF77796F)

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = bg) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp)
                ) {
                    Spacer(Modifier.height(22.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("MILLES", color = text, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                            Text("PLAYER", color = Lime, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 4.sp)
                        }
                        Text("⌕", color = text, fontSize = 29.sp, modifier = Modifier.clickable { selectedTab = "Search" }.padding(horizontal = 12.dp))
                        Text(if (isDark) "☼" else "☾", color = text, fontSize = 22.sp, modifier = Modifier.clickable { isDark = !isDark }.padding(6.dp))
                    }
                    Spacer(Modifier.height(38.dp))
                    Text("YOUR LIBRARY", color = muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.2.sp)
                    Spacer(Modifier.height(7.dp))
                    Text(
                        when (selectedTab) {
                            "Folders" -> "Folders"
                            "Library" -> "All videos"
                            "History" -> "Watch history"
                            else -> "Watch something."
                        },
                        color = text, fontSize = 30.sp, fontWeight = FontWeight.Medium, letterSpacing = (-1).sp
                    )
                    Spacer(Modifier.height(22.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        FilterChip("All videos", true, text, surface, muted)
                        FilterChip("Folders", false, text, surface, muted)
                        FilterChip("Recent", false, text, surface, muted)
                    }
                    Spacer(Modifier.height(30.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Continue watching", color = text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("VIEW ALL", color = Lime, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    }
                    Spacer(Modifier.height(13.dp))
                    EmptyContinueCard(surface, text, muted)
                    Spacer(Modifier.height(31.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Recently added", color = text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("SEE ALL", color = Lime, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    }
                    Spacer(Modifier.height(14.dp))
                    EmptyLibrary(surface, text, muted)
                    Spacer(Modifier.height(30.dp))
                    Text("YOUR COLLECTION", color = muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
                    Spacer(Modifier.height(13.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CollectionTile("Movies", "Browse folders", Lavender, surface, text, Modifier.weight(1f))
                        CollectionTile("Downloads", "Offline videos", Lime, surface, text, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(26.dp))
                }
                BottomBar(selectedTab, text, muted, surface) { selectedTab = it }
            }
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, text: Color, surface: Color, muted: Color) {
    Box(
        modifier = Modifier.clip(CircleShape)
            .background(if (selected) Lime else surface)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(label, color = if (selected) Color(0xFF171910) else muted, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
    }
}

@Composable
private fun EmptyContinueCard(surface: Color, text: Color, muted: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(surface).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(width = 112.dp, height = 82.dp).clip(RoundedCornerShape(13.dp))
                .background(Color(0xFF303329)),
            contentAlignment = Alignment.Center
        ) {
            Text("▶", color = Lime, fontSize = 24.sp)
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Pick up where you left off", color = text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(5.dp))
            Text("Your watch history will appear here.", color = muted, fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun EmptyLibrary(surface: Color, text: Color, muted: Color) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(surface).padding(vertical = 27.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("▣", color = Lime, fontSize = 26.sp)
        Spacer(Modifier.height(9.dp))
        Text("Your videos will live here", color = text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(5.dp))
        Text("Allow access to your videos to build your library.", color = muted, fontSize = 11.sp)
    }
}

@Composable
private fun CollectionTile(title: String, subtitle: String, accent: Color, surface: Color, text: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(surface).padding(16.dp)) {
        Box(Modifier.size(29.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(accent))
        }
        Spacer(Modifier.height(15.dp))
        Text(title, color = text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = Color.Gray, fontSize = 10.sp)
    }
}

@Composable
private fun BottomBar(selected: String, text: Color, muted: Color, surface: Color, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().background(surface).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf("Home", "Folders", "Library", "History").forEach { item ->
            Column(
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onSelect(item) }.padding(horizontal = 12.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    when (item) { "Home" -> "⌂"; "Folders" -> "▤"; "Library" -> "▣"; else -> "◷" },
                    color = if (selected == item) Lime else muted, fontSize = 19.sp
                )
                Text(item, color = if (selected == item) text else muted, fontSize = 9.sp, fontWeight = if (selected == item) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}
