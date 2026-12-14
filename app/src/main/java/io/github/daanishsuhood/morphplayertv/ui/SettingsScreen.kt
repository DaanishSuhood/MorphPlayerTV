package io.github.daanishsuhood.morphplayertv.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.Text
import io.github.daanishsuhood.morphplayertv.MorphApp
import io.github.daanishsuhood.morphplayertv.Navigator
import io.github.daanishsuhood.morphplayertv.R
import io.github.daanishsuhood.morphplayertv.Screen
import io.github.daanishsuhood.morphplayertv.data.Storage
import io.github.daanishsuhood.morphplayertv.data.StorageAccess
import io.github.daanishsuhood.morphplayertv.net.Updates
import io.github.daanishsuhood.morphplayertv.player.PlayerController
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(nav: Navigator) {
    val context = LocalContext.current
    val app = MorphApp.instance
    val state = app.state
    val scope = rememberCoroutineScope()
    val stateVersion by state.changes.collectAsState()
    val update by Updates.available.collectAsState()
    val status by Updates.status.collectAsState()
    var access by remember { mutableStateOf(Storage.access(context)) }
    var showStereo by remember { mutableStateOf(false) }
    var showThemes by remember { mutableStateOf(false) }
    var showAccents by remember { mutableStateOf(false) }
    val linkAddress by app.links.address.collectAsState()
    var showAdb by remember { mutableStateOf(false) }
    val askForMedia = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        access = Storage.access(context)
    }
    LifecycleResumeEffect(Unit) {
        access = Storage.access(context)
        onPauseOrDispose {}
    }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        awaitFrame()
        try { first.requestFocus() } catch (_: IllegalStateException) {}
    }
    // Read here, against stateVersion, so the rows below redraw when a setting changes.
    val passthrough = stateVersion.let { state.passthrough }
    val stereoMode = stateVersion.let { state.stereoMode }
    val hardwareDecoding = stateVersion.let { state.hardwareDecoding }
    val checkForUpdates = stateVersion.let { state.checkForUpdates }
    val themeId = stateVersion.let { state.theme }
    val accent = stateVersion.let { state.accent }
    val accentName = Themes.accentName(accent)

    Column(Modifier.fillMaxSize().padding(ScreenPadding)) {
        ScreenTitle("Settings")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item {
                SettingRow(
                    title = "USB access",
                    detail = when (access) {
                        StorageAccess.Full -> "All files: videos, music and subtitle files"
                        StorageAccess.MediaOnly -> "Videos and music only: subtitle files beside your videos are hidden. Choose to allow All files access."
                        StorageAccess.None -> "None yet. Choose to allow access to your drives."
                    },
                    icon = R.drawable.ic_drive,
                    modifier = Modifier.focusRequester(first),
                    onClick = {
                        when (access) {
                            StorageAccess.None -> askForMedia.launch(Storage.mediaPermissions)
                            StorageAccess.MediaOnly -> {
                                val intent = Storage.allFilesAccessIntent(context)
                                if (intent != null) context.startActivity(intent) else showAdb = true
                            }
                            StorageAccess.Full -> {}
                        }
                    },
                )
            }
            if (showAdb && access == StorageAccess.MediaOnly) {
                item {
                    Text(
                        "This box has no screen for All files access. From a PC with adb connected to the box, run:\n" +
                            Storage.adbGrantCommand(context),
                        color = Accent,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            item {
                SettingRow(
                    title = "Audio passthrough",
                    detail = "Sends Dolby and DTS sound untouched over HDMI, for a soundbar or AV receiver to decode. Leave off for the TV's own speakers.",
                    icon = R.drawable.ic_music,
                    checked = passthrough,
                    onClick = { app.player.setPassthrough(!passthrough) },
                )
            }
            item {
                SettingRow(
                    title = "Stereo mode",
                    detail = PlayerController.StereoModes.firstOrNull { it.value == stereoMode }?.name ?: "Original",
                    icon = R.drawable.ic_tune,
                    onClick = { showStereo = !showStereo },
                )
            }
            if (showStereo) {
                items(PlayerController.StereoModes, key = { "stereo${it.value}" }) { mode ->
                    ListItem(
                        selected = false,
                        onClick = { app.player.setStereoMode(mode.value) },
                        headlineContent = { Text(mode.name) },
                        supportingContent = mode.description?.let { { Text(it, fontSize = 12.sp) } },
                        leadingContent = { MorphRadio(stereoMode == mode.value) },
                        modifier = Modifier.padding(start = 32.dp),
                    )
                }
            }
            item {
                SettingRow(
                    title = "Hardware decoding",
                    detail = "Decodes video on the box's video chip, which handles 4K and HEVC smoothly. Turn off only if a video shows a green or broken picture.",
                    icon = R.drawable.ic_movie,
                    checked = hardwareDecoding,
                    onClick = { app.player.setHardwareDecoding(!hardwareDecoding) },
                )
            }

            item {
                SettingRow(
                    title = "Theme",
                    detail = Themes.theme(themeId).name,
                    icon = R.drawable.ic_palette,
                    onClick = { showThemes = !showThemes },
                )
            }
            if (showThemes) {
                items(Themes.All, key = { "theme${it.id}" }) { theme ->
                    ListItem(
                        selected = false,
                        onClick = {
                            state.theme = theme.id
                            state.save()
                        },
                        headlineContent = { Text(theme.name) },
                        supportingContent = if (theme.id == "light") {
                            { Text("The player stays dark, so the picture is framed in black", fontSize = 12.sp) }
                        } else null,
                        leadingContent = { MorphRadio(themeId == theme.id) },
                        trailingContent = { Swatch(Color(0xFF000000.toInt() or theme.raised), Color(0xFF000000.toInt() or theme.screen)) },
                        modifier = Modifier.padding(start = 32.dp),
                    )
                }
            }
            item {
                SettingRow(
                    title = "Accent colour",
                    detail = (accentName ?: "Custom ($accent)") +
                        ": the seek bar, progress bars, icons and the focused tile's outline",
                    icon = R.drawable.ic_palette,
                    onClick = { showAccents = !showAccents },
                )
            }
            if (showAccents) {
                items(Themes.Accents, key = { "accent${it.second}" }) { (name, hex) ->
                    ListItem(
                        selected = false,
                        onClick = {
                            state.accent = hex
                            state.save()
                        },
                        headlineContent = { Text(name) },
                        leadingContent = { MorphRadio(accent.equals(hex, ignoreCase = true)) },
                        trailingContent = { Swatch(Color(0xFF000000.toInt() or Themes.parse(hex)!!)) },
                        modifier = Modifier.padding(start = 32.dp),
                    )
                }
                item(key = "accentCustom") {
                    ListItem(
                        selected = false,
                        onClick = {},
                        headlineContent = { Text(if (accentName == null) "Custom ($accent)" else "Custom…") },
                        supportingContent = {
                            Text(
                                linkAddress?.let { "Pick any colour on a phone or PC: open $it" }
                                    ?: "Pick any colour on a phone or PC, from the page at the address on the home screen. Connect the box to your network first.",
                                fontSize = 12.sp,
                            )
                        },
                        leadingContent = { MorphRadio(accentName == null) },
                        trailingContent = if (accentName == null) {
                            { Swatch(Color(0xFF000000.toInt() or (Themes.parse(accent) ?: 0))) }
                        } else null,
                        modifier = Modifier.padding(start = 32.dp),
                    )
                }
            }

            item {
                SettingRow(
                    title = "Check for updates automatically",
                    detail = "Once a day, asks GitHub whether a newer MorphPlayerTV is out.",
                    icon = R.drawable.ic_update,
                    checked = checkForUpdates,
                    onClick = {
                        state.checkForUpdates = !checkForUpdates
                        state.save()
                    },
                )
            }
            item {
                val release = update
                SettingRow(
                    title = if (release != null) "Update to MorphPlayerTV ${release.version}" else "Check for updates",
                    detail = when (val s = status) {
                        Updates.Status.Checking -> "Checking…"
                        Updates.Status.CheckFailed -> "Couldn't reach GitHub. Check the box's network connection."
                        Updates.Status.UpToDate -> "You have the latest version, ${Updates.currentVersion}."
                        is Updates.Status.Downloading -> "Downloading… ${s.percent}%"
                        is Updates.Status.Failed -> s.message
                        is Updates.Status.NeedsInstallPermission ->
                            if (s.manual) "Allow MorphPlayerTV to install apps (Settings → Apps → Security & restrictions → Unknown sources), then choose this again."
                            else "Allow MorphPlayerTV to install apps, then choose this again."
                        Updates.Status.Idle ->
                            if (release != null) "You have ${Updates.currentVersion}. Downloads the new version and installs it; your positions and settings are kept."
                            else "You have ${Updates.currentVersion}."
                    },
                    icon = R.drawable.ic_update,
                    onClick = {
                        if (release != null) Updates.downloadAndInstall(context, app.scope)
                        else scope.launch { Updates.check(state) }
                    },
                )
            }

            item {
                SettingRow(
                    title = "About MorphPlayerTV ${Updates.currentVersion}",
                    detail = "MIT licence · github.com/DaanishSuhood/MorphPlayerTV. Uses LibVLC (LGPL 2.1), ZXing, AndroidX and Kotlin (Apache 2.0).",
                    icon = R.drawable.ic_play,
                    onClick = {},
                )
            }
            item {
                SettingRow(
                    title = "Open-source licences",
                    detail = "MorphPlayerTV's MIT licence, and the licences of LibVLC and the other libraries it uses",
                    icon = R.drawable.ic_play,
                    onClick = { nav.push(Screen.Licences) },
                )
            }
        }
    }
}

/** A round sample of a colour; with [inner], a ring of [color] around it, for a theme's tiles on its background. */
@Composable
private fun Swatch(color: Color, inner: Color? = null) {
    Box(
        Modifier.size(24.dp).clip(CircleShape).background(color).border(1.dp, Color(0x40808080), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (inner != null) Box(Modifier.size(12.dp).clip(CircleShape).background(inner))
    }
}

@Composable
private fun SettingRow(
    title: String,
    detail: String,
    icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    checked: Boolean? = null,
) {
    ListItem(
        selected = false,
        onClick = onClick,
        headlineContent = { Text(title) },
        supportingContent = { Text(detail, fontSize = 12.sp) },
        leadingContent = { Icon(painterResource(icon), null, tint = Accent, modifier = Modifier.size(ListItemDefaults.IconSize)) },
        trailingContent = checked?.let { { MorphSwitch(it) } },
        modifier = modifier,
    )
}
