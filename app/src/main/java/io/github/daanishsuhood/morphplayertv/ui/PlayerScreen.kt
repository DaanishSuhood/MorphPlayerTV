package io.github.daanishsuhood.morphplayertv.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.Button
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.ListItem
import androidx.tv.material3.Text
import io.github.daanishsuhood.morphplayertv.MorphApp
import io.github.daanishsuhood.morphplayertv.R
import io.github.daanishsuhood.morphplayertv.data.formatTime
import io.github.daanishsuhood.morphplayertv.player.PlayerController
import io.github.daanishsuhood.morphplayertv.player.PlayerUi
import io.github.daanishsuhood.morphplayertv.player.Repeat
import io.github.daanishsuhood.morphplayertv.player.VideoView
import kotlinx.coroutines.Job
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class PanelPage(val title: String) {
    Main("Options"),
    Audio("Audio track"),
    Subtitles("Subtitles"),
    Speed("Playback speed"),
    Stereo("Stereo mode"),
}

private enum class FocusTarget { Catcher, Play, SeekBar, StartOver, Panel }

/** Holds the pending seek, so repeated presses add up into one jump instead of many small ones. */
private class SeekState {
    var job: Job? = null
}

/**
 * The player. With the controls hidden, the remote works the picture directly: OK pauses, left and right seek
 * (holding them seeks further each step), up and down show the controls, Menu opens the options panel. Back hides
 * the panel, then the controls, then leaves.
 */
@Composable
fun PlayerScreen(onExit: () -> Unit) {
    // Light on dark over the video, whatever the theme.
    OverVideoTheme { PlayerContent(onExit) }
}

@Composable
private fun PlayerContent(onExit: () -> Unit) {
    val app = MorphApp.instance
    val controller = app.player
    val ui by controller.ui.collectAsState()
    val stateVersion by app.state.changes.collectAsState()
    val stereoMode = stateVersion.let { app.state.stereoMode }
    val passthrough = stateVersion.let { app.state.passthrough }

    var controlsVisible by remember { mutableStateOf(false) }
    var panelPage by remember { mutableStateOf<PanelPage?>(null) }
    var focusTarget by remember { mutableStateOf(FocusTarget.Catcher) }
    var focusSerial by remember { mutableIntStateOf(0) }
    var lastInput by remember { mutableLongStateOf(0L) }
    var osd by remember { mutableStateOf<String?>(null) }
    var osdSerial by remember { mutableIntStateOf(0) }
    var seekTarget by remember { mutableStateOf<Long?>(null) }
    val seek = remember { SeekState() }
    val scope = rememberCoroutineScope()

    val catcher = remember { FocusRequester() }
    val playButton = remember { FocusRequester() }
    val seekBar = remember { FocusRequester() }
    val startOver = remember { FocusRequester() }
    val panelFocus = remember { FocusRequester() }

    fun focus(target: FocusTarget) {
        focusTarget = target
        focusSerial++
    }

    fun showOsd(text: String) {
        osd = text
        osdSerial++
    }

    fun showControls(target: FocusTarget) {
        controlsVisible = true
        lastInput = SystemClock.uptimeMillis()
        focus(target)
    }

    fun hideControls() {
        controlsVisible = false
        controller.dismissResume()
        focus(FocusTarget.Catcher)
    }

    fun openPanel(page: PanelPage) {
        panelPage = page
        focus(FocusTarget.Panel)
    }

    fun closePanel() {
        panelPage = null
        focus(if (controlsVisible) FocusTarget.Play else FocusTarget.Catcher)
    }

    fun seekBy(step: Long) {
        val now = controller.ui.value
        if (!now.seekable) {
            showOsd(if (now.hasItem && now.lengthMs <= 0) "Live: can't seek" else "Can't seek here")
            return
        }
        val length = now.lengthMs
        var target = ((seekTarget ?: now.timeMs) + step).coerceAtLeast(0)
        if (length > 0) target = target.coerceAtMost(length - 1000)
        seekTarget = target
        showOsd("${if (step > 0) "+" else "−"}${abs(step) / 1000}s    ${formatTime(target)} / ${formatTime(length)}")
        seek.job?.cancel()
        seek.job = scope.launch {
            delay(400)
            controller.seekTo(target)
            delay(700)
            seekTarget = null
        }
    }

    // The longer left or right is held, the bigger each step.
    fun stepFor(event: KeyEvent): Long {
        val repeats = event.nativeKeyEvent.repeatCount
        return when {
            repeats < 6 -> 10_000L
            repeats < 20 -> 30_000L
            else -> 60_000L
        }
    }

    // Focus moves after the frame that composes its target.
    LaunchedEffect(focusSerial) {
        awaitFrame()
        val requester = when (focusTarget) {
            FocusTarget.Catcher -> catcher
            FocusTarget.Play -> playButton
            FocusTarget.SeekBar -> if (controller.ui.value.seekable) seekBar else playButton
            FocusTarget.StartOver -> if (controller.ui.value.resumedAtMs != null) startOver else playButton
            FocusTarget.Panel -> panelFocus
        }
        try { requester.requestFocus() } catch (_: IllegalStateException) {
            try { catcher.requestFocus() } catch (_: IllegalStateException) {}
        }
    }

    LaunchedEffect(osdSerial) {
        if (osd == null) return@LaunchedEffect
        delay(1800)
        osd = null
    }

    // The controls hide 5 seconds after the last key press, while playing.
    LaunchedEffect(controlsVisible, lastInput, ui.playing, panelPage) {
        if (controlsVisible && ui.playing && panelPage == null) {
            delay(5000)
            hideControls()
        }
    }

    // Started where it was left: offer "Start over" for a moment.
    LaunchedEffect(ui.resumedAtMs) {
        if (ui.resumedAtMs != null) showControls(FocusTarget.StartOver)
    }

    // Once playback starts, make sure the remote reaches the player even if focus went astray while loading.
    LaunchedEffect(ui.playing) {
        if (ui.playing && !controlsVisible && panelPage == null) focus(FocusTarget.Catcher)
    }

    LaunchedEffect(ui.finished) {
        if (ui.finished) onExit()
    }

    DisposableEffect(Unit) {
        onDispose { controller.stop() }
    }

    BackHandler {
        when {
            panelPage != null && panelPage != PanelPage.Main -> openPanel(PanelPage.Main)
            panelPage != null -> closePanel()
            controlsVisible -> hideControls()
            else -> onExit()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                lastInput = SystemClock.uptimeMillis()
                when (event.key) {
                    Key.MediaPlayPause -> { controller.togglePause(); true }
                    Key.MediaPlay -> { if (!ui.playing) controller.togglePause(); true }
                    Key.MediaPause -> { if (ui.playing) controller.togglePause(); true }
                    Key.MediaNext, Key.ChannelUp -> { controller.next(); true }
                    Key.MediaPrevious, Key.ChannelDown -> { controller.previous(); true }
                    Key.MediaFastForward -> { seekBy(30_000); true }
                    Key.MediaRewind -> { seekBy(-30_000); true }
                    Key.Menu -> { if (panelPage == null) openPanel(PanelPage.Main) else closePanel(); true }
                    else -> false
                }
            },
    ) {
        var videoView by remember { mutableStateOf<VideoView?>(null) }
        // The video gets the picture's shape, centred, so a film keeps its black bars. Until the shape is
        // known (and for music) it fills the screen.
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AndroidView(
                factory = { context -> VideoView(context).also { videoView = it } },
                update = { it.keepScreenOn = ui.playing },
                modifier = ui.videoAspect?.let { Modifier.aspectRatio(it) } ?: Modifier.fillMaxSize(),
            )
        }
        DisposableEffect(videoView) {
            val current = videoView
            current?.let(controller::attach)
            onDispose { current?.let(controller::detach) }
        }

        // Takes the remote's keys while the controls are hidden.
        Box(
            Modifier
                .fillMaxSize()
                .focusRequester(catcher)
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (event.key) {
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            val wasPlaying = ui.playing
                            controller.togglePause()
                            if (wasPlaying) showControls(FocusTarget.Play)
                            true
                        }
                        Key.DirectionLeft -> { seekBy(-stepFor(event)); true }
                        Key.DirectionRight -> { seekBy(stepFor(event)); true }
                        Key.DirectionUp -> { showControls(FocusTarget.SeekBar); true }
                        Key.DirectionDown -> { showControls(FocusTarget.Play); true }
                        else -> false
                    }
                }
                // Only while the controls and panel are hidden, so focus can't wander onto it from them.
                .focusable(enabled = !controlsVisible && panelPage == null),
        )

        CenterInfo(ui, Modifier.align(Alignment.Center))

        osd?.let { text ->
            Text(
                text,
                color = Color.White,
                fontSize = 20.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xCC000000))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }

        if (controlsVisible) {
            ui.resumedAtMs?.let { at ->
                Text(
                    "Resumed at ${formatTime(at)}",
                    color = Color.White,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 48.dp, top = 32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xCC000000))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
            Controls(
                ui = ui,
                seekTarget = seekTarget,
                playButton = playButton,
                seekBar = seekBar,
                startOver = startOver,
                onSeek = { step -> seekBy(step) },
                onStartOver = {
                    controller.startOver()
                    showOsd("Playing from the start")
                    focus(FocusTarget.Play)
                },
                onPanel = ::openPanel,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        panelPage?.let { page ->
            OptionsPanel(
                page = page,
                ui = ui,
                stereoMode = stereoMode,
                passthrough = passthrough,
                firstItem = panelFocus,
                onPage = ::openPanel,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

@Composable
private fun CenterInfo(ui: PlayerUi, modifier: Modifier) {
    when {
        ui.error != null -> Text(
            ui.error,
            color = Color.White,
            fontSize = 20.sp,
            textAlign = TextAlign.Center,
            modifier = modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xCC000000)).padding(24.dp),
        )
        ui.loading || (ui.buffering && !ui.playing) -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Loading…", color = Color.White, fontSize = 20.sp)
            if (ui.title.isNotEmpty()) Text(ui.title, color = FgDim, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        ui.isAudio -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(painterResource(R.drawable.ic_music), null, tint = Accent, modifier = Modifier.size(96.dp))
            Spacer(Modifier.height(12.dp))
            Text(ui.title, color = Fg, fontSize = 22.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Controls(
    ui: PlayerUi,
    seekTarget: Long?,
    playButton: FocusRequester,
    seekBar: FocusRequester,
    startOver: FocusRequester,
    onSeek: (Long) -> Unit,
    onStartOver: () -> Unit,
    onPanel: (PanelPage) -> Unit,
    modifier: Modifier,
) {
    val controller = MorphApp.instance.player
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
            .padding(start = 48.dp, end = 48.dp, top = 48.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(ui.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            ui.position?.let { Text(it, color = FgDim, fontSize = 14.sp) }
        }
        val time = seekTarget ?: ui.timeMs
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(formatTime(time), color = Fg, fontSize = 14.sp)
            SeekBar(
                timeMs = time,
                lengthMs = ui.lengthMs,
                enabled = ui.seekable,
                onStep = onSeek,
                modifier = Modifier.weight(1f).focusRequester(seekBar),
            )
            Text(if (ui.lengthMs > 0) formatTime(ui.lengthMs) else "LIVE", color = if (ui.lengthMs > 0) Fg else Accent, fontSize = 14.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (ui.resumedAtMs != null) {
                Button(onClick = onStartOver, modifier = Modifier.focusRequester(startOver)) {
                    Icon(painterResource(R.drawable.ic_replay), null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Start over")
                }
            }
            PlayerButton(R.drawable.ic_previous, "Previous") { controller.previous() }
            PlayerButton(if (ui.playing) R.drawable.ic_pause else R.drawable.ic_play, if (ui.playing) "Pause" else "Play", Modifier.focusRequester(playButton)) {
                controller.togglePause()
            }
            PlayerButton(R.drawable.ic_next, "Next") { controller.next() }
            Spacer(Modifier.weight(1f))
            if (ui.rate != 1f) Text(speedLabel(ui.rate), color = Accent, fontSize = 14.sp)
            PlayerButton(R.drawable.ic_music, "Audio track") { onPanel(PanelPage.Audio) }
            PlayerButton(R.drawable.ic_subtitles, "Subtitles") { onPanel(PanelPage.Subtitles) }
            PlayerButton(R.drawable.ic_tune, "Options") { onPanel(PanelPage.Main) }
        }
    }
}

@Composable
private fun PlayerButton(icon: Int, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(painterResource(icon), contentDescription = description)
    }
}

/** The seek bar: when it has focus, left and right seek, further the longer they're held. */
@Composable
private fun SeekBar(timeMs: Long, lengthMs: Long, enabled: Boolean, onStep: (Long) -> Unit, modifier: Modifier) {
    var focused by remember { mutableStateOf(false) }
    val fraction = if (lengthMs > 0) (timeMs.toFloat() / lengthMs).coerceIn(0f, 1f) else 0f
    val accent = Accent
    val track = LocalPalette.current.track
    Canvas(
        modifier
            .height(28.dp)
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || !enabled) return@onKeyEvent false
                val repeats = event.nativeKeyEvent.repeatCount
                val step = when {
                    repeats < 6 -> 10_000L
                    repeats < 20 -> 30_000L
                    else -> 60_000L
                }
                when (event.key) {
                    Key.DirectionLeft -> { onStep(-step); true }
                    Key.DirectionRight -> { onStep(step); true }
                    else -> false
                }
            }
            .focusable(enabled),
    ) {
        val thickness = (if (focused) 8.dp else 4.dp).toPx()
        val y = (size.height - thickness) / 2
        val radius = CornerRadius(thickness / 2, thickness / 2)
        drawRoundRect(track, topLeft = Offset(0f, y), size = Size(size.width, thickness), cornerRadius = radius)
        drawRoundRect(accent, topLeft = Offset(0f, y), size = Size(size.width * fraction, thickness), cornerRadius = radius)
        if (focused) drawCircle(Color.White, radius = 9.dp.toPx(), center = Offset(size.width * fraction, size.height / 2))
    }
}

@Composable
private fun OptionsPanel(
    page: PanelPage,
    ui: PlayerUi,
    stereoMode: Int,
    passthrough: Boolean,
    firstItem: FocusRequester,
    onPage: (PanelPage) -> Unit,
    modifier: Modifier,
) {
    val controller = MorphApp.instance.player

    data class OptionRow(val title: String, val detail: String?, val selected: Boolean?, val toggle: Boolean?, val action: () -> Unit)

    val rows: List<OptionRow> = when (page) {
        PanelPage.Main -> listOf(
            OptionRow("Audio track", ui.audioTracks.firstOrNull { it.id == ui.audioTrack }?.name ?: "None", null, null) { onPage(PanelPage.Audio) },
            OptionRow("Subtitles", ui.subtitleTracks.firstOrNull { it.id == ui.subtitleTrack }?.name ?: "Off", null, null) { onPage(PanelPage.Subtitles) },
            OptionRow("Playback speed", speedLabel(ui.rate), null, null) { onPage(PanelPage.Speed) },
            OptionRow("Shuffle", null, null, ui.shuffle) { controller.toggleShuffle() },
            OptionRow(
                "Repeat",
                when (ui.repeat) {
                    Repeat.Off -> "Off"
                    Repeat.All -> "All: the playlist starts again at the end"
                    Repeat.One -> "One: this file plays again"
                },
                null,
                null,
            ) { controller.cycleRepeat() },
            OptionRow("Stereo mode", PlayerController.StereoModes.firstOrNull { it.value == stereoMode }?.name, null, null) { onPage(PanelPage.Stereo) },
            OptionRow("Audio passthrough", "For a soundbar or AV receiver", null, passthrough) { controller.setPassthrough(!passthrough) },
        )
        PanelPage.Audio -> ui.audioTracks.ifEmpty { null }?.map { track ->
            OptionRow(track.name, null, track.id == ui.audioTrack, null) { controller.selectAudioTrack(track.id) }
        } ?: listOf(OptionRow("No audio tracks", null, null, null) {})
        PanelPage.Subtitles -> ui.subtitleTracks.ifEmpty { null }?.map { track ->
            OptionRow(track.name, null, track.id == ui.subtitleTrack, null) { controller.selectSubtitleTrack(track.id) }
        } ?: listOf(OptionRow("No subtitles", "Subtitle files beside a video are found automatically", null, null) {})
        PanelPage.Speed -> PlayerController.Speeds.map { speed ->
            OptionRow(speedLabel(speed), if (speed == 1f) "Normal" else null, speed == ui.rate, null) { controller.setRate(speed) }
        }
        PanelPage.Stereo -> PlayerController.StereoModes.map { mode ->
            OptionRow(mode.name, mode.description, mode.value == stereoMode, null) { controller.setStereoMode(mode.value) }
        }
    }
    // Focus starts on the chosen option, else the first.
    val focusIndex = rows.indexOfFirst { it.selected == true }.coerceAtLeast(0)

    Column(
        modifier
            .fillMaxHeight()
            .width(420.dp)
            .background(LocalPalette.current.panel.copy(alpha = 0.95f))
            .padding(horizontal = 20.dp, vertical = 27.dp),
    ) {
        Text(page.title, color = Fg, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp, bottom = 12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            itemsIndexed(rows) { index, row ->
                ListItem(
                    selected = false,
                    onClick = row.action,
                    headlineContent = { Text(row.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = row.detail?.let { { Text(it, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
                    leadingContent = row.selected?.let { { MorphRadio(it) } },
                    trailingContent = row.toggle?.let { { MorphSwitch(it) } },
                    modifier = if (index == focusIndex) Modifier.focusRequester(firstItem) else Modifier,
                )
            }
        }
    }
}

private fun speedLabel(rate: Float): String =
    (if (rate == rate.toInt().toFloat()) rate.toInt().toString() else rate.toString()) + "×"
