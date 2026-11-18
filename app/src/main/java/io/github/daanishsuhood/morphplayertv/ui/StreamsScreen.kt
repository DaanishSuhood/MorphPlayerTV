package io.github.daanishsuhood.morphplayertv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.Text
import io.github.daanishsuhood.morphplayertv.MorphApp
import io.github.daanishsuhood.morphplayertv.Navigator
import io.github.daanishsuhood.morphplayertv.R
import io.github.daanishsuhood.morphplayertv.net.LinkServer
import kotlinx.coroutines.android.awaitFrame

@Composable
fun StreamsScreen(nav: Navigator) {
    val app = MorphApp.instance
    var address by rememberSaveable { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    var fieldFocused by remember { mutableStateOf(false) }
    val stateVersion by app.state.changes.collectAsState()
    val streams = remember(stateVersion) { app.state.streams() }
    val field = remember { FocusRequester() }

    fun play(url: String) {
        val trimmed = url.trim()
        if (!LinkServer.isStreamAddress(trimmed)) {
            problem = "That doesn't look like a stream address. It should start with http://, https://, rtsp:// or similar."
            return
        }
        problem = null
        app.player.playLocation(trimmed, rememberStream = true)
        nav.openPlayer()
    }

    LaunchedEffect(Unit) {
        awaitFrame()
        try { field.requestFocus() } catch (_: IllegalStateException) {}
    }

    Row(Modifier.fillMaxSize().padding(ScreenPadding), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        Column(Modifier.weight(1f)) {
            ScreenTitle("Open a stream", "HLS (.m3u8), M3U or PLS playlists, web video and audio files, rtsp:// cameras")
            BasicTextField(
                value = address,
                onValueChange = { address = it },
                singleLine = true,
                textStyle = TextStyle(color = Fg, fontSize = 18.sp),
                cursorBrush = SolidColor(Accent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onGo = { play(address) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(field)
                    .onFocusChanged { fieldFocused = it.isFocused },
                decorationBox = { inner ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .border(BorderStroke(2.dp, if (fieldFocused) Accent else LocalPalette.current.track), RoundedCornerShape(10.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        if (address.isEmpty()) Text("https://…   (press OK to type)", color = FgDim, fontSize = 18.sp)
                        inner()
                    }
                },
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = { play(address) }) { Text("Play") }
            problem?.let { Text(it, color = Accent, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp)) }

            if (streams.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                SectionTitle("Recent  ·  hold OK on one to remove it")
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(streams, key = { it.url }) { stream ->
                        ListItem(
                            selected = false,
                            onClick = { play(stream.url) },
                            onLongClick = { app.state.removeStream(stream.url); app.state.save() },
                            headlineContent = { Text(stream.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(stream.url, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp) },
                            leadingContent = {
                                Icon(painterResource(R.drawable.ic_link), null, tint = FgDim, modifier = Modifier.size(ListItemDefaults.IconSize))
                            },
                        )
                    }
                }
            }
        }
        LinkPanel(Modifier.weight(0.8f))
    }
}
