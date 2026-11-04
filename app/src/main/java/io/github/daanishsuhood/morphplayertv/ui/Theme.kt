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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import io.github.daanishsuhood.morphplayertv.MorphApp
import io.github.daanishsuhood.morphplayertv.R
import io.github.daanishsuhood.morphplayertv.net.qrCode

// Desktop MorphPlayer's colours.
val Accent = Color(0xFFFF8800)
val Fg = Color(0xFFE6E6E6)
val FgDim = Color(0xFF9A9A9A)
val Panel = Color(0xFF1C1C1C)
val Background = Color(0xFF101010)
val Raised = Color(0xFF262626)

/** The edge of the TV picture that some TVs crop: keep text inside it. */
val ScreenPadding = PaddingValues(horizontal = 48.dp, vertical = 27.dp)

@Composable
fun MorphTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            onPrimary = Color.Black,
            secondary = Accent,
            background = Background,
            onBackground = Fg,
            surface = Panel,
            onSurface = Fg,
            surfaceVariant = Raised,
            onSurfaceVariant = FgDim,
            border = Accent,
        ),
    ) {
        Box(Modifier.fillMaxSize().background(Background)) { content() }
    }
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
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.width(width.dp).height(118.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Raised,
            contentColor = Fg,
            focusedContainerColor = Color(0xFF333333),
            focusedContentColor = Color.White,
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
    Box(modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF444444))) {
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
