package com.maxmilles.player

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout
import java.util.Locale

private val Lime = Color(0xFFC6ED65)
private val Lavender = Color(0xFFB9A5F2)
private val DarkBackground = Color(0xFF151611)
private val DarkSurface = Color(0xFF20211C)
private val LightBackground = Color(0xFFF7F7F2)

private data class VideoItem(
    val id: Long, val uri: Uri, val name: String, val duration: Long,
    val size: Long, val folder: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MillesPlayerApp() }
    }
}

private fun videoPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun hasVideoPermission(context: Context): Boolean {
    val full = ContextCompat.checkSelfPermission(context, videoPermissions()[0]) == PackageManager.PERMISSION_GRANTED
    val selected = Build.VERSION.SDK_INT >= 34 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
    return full || selected
}

private fun scanVideos(context: Context): List<VideoItem> {
    val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.DURATION, MediaStore.Video.Media.SIZE,
        MediaStore.Video.Media.BUCKET_DISPLAY_NAME
    )
    val found = mutableListOf<VideoItem>()
    context.contentResolver.query(collection, projection, null, null,
        MediaStore.Video.Media.DATE_ADDED + " DESC")?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
        val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
        val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
        val folderCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
        while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            found.add(VideoItem(
                id, ContentUris.withAppendedId(collection, id),
                cursor.getString(nameCol) ?: "Untitled video",
                cursor.getLong(durationCol), cursor.getLong(sizeCol),
                cursor.getString(folderCol) ?: "Other"
            ))
        }
    }
    return found
}

@Composable
private fun MillesPlayerApp() {
    val context = LocalContext.current
    var dark by remember { mutableStateOf(true) }
    var tab by remember { mutableStateOf("Home") }
    var videos by remember { mutableStateOf(emptyList<VideoItem>()) }
    val recentlyPlayed = remember { mutableStateListOf<VideoItem>() }
    var activeVideo by remember { mutableStateOf<VideoItem?>(null) }
    var folderFilter by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var permissionGranted by remember { mutableStateOf(hasVideoPermission(context)) }
    val scope = rememberCoroutineScope()

    fun refresh() {
        if (hasVideoPermission(context)) {
            permissionGranted = true
            scope.launch {
                loading = true
                try {
                    videos = withContext(Dispatchers.IO) { scanVideos(context) }
                } finally {
                    loading = false
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionGranted = hasVideoPermission(context)
        if (permissionGranted) refresh()
    }

    LaunchedEffect(Unit) { refresh() }

    val background = if (dark) DarkBackground else LightBackground
    val surface = if (dark) DarkSurface else Color.White
    val foreground = if (dark) Color(0xFFF5F5EF) else Color(0xFF191A16)
    val muted = if (dark) Color(0xFF92948A) else Color(0xFF77796F)
    val filtered = (if (tab == "History") recentlyPlayed.toList() else videos)
        .filter { it.name.contains(search, true) }
        .filter { folderFilter == null || it.folder == folderFilter }
    val grouped = videos.groupBy { it.folder }.toSortedMap()

    MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = Lime, surface = surface)
        else lightColorScheme(primary = Color(0xFF637D2E), surface = surface)) {
        Surface(Modifier.fillMaxSize(), color = background) {
            if (activeVideo != null) {
                PlayerScreen(activeVideo!!, dark) { activeVideo = null }
            } else {
                Column(Modifier.fillMaxSize()) {
                    LazyColumn(
                        Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 24.dp)
                    ) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("MILLES", color = foreground, fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                                    Text("PLAYER", color = Lime, fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                                }
                                Text(if (dark) "☼" else "☾", color = foreground, fontSize = 23.sp,
                                    modifier = Modifier.clickable { dark = !dark }.padding(10.dp))
                                Text("↻", color = foreground, fontSize = 23.sp,
                                    modifier = Modifier.clickable { refresh() }.padding(10.dp))
                            }
                            Spacer(Modifier.height(34.dp))
                            Text(
                                when (tab) {
                                    "Folders" -> "Your folders"
                                    "Library" -> "All videos"
                                    "History" -> "Watch history"
                                    else -> "Your screen.\nYour stories."
                                },
                                color = foreground, fontSize = 31.sp, lineHeight = 36.sp,
                                fontWeight = FontWeight.Medium, letterSpacing = (-1).sp
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(videos.size.toString() + " videos on this device", color = muted, fontSize = 12.sp)
                            Spacer(Modifier.height(22.dp))
                            OutlinedTextField(
                                value = search, onValueChange = { search = it },
                                modifier = Modifier.fillMaxWidth(), singleLine = true,
                                placeholder = { Text("Search your videos", color = muted, fontSize = 13.sp) },
                                leadingIcon = { Text("⌕", color = muted, fontSize = 22.sp) },
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Lime,
                                    unfocusedBorderColor = if (dark) Color(0xFF383A31) else Color(0xFFE4E4DC),
                                    focusedTextColor = foreground, unfocusedTextColor = foreground,
                                    cursorColor = Lime
                                )
                            )
                            Spacer(Modifier.height(18.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Home", "Folders", "Library", "History").forEach { label ->
                                    val selected = tab == label
                                    Box(Modifier.clip(CircleShape)
                                        .background(if (selected) Lime else surface)
                                        .clickable { tab = label; search = ""; folderFilter = null }
                                        .padding(horizontal = 13.dp, vertical = 9.dp)) {
                                        Text(label, color = if (selected) Color(0xFF171910) else muted,
                                            fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
                                    }
                                }
                            }
                            Spacer(Modifier.height(25.dp))
                        }

                        when (tab) {
                            "Folders" -> {
                                if (grouped.isEmpty()) item {
                                    EmptyCard("No folders found", "Folders with videos will appear here.", Lavender, foreground, muted, surface)
                                } else items(grouped.keys.toList()) { folder ->
                                    FolderItem(folder, grouped[folder]?.size ?: 0, surface, foreground, muted) {
                                        folderFilter = folder
                                        tab = "Library"
                                    }
                                }
                            }
                            "History" -> {
                                if (filtered.isEmpty()) item {
                                    EmptyCard("Nothing played yet", "Your recently played videos will appear here.", Lavender, foreground, muted, surface)
                                } else items(if (tab == "Home") filtered.take(12) else filtered, key = { it.id }) { video ->
                                    VideoRow(video, surface, foreground, muted, dark) {
                                        recentlyPlayed.removeAll { it.id == video.id }
                                        recentlyPlayed.add(0, video)
                                        activeVideo = video
                                    }
                                }
                            }
                            else -> {
                                item {
                                    if (folderFilter != null) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("Folder: " + folderFilter, color = muted, fontSize = 11.sp,
                                                modifier = Modifier.weight(1f))
                                            Text("CLEAR", color = Lime, fontSize = 10.sp,
                                                modifier = Modifier.clickable { folderFilter = null }.padding(6.dp))
                                        }
                                        Spacer(Modifier.height(8.dp))
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(if (tab == "Home") "Recently added" else "Your library",
                                            color = foreground, fontSize = 19.sp, fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f))
                                        Text("NEWEST FIRST", color = muted, fontSize = 9.sp, letterSpacing = 1.sp)
                                    }
                                    Spacer(Modifier.height(13.dp))
                                }
                                if (!permissionGranted) {
                                    item {
                                        EmptyCard("Bring your videos together",
                                            "Allow video access to build your offline library.", Lime, foreground, muted, surface)
                                        Spacer(Modifier.height(12.dp))
                                        Button(onClick = { permissionLauncher.launch(videoPermissions()) },
                                            colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Color(0xFF171910))) {
                                            Text("Allow video access")
                                        }
                                    }
                                } else if (loading) {
                                    item { Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = Lime)
                                    } }
                                } else if (filtered.isEmpty()) {
                                    item {
                                        EmptyCard(if (search.isBlank()) "No videos found" else "No matching videos",
                                            if (search.isBlank()) "Videos stored on your device will appear here." else "Try a different search.",
                                            Lime, foreground, muted, surface)
                                    }
                                } else items(if (tab == "Home") filtered.take(12) else filtered, key = { it.id }) { video ->
                                    VideoRow(video, surface, foreground, muted, dark) {
                                        recentlyPlayed.removeAll { it.id == video.id }
                                        recentlyPlayed.add(0, video)
                                        activeVideo = video
                                    }
                                }
                            }
                        }
                    }
                    BottomBar(tab, foreground, muted, surface) { tab = it; search = "" }
                }
            }
        }
    }
}

@Composable
private fun VideoRow(video: VideoItem, surface: Color, foreground: Color, muted: Color,
                     dark: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(17.dp))
        .background(surface).clickable(onClick = onClick).padding(11.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(104.dp, 72.dp).clip(RoundedCornerShape(11.dp))
            .background(if (dark) Color(0xFF303329) else Color(0xFFE9EADF)),
            contentAlignment = Alignment.Center) {
            Text("▶", color = Lime, fontSize = 23.sp)
            Text(formatTime(video.duration), color = Color.White, fontSize = 9.sp,
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp))
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(video.name, color = foreground, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(5.dp))
            Text(video.folder, color = muted, fontSize = 10.sp, maxLines = 1)
            Spacer(Modifier.height(3.dp))
            Text(formatSize(video.size), color = muted, fontSize = 10.sp)
        }
        Text("›", color = muted, fontSize = 25.sp)
    }
}

@Composable
private fun FolderItem(name: String, count: Int, surface: Color, foreground: Color, muted: Color, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 9.dp).clip(RoundedCornerShape(15.dp))
        .background(surface).clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Lavender.copy(alpha = .18f)),
            contentAlignment = Alignment.Center) { Text("▰", color = Lavender, fontSize = 17.sp) }
        Spacer(Modifier.width(12.dp))
        Text(name, color = foreground, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f))
        Text(count.toString() + " videos", color = muted, fontSize = 11.sp)
    }
}

@Composable
private fun EmptyCard(title: String, description: String, accent: Color,
                      foreground: Color, muted: Color, surface: Color) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(surface)
        .padding(horizontal = 22.dp, vertical = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(accent.copy(alpha = .16f)),
            contentAlignment = Alignment.Center) { Text("▶", color = accent, fontSize = 19.sp) }
        Spacer(Modifier.height(14.dp))
        Text(title, color = foreground, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(description, color = muted, fontSize = 11.sp, lineHeight = 17.sp)
    }
}

private data class PlaybackSession(val vlc: LibVLC, val player: MediaPlayer)

@Composable
private fun PlayerScreen(video: VideoItem, dark: Boolean, onBack: () -> Unit) {
    var session by remember(video.uri) { mutableStateOf<PlaybackSession?>(null) }
    var playing by remember(video.uri) { mutableStateOf(true) }
    var duration by remember(video.uri) { mutableLongStateOf(video.duration) }
    var current by remember(video.uri) { mutableLongStateOf(0L) }
    var slider by remember(video.uri) { mutableFloatStateOf(0f) }

    LaunchedEffect(session) {
        while (session != null) {
            val player = session?.player ?: break
            playing = player.isPlaying
            if (player.length > 0) {
                duration = player.length
                current = player.time.coerceAtLeast(0L)
                slider = (current.toFloat() / duration.coerceAtLeast(1L)).coerceIn(0f, 1f)
            }
            delay(500)
        }
    }

    DisposableEffect(video.uri) {
        onDispose {
            session?.let { playback ->
                playback.player.stop()
                playback.player.detachViews()
                playback.player.release()
                playback.vlc.release()
            }
            session = null
        }
    }

    Column(Modifier.fillMaxSize().background(if (dark) DarkBackground else Color.Black)
        .navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = Color.White, fontSize = 32.sp,
                modifier = Modifier.clickable { onBack() }.padding(end = 12.dp))
            Text(video.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        key(video.uri) {
            AndroidView(
                modifier = Modifier.fillMaxWidth().weight(1f).background(Color.Black),
                factory = { ctx ->
                    VLCVideoLayout(ctx).also { layout ->
                        val vlc = LibVLC(ctx, arrayListOf("--no-drop-late-frames", "--no-skip-frames"))
                        val player = MediaPlayer(vlc)
                        player.attachViews(layout, null, false, false)
                        val media = Media(vlc, video.uri)
                        player.media = media
                        media.release()
                        session = PlaybackSession(vlc, player)
                        player.play()
                    }
                },
                update = {}
            )
        }
        Column(Modifier.fillMaxWidth().background(DarkSurface).padding(18.dp)) {
            Slider(value = slider, onValueChange = { slider = it },
                onValueChangeFinished = { session?.player?.time = (slider * duration).toLong() },
                colors = SliderDefaults.colors(thumbColor = Lime, activeTrackColor = Lime))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(current), color = Color.LightGray, fontSize = 10.sp)
                Text(formatTime(duration), color = Color.LightGray, fontSize = 10.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically) {
                Text("−10s", color = Color.White, fontSize = 13.sp,
                    modifier = Modifier.clickable {
                        session?.player?.let { it.time = (it.time - 10_000L).coerceAtLeast(0L) }
                    }.padding(16.dp))
                Text(if (playing) "Ⅱ" else "▶", color = Lime, fontSize = 30.sp,
                    modifier = Modifier.clickable {
                        session?.player?.let { if (it.isPlaying) it.pause() else it.play() }
                        playing = !playing
                    }.padding(horizontal = 24.dp, vertical = 8.dp))
                Text("+10s", color = Color.White, fontSize = 13.sp,
                    modifier = Modifier.clickable {
                        session?.player?.let { it.time = (it.time + 10_000L).coerceAtMost(duration) }
                    }.padding(16.dp))
            }
        }
    }
}

@Composable
private fun BottomBar(selected: String, foreground: Color, muted: Color,
                      surface: Color, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().background(surface).navigationBarsPadding()
        .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
        listOf("Home", "Folders", "Library", "History").forEach { item ->
            Column(Modifier.clip(RoundedCornerShape(13.dp)).clickable { onSelect(item) }
                .padding(horizontal = 13.dp, vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(when (item) { "Home" -> "⌂"; "Folders" -> "▤"; "Library" -> "▣"; else -> "◷" },
                    color = if (selected == item) Lime else muted, fontSize = 19.sp)
                Text(item, color = if (selected == item) foreground else muted, fontSize = 9.sp,
                    fontWeight = if (selected == item) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.getDefault(), "%d:%02d:%02d", h, m, s)
    else String.format(Locale.getDefault(), "%d:%02d", m, s)
}

private fun formatSize(bytes: Long): String =
    if (bytes < 1024L) bytes.toString() + " B"
    else String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
