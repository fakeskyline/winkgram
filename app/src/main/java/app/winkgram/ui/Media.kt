package app.winkgram.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.*
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import app.winkgram.data.tdlib.*
import coil.compose.AsyncImage
import java.io.File

@Composable
private fun filePath(td: TdLibClient, id: Int?): String? {
    var path by remember(id) { mutableStateOf<String?>(null) }
    LaunchedEffect(id) { if (id != null) td.download(id) { path = it } }
    return path
}

@Composable
fun Avatar(td: TdLibClient, name: String, photoId: Int?, size: Int = 52) {
    val path = filePath(td, photoId)
    Box(Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), Alignment.Center) {
        Text(name.take(1).uppercase(), color = MaterialTheme.colorScheme.onPrimaryContainer)
        if (path != null) AsyncImage(File(path), name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

private fun sizeText(bytes: Long) = when {
    bytes >= 1L shl 20 -> "%.1f МБ".format(bytes / 1048576.0)
    else -> "${bytes / 1024} КБ"
}

@Composable
fun MediaView(td: TdLibClient, media: TdMedia) {
    var path by remember(media.fileId) { mutableStateOf<String?>(null) }
    var loading by remember(media.fileId) { mutableStateOf(false) }
    var open by remember(media.fileId) { mutableStateOf(false) }
    fun fetch(then: Boolean) {
        loading = true
        td.download(media.fileId) { path = it; loading = false; open = then && it != null }
    }
    LaunchedEffect(media.fileId) { if (media.kind == MediaKind.PHOTO) fetch(false) }
    val preview = if (media.kind == MediaKind.PHOTO) path else filePath(td, media.thumbId)
    val label = when (media.kind) { MediaKind.VIDEO -> "▶ Видео"; MediaKind.AUDIO -> "▶ Аудио"; MediaKind.PHOTO -> "Фото"; MediaKind.FILE -> "📎 ${media.name}" }
    Column(Modifier.clip(RoundedCornerShape(16.dp)).clickable(enabled = !loading) {
        if (path == null) fetch(media.kind != MediaKind.FILE) else open = media.kind != MediaKind.FILE
    }) {
        if (preview != null) AsyncImage(File(preview), label, Modifier.fillMaxWidth().heightIn(max = 320.dp), contentScale = ContentScale.Fit)
        Text("$label · ${sizeText(media.size)}" + if (media.kind == MediaKind.FILE && path != null) " · загружено" else "", Modifier.padding(vertical = 6.dp))
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    val file = path
    if (open && file != null) Dialog({ open = false }, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black).clickable { open = false }, Alignment.Center) {
            if (media.kind == MediaKind.PHOTO) AsyncImage(File(file), null, Modifier.fillMaxSize()) else Player(file)
        }
    }
}

@Composable
private fun Player(path: String) {
    val context = LocalContext.current
    val player = remember(path) {
        ExoPlayer.Builder(context).build().apply { setMediaItem(MediaItem.fromUri(Uri.fromFile(File(path)))); prepare(); play() }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView({ PlayerView(it).apply { this.player = player } }, Modifier.fillMaxWidth().fillMaxHeight(0.85f))
}
