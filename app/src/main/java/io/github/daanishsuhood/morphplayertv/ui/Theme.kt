package io.github.daanishsuhood.morphplayertv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.RadioButton
import androidx.tv.material3.RadioButtonDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Switch
import androidx.tv.material3.SwitchDefaults
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import androidx.tv.material3.lightColorScheme
import io.github.daanishsuhood.morphplayertv.MorphApp
import io.github.daanishsuhood.morphplayertv.R
import io.github.daanishsuhood.morphplayertv.net.qrCode

/**
 * The colours in use. Screens read them through [Accent], [Fg] and the rest, which follow [LocalPalette]: the
 * chosen theme in the menus, and [Palette.overVideo] in the player.
 */
@Immutable
data class Palette(
    val dark: Boolean,
    val screen: Color,
    val panel: Color,
    val raised: Color,
    val raisedFocused: Color,
    val fg: Color,
    val fgDim: Color,
    /** Bold text on a focused tile: white on the dark themes, black on Light. */
    val fgStrong: Color,
    /** The empty part of progress bars, and unfocused text-box borders. */
    val track: Color,
    val accent: Color,
    val onAccent: Color,
) {
    companion object {
        fun of(theme: TvTheme, accentHex: String): Palette {
            val chosen = Themes.parse(accentHex) ?: Themes.parse(Themes.DEFAULT_ACCENT)!!
            val accent = Themes.readable(chosen, theme.screen, theme.raised)
            val ink = if (theme.dark) Color.White else Color.Black
            return Palette(
                dark = theme.dark,
                screen = rgb(theme.screen),
                panel = rgb(theme.card),
                raised = rgb(theme.raised),
                raisedFocused = if (theme.dark) ink.copy(alpha = 0x10 / 255f).compositeOver(rgb(theme.raised)) else Color.White,
                fg = rgb(theme.text),
                fgDim = rgb(theme.textDim),
                fgStrong = ink,
                track = ink.copy(alpha = if (theme.dark) 0x20 / 255f else 0x26 / 255f),
                accent = rgb(accent),
                onAccent = rgb(Themes.inkOn(accent)),
            )
        }

        /**
         * What's drawn over the video. The picture can be any colour, so it keeps to light on dark whatever the
         * theme; only the options panel's colour and the accent follow the choice, as on the desktop.
         */
        fun overVideo(theme: TvTheme, accentHex: String): Palette {
            val chosen = Themes.parse(accentHex) ?: Themes.parse(Themes.DEFAULT_ACCENT)!!
            val accent = Themes.readable(chosen, theme.stage, theme.card)
            return Palette(
                dark = true,
                screen = rgb(theme.stage),
                panel = rgb(theme.card),
                raised = rgb(theme.card),
                raisedFocused = Color.White.copy(alpha = 0x10 / 255f).compositeOver(rgb(theme.card)),
                fg = Color(0xFFE6E6E6),
                fgDim = Color(0xFF9A9A9A),
                fgStrong = Color.White,
                track = Color(0x55FFFFFF),
                accent = rgb(accent),
                onAccent = rgb(Themes.inkOn(accent)),
            )
        }

        private fun rgb(value: Int) = Color(0xFF000000.toInt() or value)
    }
}

val LocalPalette = staticCompositionLocalOf { Palette.of(Themes.theme(null), Themes.DEFAULT_ACCENT) }

val Accent: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.accent
val Fg: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.fg
val FgDim: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.fgDim
val Raised: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.raised

/** The edge of the TV picture that some TVs crop: keep text inside it. */
val ScreenPadding = PaddingValues(horizontal = 48.dp, vertical = 27.dp)

/** The app's look: the theme and accent chosen in Settings, changing at once when they change. */
@Composable
fun MorphTheme(content: @Composable () -> Unit) {
    val state = MorphApp.instance.state
    val version by state.changes.collectAsState()
    val themeId = version.let { state.theme }
    val accent = version.let { state.accent }
    val palette = remember(themeId, accent) { Palette.of(Themes.theme(themeId), accent) }
    PaletteTheme(palette) {
        Box(Modifier.fillMaxSize().background(palette.screen)) { content() }
    }
}

/** The player's look: light on dark over the video, in whatever theme. */
@Composable
fun OverVideoTheme(content: @Composable () -> Unit) {
    val state = MorphApp.instance.state
    val version by state.changes.collectAsState()
    val themeId = version.let { state.theme }
    val accent = version.let { state.accent }
    val palette = remember(themeId, accent) { Palette.overVideo(Themes.theme(themeId), accent) }
    PaletteTheme(palette, content)
}

@Composable
private fun PaletteTheme(palette: Palette, content: @Composable () -> Unit) {
    val scheme = if (palette.dark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.accent,
            background = palette.screen,
            onBackground = palette.fg,
            surface = palette.panel,
            onSurface = palette.fg,
            surfaceVariant = palette.raised,
            onSurfaceVariant = palette.fgDim,
            border = palette.accent,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.accent,
            background = palette.screen,
            onBackground = palette.fg,
            surface = palette.screen,
            onSurface = palette.fg,
            surfaceVariant = palette.raised,
            onSurfaceVariant = palette.fgDim,
            border = palette.accent,
        )
    }
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/*
 * Radio buttons and switches with the palette's colours given outright. Their default colours are cached on the
 * colour scheme, which MaterialTheme updates in place, so they would keep the old accent after a change.
 */

@Composable
fun MorphRadio(selected: Boolean) {
    val palette = LocalPalette.current
    RadioButton(
        selected = selected,
        onClick = null,
        colors = RadioButtonDefaults.colors(selectedColor = palette.accent, unselectedColor = palette.fgDim),
    )
}

@Composable
fun MorphSwitch(checked: Boolean) {
    val palette = LocalPalette.current
    Switch(
        checked = checked,
        onCheckedChange = null,
        colors = SwitchDefaults.colors(
            checkedThumbColor = palette.onAccent,
            checkedTrackColor = palette.accent,
            checkedBorderColor = palette.accent,
            uncheckedThumbColor = palette.fgDim,
            uncheckedTrackColor = palette.raised,
            uncheckedBorderColor = palette.fgDim,
        ),
    )
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null) {
    Column(Modifier.padding(bottom = 16.dp)) {
        Text(title, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = Fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (subtitle != null) Text(subtitle, fontSize = 14.sp, color = FgDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, fontSize = 18.sp, fontWeight = FontWeight.Medium, color = FgDim, modifier = Modifier.padding(bottom = 10.dp))
}

/** Room beside a row of tiles for a focused one, which grows by 6% and has an outline. */
private val TileOverflow = 12.dp

/**
 * A scrolling row of [Tile]s. A lazy row clips what's drawn outside it along the row, which cut the sides off a
 * focused tile, so this one is wider than its slot by [TileOverflow] each side, with the tiles still lined up
 * under the section title.
 */
@Composable
fun TileRow(content: LazyListScope.() -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(horizontal = TileOverflow),
        modifier = Modifier.layout { measurable, constraints ->
            val extra = TileOverflow.roundToPx()
            val wider = if (constraints.hasBoundedWidth) constraints.copy(maxWidth = constraints.maxWidth + 2 * extra) else constraints
            val placeable = measurable.measure(wider)
            layout((placeable.width - 2 * extra).coerceAtLeast(0), placeable.height) { placeable.place(-extra, 0) }
        },
        content = content,
    )
}

/** A card on the home screen: an icon, a title and a line under it, with an optional progress bar. */
@Composable
fun Tile(
    icon: Int,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    progress: Float? = null,
    width: Int = 220,
) {
    val palette = LocalPalette.current
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.width(width.dp).height(118.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = palette.raised,
            contentColor = palette.fg,
            focusedContainerColor = palette.raisedFocused,
            focusedContentColor = palette.fgStrong,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(BorderStroke(2.dp, Accent), shape = RoundedCornerShape(12.dp)),
        ),
    ) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(painterResource(icon), contentDescription = null, tint = Accent, modifier = Modifier.size(28.dp))
            Column {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) {
                    Text(subtitle, fontSize = 12.sp, color = FgDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (progress != null) {
                    Spacer(Modifier.height(6.dp))
                    ProgressLine(progress)
                }
            }
        }
    }
}

@Composable
fun ProgressLine(fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(LocalPalette.current.track)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(3.dp).background(Accent))
    }
}

/** The address of the "send a link" page, with a QR code for a phone to scan. */
@Composable
fun LinkPanel(modifier: Modifier = Modifier) {
    val address by MorphApp.instance.links.address.collectAsState()
    Row(
        modifier.clip(RoundedCornerShape(12.dp)).background(Raised).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val current = address
        if (current == null) {
            Icon(painterResource(R.drawable.ic_link), contentDescription = null, tint = FgDim, modifier = Modifier.size(32.dp))
            Text("Connect the box to your network to send links from your phone.", fontSize = 14.sp, color = FgDim)
        } else {
            val qr = remember(current) { qrCode(current, 256) }
            Image(qr, contentDescription = "QR code for $current", modifier = Modifier.size(110.dp).clip(RoundedCornerShape(6.dp)))
            Column {
                Text("Send a link from your phone", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Fg)
                Text(current, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Accent)
                Text("Scan the code or open this address on a phone or PC on the same network, and paste a stream link.", fontSize = 13.sp, color = FgDim)
            }
        }
    }
}
