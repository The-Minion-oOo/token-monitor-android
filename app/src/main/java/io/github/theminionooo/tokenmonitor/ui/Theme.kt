package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import java.util.Locale

/**
 * Desktop theme codes retain TM1's four colors; TM2 appends an independent chart color.
 */
internal data class InterfaceTheme(
    val accent: String,
    val bg: String,
    val text: String,
    val muted: String,
    val chart: String = "#73bdf5",
) {
    /** Perceived brightness above 0.6 flips the overlay and border system, as on the desktop. */
    val isLight: Boolean get() = luminance(bg) > 0.6

    val code: String get() {
        val customChart = !chart.equals("#73bdf5", ignoreCase = true)
        val colors = listOf(accent, bg, text, muted) + if (customChart) listOf(chart) else emptyList()
        return colors.joinToString("-", prefix = if (customChart) "TM2-" else "TM1-") { it.removePrefix("#").uppercase(Locale.US) }
    }

    companion object {
        val Default = InterfaceTheme(accent = "#b7ead4", bg = "#303438", text = "#eef5fb", muted = "#a3adbb")
        /** The desktop's neutral pair since v0.102. Its surfaces apply to any theme that keeps the background. */
        val Light = InterfaceTheme(accent = "#1f1e1c", bg = "#ffffff", text = "#1f1e1c", muted = "#54524e")
        val Dark = InterfaceTheme(accent = "#ecebe8", bg = "#121212", text = "#ecebe8", muted = "#a3a19f")
        val Obsidian = InterfaceTheme(accent = "#e6e8ec", bg = "#0b0c0e", text = "#eceef2", muted = "#8f949c")
        /** The first Colorful theme, dropped after v0.115.0 r1. A phone that saved it now shows [CalmDark]. */
        const val retiredColorfulCode = "TM2-B3A8FF-303438-EEF5FB-A3ADBB-4AA8FF"
        /** The layered pair: raised cards, soft light and quiet colours, by night and by day. */
        val CalmDark = InterfaceTheme(accent = "#a5e0c8", bg = "#1f2a35", text = "#eef4f8", muted = "#b9c7d4", chart = "#93d6ba")
        val CalmLight = InterfaceTheme(accent = "#1a6a53", bg = "#eef3f5", text = "#1d2833", muted = "#526070", chart = "#2f9a7b")
        val Porcelain = InterfaceTheme(accent = "#2563eb", bg = "#f6f7f9", text = "#1c1f26", muted = "#5b626d")

        val presets: Map<String, InterfaceTheme> = linkedMapOf("default" to Default, "light" to Light, "dark" to Dark, "obsidian" to Obsidian, "porcelain" to Porcelain, "calm-dark" to CalmDark, "calm-light" to CalmLight)

        /** Themes that start with coloured tool icons. */
        val coloredMarkCodes: Set<String> = setOf(CalmDark, CalmLight).map { it.code }.toSet()

        private val codePattern = Regex("^TM([12])-([0-9a-f]{6})-([0-9a-f]{6})-([0-9a-f]{6})-([0-9a-f]{6})(?:-([0-9a-f]{6}))?$", RegexOption.IGNORE_CASE)

        /** TM1 resets chart color to default; unknown versions and wrong field counts are refused. */
        fun fromCode(value: String): InterfaceTheme? {
            val match = codePattern.matchEntire(value.trim()) ?: return null
            val (version, accent, bg, text, muted, chart) = match.destructured
            if ((version == "2") != chart.isNotEmpty()) return null
            return InterfaceTheme("#${accent.lowercase(Locale.US)}", "#${bg.lowercase(Locale.US)}", "#${text.lowercase(Locale.US)}", "#${muted.lowercase(Locale.US)}",
                if (chart.isEmpty()) "#73bdf5" else "#${chart.lowercase(Locale.US)}")
        }

        /** The preset id whose colors equal [theme], or `custom`. */
        fun idOf(theme: InterfaceTheme): String = presets.entries.firstOrNull { it.value == theme }?.key ?: "custom"

        fun luminance(hex: String): Double {
            val v = hex.removePrefix("#")
            if (v.length != 6) return 0.0
            val r = v.substring(0, 2).toInt(16)
            val g = v.substring(2, 4).toInt(16)
            val b = v.substring(4, 6).toInt(16)
            return (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
        }
    }
}

/**
 * Every color the dashboard draws, resolved from an [InterfaceTheme]. Mirrors the
 * desktop stylesheet: the four theme colors drive the glass, text, and accent; the
 * overlay, line, panel, and sunken surfaces flip between light-on-dark and
 * dark-on-light; semantic colors stay fixed so their meaning survives any accent.
 */
internal data class Palette(
    val theme: InterfaceTheme,
    val isLight: Boolean,
    val shell: Color,
    val gradientTop: Color,
    val gradientBottom: Color,
    val recessed: Color,
    val sunken: Color,
    val overlay: Color,
    val line: Color,
    val strongLine: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val success: Color,
    val blue: Color,
    val chart: Color,
    val orange: Color,
    val purple: Color,
    val yellow: Color,
    val danger: Color,
    /** Warning hues for text: darker on light themes so they read at 4.5:1; the fills above stay as designed. */
    val orangeText: Color = orange,
    val yellowText: Color = yellow,
    val dangerText: Color = danger,
    /** Five-step activity ramp, index 0 is an inactive day. */
    val heat: List<Color>,
    /** Null for the flat themes. */
    val depth: Depth? = null,
) {
    companion object {
        fun from(theme: InterfaceTheme): Palette {
            if (theme == InterfaceTheme.CalmDark) return calmDark
            if (theme == InterfaceTheme.CalmLight) return calmLight
            return resolve(theme)
        }

        private fun resolve(theme: InterfaceTheme): Palette {
            val light = theme.isLight
            val shell = hex(theme.bg)
            val ink = hex(theme.text)
            // The neutral pair is flat and hue-free, so its own surfaces replace the blue-tinted ones.
            val neutral = theme.bg.lowercase(Locale.US).let { it == InterfaceTheme.Light.bg || it == InterfaceTheme.Dark.bg }
            val neutralInk = hex(if (light) InterfaceTheme.Light.text else InterfaceTheme.Dark.text)
            val overlayBase = if (neutral) neutralInk else if (light) Color(0xFF0F1218) else Color.White
            val lineBase = if (neutral) neutralInk else if (light) Color(0xFF181C24) else Color(0xFFE8EEF4)
            val blue = Color(0xFF73BDF5)
            return Palette(
                theme = theme,
                isLight = light,
                shell = shell,
                gradientTop = if (neutral) shell else if (light) lerp(shell, Color.White, 0.5f) else lerp(shell, Color(0xFF6B8AB8), 0.16f),
                gradientBottom = if (neutral) shell else if (light) lerp(shell, Color.Black, 0.05f) else lerp(shell, Color.Black, 0.45f),
                recessed = if (light) Color.White else if (neutral) Color(0xFF1E1E1E) else Color(0xFF10151E),
                sunken = if (neutral) (if (light) Color(0xFFBFBFBF) else Color(0xFF060606)) else if (light) Color(0xFFBCC4CE) else Color(0xFF04080D),
                overlay = overlayBase.copy(alpha = 0.05f),
                line = lineBase.copy(alpha = 0.138f),
                strongLine = lineBase.copy(alpha = 0.238f),
                ink = ink,
                muted = hex(theme.muted),
                accent = hex(theme.accent),
                success = if (light) Color(0xFF18794E) else Color(0xFFB7EAD4),
                blue = blue,
                // The default sky blue is too pale on white, so light themes draw charts one step stronger.
                chart = if (theme.chart.equals("#73bdf5", ignoreCase = true)) (if (light) Color(0xFF4F93D9) else blue) else hex(theme.chart),
                orange = Color(0xFFF4A073),
                purple = Color(0xFFB394F4),
                yellow = Color(0xFFF1D973),
                danger = Color(0xFFF47788),
                // Same hues, darkened on light themes (4.5:1 or better on Porcelain) where they are drawn as text.
                orangeText = if (light) Color(0xFFA03E0C) else Color(0xFFF4A073),
                yellowText = if (light) Color(0xFF705B00) else Color(0xFFF1D973),
                dangerText = if (light) Color(0xFFA82132) else Color(0xFFF47788),
                heat = if (!theme.chart.equals("#73bdf5", ignoreCase = true)) {
                    val chart = hex(theme.chart)
                    listOf(if (light) Color(0xFFE3E7EC) else lerp(shell, Color.Black, 0.35f)) +
                        (0..3).map { level -> lerp(chart, Color.White, level * 0.18f) }
                } else if (light) {
                    listOf(Color(0xFFE3E7EC), Color(0xFFA5CDF0), Color(0xFF7EB8EB), Color(0xFF569AE1), Color(0xFF2E7BD6))
                } else {
                    listOf(lerp(shell, Color.Black, 0.35f), Color(0xFF2E4645), Color(0xFF46706A), Color(0xFF6FA79B), Color(0xFFA9D9C8))
                },
            )
        }

        private val calmDark by lazy {
            val hues = listOf(0xFF93D6BA, 0xFF8DBDEC, 0xFFE8A98D, 0xFFE9CF91, 0xFFBCAEEC, 0xFFEEA2B0).map { Color(it) }
            resolve(InterfaceTheme.CalmDark).copy(
                gradientTop = Color(0xFF264A50), gradientBottom = Color(0xFF1B2631), recessed = Color(0xFF293643), sunken = Color(0xFF0B121A),
                overlay = Color.White.copy(alpha = 0.07f), line = Color.White.copy(alpha = 0.10f), strongLine = Color.White.copy(alpha = 0.17f),
                success = hues[0], blue = hues[1], purple = hues[4], orangeText = Color(0xFFFFC19C), dangerText = Color(0xFFFFB4C0),
                heat = listOf(Color(0xFF26333F), Color(0xFF3C5F60), Color(0xFF578A80), Color(0xFF75B39F), Color(0xFFA5E0C8)),
                depth = Depth(
                    glows = Color(0xFF25535A) to Color(0xFF3A3D74), cardTop = Color(0xFF364554), cardBottom = Color(0xFF2C3947),
                    edge = Color.White.copy(alpha = 0.22f), line = Color.White.copy(alpha = 0.05f), shadow = Color(0xFF03070D),
                    track = Color(0xFF18222C), thumbTop = Color(0xFFB2E8D3), thumbBottom = Color(0xFF8ACFB5), onThumb = Color(0xFF10302A),
                    hues = hues, calm = Color(0xFFD3DEE8), calmBy = 0.42f,
                ),
            )
        }

        private val calmLight by lazy {
            val hues = listOf(0xFF2F9A7B, 0xFF3F82C4, 0xFFC9694A, 0xFFA87A1C, 0xFF7763C4, 0xFFC04A63).map { Color(it) }
            resolve(InterfaceTheme.CalmLight).copy(
                gradientTop = Color(0xFFD9ECE7), gradientBottom = Color(0xFFE4EDF2), recessed = Color.White, sunken = Color(0xFFC0CED7),
                overlay = Color(0xFF28465A).copy(alpha = 0.05f), line = Color(0xFF28465A).copy(alpha = 0.12f), strongLine = Color(0xFF28465A).copy(alpha = 0.20f),
                success = Color(0xFF1F7A60), blue = hues[1], purple = hues[4], yellow = hues[3], orange = hues[2], danger = hues[5],
                heat = listOf(Color(0xFFE1E9ED), Color(0xFFBCE0D3), Color(0xFF8CCAB5), Color(0xFF55AF93), Color(0xFF2A8C6E)),
                depth = Depth(
                    glows = Color(0xFFC9E8DE) to Color(0xFFDDDBF6), cardTop = Color.White, cardBottom = Color(0xFFFAFCFD),
                    edge = Color.White, line = Color(0xFF28465A).copy(alpha = 0.10f), shadow = Color(0xFF4A6B82),
                    track = Color(0xFFDCE5EA), thumbTop = Color(0xFF29806A), thumbBottom = Color(0xFF1E6B55), onThumb = Color.White,
                    hues = hues, calm = Color(0xFF37505F), calmBy = 0.24f,
                ),
            )
        }

        private fun hex(value: String): Color {
            val v = value.removePrefix("#")
            return Color(0xFF000000.toInt() or v.toLong(16).toInt())
        }
    }
}

/**
 * The theme to draw with. A saved code (or the Default preset) is the base. With follow-system on,
 * Light and Dark, and the Calm pair, stand in for each other. Any other dark base takes Porcelain by day, and any other
 * light base takes Default at night, so whichever dark preset is chosen is the one night mode uses.
 */
internal fun resolveInterfaceTheme(themeCode: String?, followSystem: Boolean, systemDark: Boolean): InterfaceTheme {
    val base = themeCode?.let(InterfaceTheme::fromCode) ?: InterfaceTheme.Default
    if (!followSystem) return base
    return when {
        systemDark && base.isLight -> when (base) { InterfaceTheme.Light -> InterfaceTheme.Dark; InterfaceTheme.CalmLight -> InterfaceTheme.CalmDark; else -> InterfaceTheme.Default }
        !systemDark && !base.isLight -> when (base) { InterfaceTheme.Dark -> InterfaceTheme.Light; InterfaceTheme.CalmDark -> InterfaceTheme.CalmLight; else -> InterfaceTheme.Porcelain }
        else -> base
    }
}

internal val LocalPalette = staticCompositionLocalOf { Palette.from(InterfaceTheme.Default) }

/* The desktop renderer's glass, recessed-panel, line, and semantic color tokens. */
internal val Shell: Color @Composable get() = LocalPalette.current.shell
internal val Recessed: Color @Composable get() = LocalPalette.current.recessed
internal val Overlay: Color @Composable get() = LocalPalette.current.overlay
internal val Line: Color @Composable get() = LocalPalette.current.line
internal val StrongLine: Color @Composable get() = LocalPalette.current.strongLine
internal val Ink: Color @Composable get() = LocalPalette.current.ink
internal val Muted: Color @Composable get() = LocalPalette.current.muted
internal val Accent: Color @Composable get() = LocalPalette.current.accent
internal val Blue: Color @Composable get() = LocalPalette.current.blue
internal val Orange: Color @Composable get() = LocalPalette.current.orange
internal val Purple: Color @Composable get() = LocalPalette.current.purple
internal val Yellow: Color @Composable get() = LocalPalette.current.yellow
internal val Danger: Color @Composable get() = LocalPalette.current.danger
internal val OrangeText: Color @Composable get() = LocalPalette.current.orangeText
internal val YellowText: Color @Composable get() = LocalPalette.current.yellowText
internal val DangerText: Color @Composable get() = LocalPalette.current.dangerText
internal val Success: Color @Composable get() = LocalPalette.current.success

internal val LocalColorfulToolMarks = staticCompositionLocalOf { false }
internal val LocalToolIcons = staticCompositionLocalOf { true }
internal val LocalInteractionMotion = staticCompositionLocalOf { true }

/** The desktop renderer's `cubic-bezier(0.22, 1, 0.36, 1)`: a quick start that settles softly. */
internal val DesktopEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
internal fun quotaColor(used: Float): Color = when {
    used >= 0.85f -> Danger
    used >= 0.65f -> Orange
    else -> Success
}

/** [quotaColor] for text, which needs the darker light-theme warning hues. */
@Composable
internal fun quotaTextColor(used: Float): Color = when {
    used >= 0.85f -> DangerText
    used >= 0.65f -> OrangeText
    else -> Ink
}

/** Uses the vendor color when known; otherwise chooses a stable fallback accent. */
@Composable
internal fun accentFor(name: String): Color = LocalPalette.current.toolColor(name)

/**
 * One colour per tool everywhere: the vendor colour when known, otherwise a stable pick from the
 * palette keyed by the normalized name, so the app, the Usage widget and the Pages widget agree.
 */
internal fun Palette.toolColor(name: String): Color {
    val key = name.trim().lowercase(Locale.US)
    val fallback = listOf(success, blue, orange, purple, yellow)[key.hashCode().absoluteValue % 5]
    return markColor(originalToolColor(name, fallback))
}

/** A vendor colour as this theme draws it. */
internal fun Palette.markColor(color: Color): Color = depth?.soft(color) ?: color

internal fun tokenMonitorColors(palette: Palette): ColorScheme {
    val base = if (palette.isLight) lightColorScheme() else darkColorScheme()
    return base.copy(
        primary = palette.accent,
        onPrimary = if (palette.isLight) Color.White else palette.recessed,
        primaryContainer = palette.accent.copy(alpha = 0.15f),
        secondary = palette.blue,
        background = palette.shell,
        onBackground = palette.ink,
        surface = palette.shell,
        onSurface = palette.ink,
        surfaceVariant = palette.recessed,
        onSurfaceVariant = palette.muted,
        surfaceTint = palette.accent,
        surfaceDim = palette.recessed,
        surfaceBright = palette.overlay.compositeOver(palette.shell),
        surfaceContainerLowest = palette.sunken,
        surfaceContainerLow = palette.recessed,
        surfaceContainer = palette.shell,
        surfaceContainerHigh = palette.overlay.compositeOver(palette.shell),
        surfaceContainerHighest = palette.recessed,
        onPrimaryContainer = palette.ink,
        secondaryContainer = palette.recessed,
        onSecondaryContainer = palette.ink,
        outlineVariant = palette.line,
        outline = palette.strongLine,
        error = palette.danger,
    )
}

/** Desktop type sizes at [step] 0; each step adds one point to every style and two to the headline total. */
/** The widgets' bundled JetBrains Mono (Latin subset); other scripts fall back per character to the system font. */
private val JetBrainsMono = FontFamily(
    androidx.compose.ui.text.font.Font(io.github.theminionooo.tokenmonitor.R.font.jetbrains_mono_regular, androidx.compose.ui.text.font.FontWeight.Normal),
    androidx.compose.ui.text.font.Font(io.github.theminionooo.tokenmonitor.R.font.jetbrains_mono_bold, androidx.compose.ui.text.font.FontWeight.Bold),
)

internal fun tokenMonitorTypography(step: Int, font: io.github.theminionooo.tokenmonitor.data.storage.AppFont = io.github.theminionooo.tokenmonitor.data.storage.AppFont.System): Typography {
    val mono = if (font == io.github.theminionooo.tokenmonitor.data.storage.AppFont.JetBrainsMono) JetBrainsMono else FontFamily.Monospace
    return tokenMonitorTypography(step, mono)
}

private fun tokenMonitorTypography(step: Int, mono: FontFamily): Typography = Typography(
    displayMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = (42 + 2 * step).sp, lineHeight = (46 + 2 * step).sp, fontFeatureSettings = "tnum"),
    titleLarge = TextStyle(fontFamily = mono, fontSize = (20 + step).sp, lineHeight = (26 + step).sp),
    titleMedium = TextStyle(fontFamily = mono, fontSize = (16 + step).sp, lineHeight = (20 + step).sp),
    titleSmall = TextStyle(fontFamily = mono, fontSize = (13 + step).sp, lineHeight = (18 + step).sp),
    bodyLarge = TextStyle(fontFamily = mono, fontSize = (12 + step).sp, lineHeight = (17 + step).sp),
    labelLarge = TextStyle(fontFamily = mono, fontSize = (11 + step).sp, lineHeight = (16 + step).sp),
    bodyMedium = TextStyle(fontFamily = mono, fontSize = (12 + step).sp, lineHeight = (16 + step).sp),
    bodySmall = TextStyle(fontFamily = mono, fontSize = (11 + step).sp, lineHeight = (15 + step).sp),
    labelMedium = TextStyle(fontFamily = mono, fontSize = (11 + step).sp, lineHeight = (14 + step).sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = mono, fontSize = (9 + step).sp, lineHeight = (12 + step).sp),
)
