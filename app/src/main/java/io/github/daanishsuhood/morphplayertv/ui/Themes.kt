package io.github.daanishsuhood.morphplayertv.ui

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * One look for the screens around the video. Colours are 0xRRGGBB. [stage], [card], [text] and [textDim] are
 * desktop MorphPlayer's (Themes.cs); [screen] and [raised] are the TV's own, for its full-screen menus, which the
 * desktop doesn't have.
 *
 * @param stage the video area while there's no picture.
 * @param card the options panel over the video.
 * @param screen the background of the home, browser, streams and settings screens.
 * @param raised tiles and the boxes on those screens.
 */
data class TvTheme(
    val id: String,
    val name: String,
    val dark: Boolean,
    val stage: Int,
    val card: Int,
    val screen: Int,
    val raised: Int,
    val text: Int,
    val textDim: Int,
)

/** The themes and accent colours on offer, as in desktop MorphPlayer 1.2. Keep the two lists in step. */
object Themes {
    const val DEFAULT_THEME = "dark"
    const val DEFAULT_ACCENT = "#FF8800"

    val All = listOf(
        TvTheme("dark", "Dark", true, 0x000000, 0x181818, 0x101010, 0x262626, 0xE6E6E6, 0x9A9A9A),
        TvTheme("black", "Black", true, 0x000000, 0x0E0E0E, 0x000000, 0x171717, 0xE0E0E0, 0x8C8C8C),
        TvTheme("midnight", "Midnight", true, 0x060A14, 0x101828, 0x0A1020, 0x1A2540, 0xE2E8F4, 0x8B98B8),
        TvTheme("forest", "Forest", true, 0x050C08, 0x101C15, 0x09130D, 0x1A2B20, 0xE2EDE5, 0x8AA394),
        TvTheme("plum", "Plum", true, 0x0C0610, 0x1B1023, 0x130B19, 0x291A35, 0xEDE4F2, 0xA391B0),
        // The video and its options panel stay dark, as a cinema screen does; the light surfaces are the menus.
        TvTheme("light", "Light", false, 0x000000, 0x181818, 0xF3F3F3, 0xFFFFFF, 0x1A1A1A, 0x5C5C5C),
    )

    /** The accent colours offered by name. Any other colour can be set from the phone page. */
    val Accents = listOf(
        "Orange" to DEFAULT_ACCENT, "Red" to "#E5484D", "Pink" to "#E8508F", "Purple" to "#9B6CF0",
        "Blue" to "#3B9DFF", "Teal" to "#1DB8A6", "Green" to "#3FBF5F", "Gold" to "#E6B422",
    )

    // An accent has to stand out from what it's drawn on: 3:1 is the WCAG minimum for controls and large text.
    private const val MIN_ACCENT_CONTRAST = 3.0

    /** The theme for an id; anything unrecognised, such as a theme a newer version saved, is the default. */
    fun theme(id: String?): TvTheme = All.firstOrNull { it.id == id } ?: All[0]

    /** The accent's name, or null for a custom colour. */
    fun accentName(hex: String): String? = Accents.firstOrNull { it.second.equals(hex, ignoreCase = true) }?.first

    /** "#RRGGBB" as 0xRRGGBB, or null if it isn't one. */
    fun parse(hex: String?): Int? {
        if (hex == null || hex.length != 7 || hex[0] != '#') return null
        return hex.substring(1).toIntOrNull(16)
    }

    fun toHex(rgb: Int): String = "#%06X".format(rgb and 0xFFFFFF)

    /** A saved accent tidied to "#RRGGBB", or the default if it isn't a colour. */
    fun normalizeAccent(hex: String?): String = parse(hex)?.let(::toHex) ?: DEFAULT_ACCENT

    /**
     * The accent, moved toward white or black only as far as it takes to stand out from every background given.
     * Most pairs come back unchanged; it catches the likes of navy on black, or gold on the light theme.
     */
    fun readable(accent: Int, vararg backgrounds: Int): Int {
        val toward = if (luminance(backgrounds[0]) < 0.5) 0xFFFFFF else 0x000000
        var color = accent
        var step = 1
        while (step <= 20 && backgrounds.any { contrast(color, it) < MIN_ACCENT_CONTRAST }) {
            color = mix(accent, toward, step / 20.0)
            step++
        }
        return color
    }

    /** Black or white, whichever reads better on the colour. */
    fun inkOn(color: Int): Int = if (contrast(color, 0x000000) >= contrast(color, 0xFFFFFF)) 0x000000 else 0xFFFFFF

    /** WCAG contrast ratio, from 1 (the same) to 21 (black on white). */
    fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    /** WCAG relative luminance, from 0 (black) to 1 (white). */
    fun luminance(rgb: Int): Double {
        fun linear(channel: Int): Double {
            val s = channel / 255.0
            return if (s <= 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(rgb shr 16 and 0xFF) + 0.7152 * linear(rgb shr 8 and 0xFF) + 0.0722 * linear(rgb and 0xFF)
    }

    private fun mix(from: Int, to: Int, t: Double): Int {
        fun channel(shift: Int): Int {
            val a = from shr shift and 0xFF
            val b = to shr shift and 0xFF
            return (a + (b - a) * t).roundToInt() shl shift
        }
        return channel(16) or channel(8) or channel(0)
    }
}
