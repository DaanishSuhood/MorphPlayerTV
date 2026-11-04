package io.github.daanishsuhood.morphplayertv.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.tv.material3.Button
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import io.github.daanishsuhood.morphplayertv.MorphApp
import io.github.daanishsuhood.morphplayertv.Navigator
import io.github.daanishsuhood.morphplayertv.R
import io.github.daanishsuhood.morphplayertv.Screen
import io.github.daanishsuhood.morphplayertv.data.Drive
import io.github.daanishsuhood.morphplayertv.data.MediaFiles
import io.github.daanishsuhood.morphplayertv.data.Storage
import io.github.daanishsuhood.morphplayertv.data.StorageAccess
import io.github.daanishsuhood.morphplayertv.data.formatTime
import io.github.daanishsuhood.morphplayertv.net.Updates
import kotlinx.coroutines.android.awaitFrame
import java.io.File

@Composable
fun HomeScreen(nav: Navigator) {
    val context = LocalContext.current
    val app = MorphApp.instance
    var drives by remember { mutableStateOf(emptyList<Drive>()) }
    var access by remember { mutableStateOf(Storage.access(context)) }

    fun refresh() {
        drives = Storage.drives(context)
        access = Storage.access(context)
    }

    // Coming back from the permission screens, or from anywhere else: look again.
    LifecycleResumeEffect(Unit) {
        refresh()
        onPauseOrDispose {}
    }

    // A USB drive plugged in or pulled out while the home screen is showing.
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = refresh()
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(Intent.ACTION_MEDIA_REMOVED)
            addAction(Intent.ACTION_MEDIA_EJECT)
            addDataScheme("file")
        }
        // Only system broadcasts: no other app needs to reach it.
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }

    val askForMedia = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }

    val stateVersion by app.state.changes.collectAsState()
    val continueWatching = remember(stateVersion, access, drives) {
        if (access == StorageAccess.None) emptyList()
        else app.state.resumeEntries().filter { File(it.first).exists() }.take(15)
    }
    val streams = remember(stateVersion) { app.state.streams().take(10) }
    val update by Updates.available.collectAsState()

    // Focus starts on the first drive, once the drives are known.
    val firstTile = remember { FocusRequester() }
    LaunchedEffect(drives.isEmpty(), access) {
        awaitFrame()
        try { firstTile.requestFocus() } catch (_: IllegalStateException) {}
    }

    LazyColumn(
        contentPadding = ScreenPadding,
        verticalArrangement = Arrangement.spacedBy(26.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_play), contentDescription = null, tint = Accent, modifier = Modifier.size(34.dp))
                Spacer(Modifier.size(8.dp))
                Text("MorphPlayer", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = Fg)
                Text("TV", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = Accent)
            }
        }

        update?.let { release ->
            item {
                Tile(
                    icon = R.drawable.ic_update,
                    title = "Update to MorphPlayerTV ${release.version}",
                    subtitle = "You have ${Updates.currentVersion}. Opens Settings to install it.",
                    onClick = { nav.push(Screen.Settings) },
                    width = 420,
                )
            }
        }

        if (access == StorageAccess.None) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle("USB drives")
                    Text("MorphPlayerTV needs permission to show the videos and music on your drives.", color = Fg, fontSize = 16.sp)
                    Button(onClick = { askForMedia.launch(Storage.mediaPermissions) }, modifier = Modifier.focusRequester(firstTile)) {
                        Text("Allow access")
                    }
                }
            }
        } else {
            item {
                Column {
                    SectionTitle("Drives")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(drives, key = { it.root.path }) { drive ->
                            Tile(
                                icon = R.drawable.ic_drive,
                                title = drive.name,
                                subtitle = if (drive.removable) "USB" else "This box",
                                onClick = { nav.push(Screen.Browser(drive.root.path, drive.name)) },
                                modifier = if (drive == drives.first()) Modifier.focusRequester(firstTile) else Modifier,
                            )
                        }
                    }
                    if (drives.none { it.removable }) {
                        Text("Plug in a USB drive and it appears here.", color = FgDim, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp))
                    }
                    if (access == StorageAccess.MediaOnly) {
                        Text(
                            "Subtitle files are hidden until MorphPlayerTV has All files access: see Settings → USB access.",
                            color = FgDim,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                }
            }
        }

        if (continueWatching.isNotEmpty()) {
            item {
                Column {
                    SectionTitle("Continue watching")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(continueWatching, key = { it.first }) { (path, point) ->
                            val file = File(path)
                            Tile(
                                icon = if (MediaFiles.isAudio(file.name)) R.drawable.ic_music else R.drawable.ic_movie,
                                title = file.nameWithoutExtension,
                                subtitle = "${formatTime(point.timeMs)} of ${formatTime(point.lengthMs)}",
                                progress = if (point.lengthMs > 0) point.timeMs.toFloat() / point.lengthMs else null,
                                onClick = {
                                    // The rest of its folder plays on after it, as when opened from the folder.
                                    val folder = file.parentFile?.listFiles()
                                        ?.filter { it.isFile && MediaFiles.isMedia(it.name) }
                                        ?.sortedWith(compareBy(MediaFiles.naturalOrder) { it.name })
                                        ?.takeIf { list -> list.any { it.path == file.path } }
                                        ?: listOf(file)
                                    app.player.playFiles(folder, folder.indexOfFirst { it.path == file.path }.coerceAtLeast(0))
                                    nav.openPlayer()
                                },
                            )
                        }
                    }
                }
            }
        }

        item {
            Column {
                SectionTitle("Streams")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    item {
                        Tile(icon = R.drawable.ic_add, title = "Open a stream", subtitle = "Type or paste an address", onClick = { nav.push(Screen.Streams) })
                    }
                    items(streams, key = { it.url }) { stream ->
                        Tile(
                            icon = R.drawable.ic_link,
                            title = stream.title,
                            subtitle = stream.url,
                            onClick = {
                                app.player.playLocation(stream.url, rememberStream = true)
                                nav.openPlayer()
                            },
                        )
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                LinkPanel(Modifier.weight(1f))
                Tile(icon = R.drawable.ic_settings, title = "Settings", subtitle = "Audio, updates, USB access", onClick = { nav.push(Screen.Settings) })
            }
        }
    }
}
