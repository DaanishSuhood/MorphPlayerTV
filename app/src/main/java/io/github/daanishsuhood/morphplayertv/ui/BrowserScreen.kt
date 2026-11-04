package io.github.daanishsuhood.morphplayertv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.Text
import io.github.daanishsuhood.morphplayertv.MorphApp
import io.github.daanishsuhood.morphplayertv.Navigator
import io.github.daanishsuhood.morphplayertv.R
import io.github.daanishsuhood.morphplayertv.Screen
import io.github.daanishsuhood.morphplayertv.data.MediaFiles
import io.github.daanishsuhood.morphplayertv.data.formatTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.withContext
import java.io.File

private enum class EntryKind { Folder, Video, Audio, Playlist }

private data class Entry(val file: File, val kind: EntryKind)

/** Folders first, then videos, music and playlists, in natural order. Hidden files and everything else are left out. */
private fun listEntries(folder: File): List<Entry>? {
    val files = folder.listFiles() ?: return null
    return files
        .filter { !it.isHidden }
        .mapNotNull { file ->
            when {
                file.isDirectory -> Entry(file, EntryKind.Folder)
                MediaFiles.isVideo(file.name) -> Entry(file, EntryKind.Video)
                MediaFiles.isAudio(file.name) -> Entry(file, EntryKind.Audio)
                MediaFiles.isPlaylist(file.name) -> Entry(file, EntryKind.Playlist)
                else -> null
            }
        }
        .sortedWith(compareBy<Entry> { it.kind != EntryKind.Folder }.thenBy(MediaFiles.naturalOrder) { it.file.name })
}

@Composable
fun BrowserScreen(folder: File, title: String, nav: Navigator) {
    val app = MorphApp.instance
    // null while reading; an empty list for an empty folder; null result means it couldn't be read.
    val entries by produceState<Result<List<Entry>>?>(null, folder) {
        value = withContext(Dispatchers.IO) {
            listEntries(folder)?.let { Result.success(it) } ?: Result.failure(Exception("unreadable"))
        }
    }
    val stateVersion by app.state.changes.collectAsState()

    val listState = rememberLazyListState()
    var focusedIndex by rememberSaveable { mutableIntStateOf(0) }
    val focusTarget = remember { FocusRequester() }

    // Back from a subfolder or the player: the same entry has focus again.
    LaunchedEffect(entries) {
        val list = entries?.getOrNull() ?: return@LaunchedEffect
        if (list.isEmpty()) return@LaunchedEffect
        focusedIndex = focusedIndex.coerceIn(0, list.lastIndex)
        if (listState.layoutInfo.visibleItemsInfo.none { it.index == focusedIndex }) listState.scrollToItem(focusedIndex)
        awaitFrame()
        try { focusTarget.requestFocus() } catch (_: IllegalStateException) {}
    }

    Column(Modifier.fillMaxSize().padding(ScreenPadding)) {
        ScreenTitle(title, if (folder.name == title) folder.parent else folder.path)
        val result = entries
        when {
            result == null -> {}
            result.isFailure -> Message("This folder can't be read. If it's on a USB drive, check that the drive is still plugged in.")
            result.getOrThrow().isEmpty() -> Message("No videos or music here.")
            else -> {
                val list = result.getOrThrow()
                LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    itemsIndexed(list, key = { _, entry -> entry.file.path }) { index, entry ->
                        val resume = remember(stateVersion, entry) {
                            if (entry.kind == EntryKind.Video || entry.kind == EntryKind.Audio) app.state.resumePoint(entry.file.absolutePath) else null
                        }
                        ListItem(
                            selected = false,
                            onClick = {
                                when (entry.kind) {
                                    EntryKind.Folder -> nav.push(Screen.Browser(entry.file.path, entry.file.name))
                                    EntryKind.Playlist -> {
                                        app.player.playLocation(entry.file.absolutePath, rememberStream = false)
                                        nav.openPlayer()
                                    }
                                    else -> {
                                        // The folder's media is the playlist, starting here.
                                        val media = list.filter { it.kind == EntryKind.Video || it.kind == EntryKind.Audio }
                                        app.player.playFiles(media.map { it.file }, media.indexOf(entry))
                                        nav.openPlayer()
                                    }
                                }
                            },
                            headlineContent = { Text(entry.file.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = resume?.let { point ->
                                { Text("Resumes at ${formatTime(point.timeMs)} of ${formatTime(point.lengthMs)}", color = Accent, fontSize = 12.sp) }
                            },
                            leadingContent = {
                                Icon(
                                    painterResource(
                                        when (entry.kind) {
                                            EntryKind.Folder -> R.drawable.ic_folder
                                            EntryKind.Video -> R.drawable.ic_movie
                                            EntryKind.Audio -> R.drawable.ic_music
                                            EntryKind.Playlist -> R.drawable.ic_playlist
                                        },
                                    ),
                                    contentDescription = null,
                                    tint = if (entry.kind == EntryKind.Folder) Accent else FgDim,
                                    modifier = Modifier.size(ListItemDefaults.IconSize),
                                )
                            },
                            modifier = Modifier
                                .then(if (index == focusedIndex) Modifier.focusRequester(focusTarget) else Modifier)
                                .onFocusChanged { if (it.isFocused) focusedIndex = index },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = FgDim, fontSize = 18.sp)
    }
}
