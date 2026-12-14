package io.github.daanishsuhood.morphplayertv.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import io.github.daanishsuhood.morphplayertv.data.Notices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * MorphPlayerTV's MIT licence and the third-party notices (LibVLC's LGPL among them), from the copies bundled in
 * the APK. Nothing on it can take focus, so the list itself does, and Up and Down move it most of a screen at a time.
 */
@Composable
fun LicencesScreen() {
    val context = LocalContext.current
    val blocks by produceState(emptyList<Notices.Block>()) {
        value = withContext(Dispatchers.IO) { Notices.load(context) }
    }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        awaitFrame()
        try { focus.requestFocus() } catch (_: IllegalStateException) {}
    }

    Column(Modifier.fillMaxSize().padding(ScreenPadding)) {
        ScreenTitle("Open-source licences", "Up and Down scroll · Back returns to Settings")
        LazyColumn(
            state = list,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focus)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val page = list.layoutInfo.viewportSize.height * 0.8f
                    val distance = when (event.key) {
                        Key.DirectionDown -> page
                        Key.DirectionUp -> -page
                        else -> return@onPreviewKeyEvent false
                    }
                    // A held button repeats faster than the animation runs; each new one would cut the last short.
                    val held = event.nativeKeyEvent.repeatCount > 0
                    scope.launch { if (held) list.scrollBy(distance) else list.animateScrollBy(distance) }
                    true
                }
                .focusable(),
        ) {
            items(blocks) { block ->
                when (block) {
                    is Notices.Block.Heading ->
                        Text(block.text, color = Fg, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
                    is Notices.Block.Paragraph ->
                        Text(block.text, color = Fg, fontSize = 15.sp, lineHeight = 22.sp)
                    is Notices.Block.Preformatted ->
                        Text(block.text, color = Fg, fontSize = 13.sp, lineHeight = 19.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}
