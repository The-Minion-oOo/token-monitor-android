package io.github.theminionooo.tokenmonitor.ui

import androidx.compose.ui.unit.dp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import io.github.theminionooo.tokenmonitor.R
import java.util.Locale

/** A tool or quota provider's own mark. Without a [color] the desktop draws it in ink, so the caller's accent stays. */
private class ToolMark(val asset: Int, val color: Long? = null)

/** Marks the desktop keys by exact id. Everything else resolves through its vendor in [vendorOf]. */
private val toolMarks = mapOf(
    "hermes" to ToolMark(R.drawable.upstream_logo_hermes, 0xFFD4AF37),
    "openclaw" to ToolMark(R.drawable.upstream_logo_openclaw, 0xFFFF4D4D),
    "antigravity" to ToolMark(R.drawable.upstream_logo_antigravity, 0xFF4285F4),
    "amp" to ToolMark(R.drawable.upstream_logo_amp, 0xFFF34E3F),
    "droid" to ToolMark(R.drawable.upstream_logo_droid),
    "factory" to ToolMark(R.drawable.upstream_logo_droid),
    "copilot" to ToolMark(R.drawable.upstream_logo_copilot),
    // The status page of Copilot is GitHub's.
    "github" to ToolMark(R.drawable.upstream_logo_copilot),
    "pi" to ToolMark(R.drawable.upstream_logo_pi),
    "omp" to ToolMark(R.drawable.upstream_logo_omp, 0xFFED4ABF),
    "senpi" to ToolMark(R.drawable.upstream_logo_senpi, 0xFF00D4FF),
    "kilo" to ToolMark(R.drawable.upstream_logo_kilo, 0xFFF8F676),
    "kilocode" to ToolMark(R.drawable.upstream_logo_kilo, 0xFFF8F676),
    "commandcode" to ToolMark(R.drawable.upstream_logo_commandcode, 0xFF8C4EDD),
    "zcode" to ToolMark(R.drawable.upstream_logo_zai),
    "zaiteam" to ToolMark(R.drawable.upstream_logo_zai),
    "kiro" to ToolMark(R.drawable.upstream_logo_kiro, 0xFF9046FF),
    "codebuddy" to ToolMark(R.drawable.upstream_logo_codebuddy, 0xFF6C4DFF),
    "workbuddy" to ToolMark(R.drawable.upstream_logo_codebuddy, 0xFF0DC8A5),
    "proma" to ToolMark(R.drawable.upstream_logo_proma),
    "catpaw" to ToolMark(R.drawable.upstream_logo_catpaw, 0xFF00FFA2),
    "qoder" to ToolMark(R.drawable.upstream_logo_qoder, 0xFF2ADB5C),
    "qodercn" to ToolMark(R.drawable.upstream_logo_qoder, 0xFF2ADB5C),
    "reasonix" to ToolMark(R.drawable.upstream_logo_reasonix, 0xFF4D6BFE),
    "dsh" to ToolMark(R.drawable.upstream_logo_dsh, 0xFF4D6BFE),
    "cherrystudio" to ToolMark(R.drawable.upstream_logo_cherrystudio, 0xFFEA5E5D),
    "lmstudio" to ToolMark(R.drawable.upstream_logo_lmstudio, 0xFF6C5CE7),
    "unsloth" to ToolMark(R.drawable.upstream_logo_unsloth, 0xFF40B85A),
    "prime-agent" to ToolMark(R.drawable.upstream_logo_prime_agent),
    "jcode" to ToolMark(R.drawable.upstream_logo_jcode),
    "raven" to ToolMark(R.drawable.upstream_logo_raven, 0xFFD99400),
    "augment" to ToolMark(R.drawable.upstream_logo_augment, 0xFF1AA049),
    "typesafe" to ToolMark(R.drawable.upstream_logo_typesafe),
    "volcengine" to ToolMark(R.drawable.upstream_logo_volcengine, 0xFF006EFF),
    "trae" to ToolMark(R.drawable.upstream_logo_trae, 0xFF32F08C),
    "alibaba" to ToolMark(R.drawable.upstream_logo_alibaba, 0xFF615CED),
    "opendesign" to ToolMark(R.drawable.upstream_logo_opendesign),
    "vercel" to ToolMark(R.drawable.upstream_logo_vercel),
    "thirdparty" to ToolMark(R.drawable.upstream_logo_thirdparty, 0xFF8090A6),
)

private fun toolMark(name: String): ToolMark? = toolMarks[name.trim().lowercase(Locale.US)]

private val modelVendorRules = listOf(
    Regex("^(cursor-)?auto$") to "cursor",
    Regex("(?:^|/)ernie(?:[-_.:\\s][^/]*)?$") to "ernie",
    Regex("inkling|thinking[ -]?machines") to "thinkingmachines",
    Regex("claude|anthropic|sonnet|opus|haiku") to "claude",
    Regex("gpt|openai|codex|^o[134](?:-|$)|o[134]-(mini|pro|preview)|chatgpt") to "openai",
    Regex("gemini|gemma|google|antigravity") to "gemini",
    Regex("grok|xai") to "xai",
    Regex("deepseek") to "deepseek",
    Regex("llama|meta|(?:^|[^a-z0-9])muse-(?:spark|wonder|glimmer|image|voice)(?:-|$)") to "meta",
    Regex("mistral|mixtral|codestral") to "mistral",
    Regex("qwen|qwq|qvq|qmodel") to "qwen",
    Regex("nemotron|nvidia") to "nvidia",
    Regex("longcat") to "longcat",
    Regex("stepfun|step-") to "stepfun",
    Regex("kimi|moonshot|k2d6-agent|k3-agent|(?:^|[^a-z0-9])k[23](?:[^a-z0-9]|$)") to "kimi",
    Regex("chatglm|\\bglm-|\\bzai\\b|z\\.ai|zhipu") to "zai",
    Regex("cohere|command-r") to "cohere",
    Regex("mimo|xiaomi") to "xiaomi",
    Regex("^cline$") to "cline",
    Regex("^swe[-_]|devin|cognition") to "devin",
    Regex("minimax|\\babab") to "minimax",
    Regex("doubao|\\bseed(?:-|$)") to "doubao",
    Regex("hy\\d|hunyuan") to "hunyuan",
    Regex("^big-pickle$") to "opencode",
)

/** Returns the desktop vendor family represented by a tool or model name. */
internal fun vendorOf(name: String): String? {
    val key = name.trim().lowercase(Locale.US)
    if (key.isEmpty()) return null
    if (key == "cursor") return "cursor"
    if (key == "fx") return "fx"
    // "llama" below would otherwise claim it for Meta.
    if (key == "ollama") return "ollama"
    if (key == "goose" || key == "notion") return key
    if (key == "manus") return "manus"
    if (key == "hark") return "hark"
    if (key == "mcode") return "minimax"
    if (key in setOf("muse", "muse code", "muse-code", "muse-web")) return "meta"
    if (key == "openrouter" || key.startsWith("openrouter/")) return "openrouter"
    if (key == "zed" || key.startsWith("zed-")) return "zed"
    if (key == "opencode" || key == "opencodereview" || key == "junie") return key
    if (key == "senpi" || key == "omo native") return "senpi"
    return modelVendorRules.firstOrNull { (pattern, _) -> pattern.containsMatchIn(key) }?.second
}

internal fun originalToolColor(name: String, fallback: Color): Color = toolMark(name)?.let { it.color?.let(::Color) ?: fallback } ?: when (vendorOf(name)) {
    "openai" -> Color(0xFF49A3B0)
    "claude" -> Color(0xFFCC7C5E)
    "gemini" -> Color(0xFF4285F4)
    "xai" -> fallback
    "deepseek" -> Color(0xFF4D6BFE)
    "meta" -> if (name.trim().lowercase(Locale.US) in setOf("muse", "muse code", "muse-code", "muse-web")) Color(0xFF0866FF) else Color(0xFF1D65C1)
    "mistral" -> Color(0xFFFA520F)
    "qwen" -> Color(0xFF615CED)
    "kimi", "zai", "opencode" -> fallback
    "cohere" -> Color(0xFF39594D)
    "xiaomi" -> Color(0xFFFF6700)
    "cline" -> Color(0xFF9D4EDD)
    "devin" -> fallback
    "minimax" -> Color(0xFFF23F5D)
    "doubao" -> Color(0xFF1E37FC)
    "hunyuan" -> Color(0xFF0053E0)
    "nvidia" -> Color(0xFF74B71B)
    "longcat" -> Color(0xFF29E154)
    "stepfun" -> fallback
    "ollama" -> Color(0xFF888888)
    "junie" -> Color(0xFF47E054)
    "opencodereview" -> Color(0xFF2BDE5E)
    "openrouter" -> Color(0xFF6566F1)
    "zed" -> Color(0xFF4173E7)
    "ernie" -> Color(0xFF167ADF)
    else -> fallback
}

/** Gemini CLI has its own mark. Gemini app quotas ([limitProvider]) and Gemini models keep Google's. */
internal fun upstreamToolAsset(name: String, limitProvider: Boolean = false): Int? = toolMark(name)?.asset ?: when (vendorOf(name)) {
    "openai" -> R.drawable.upstream_logo_codex
    "claude" -> R.drawable.upstream_logo_claude
    "cursor" -> R.drawable.upstream_logo_cursor
    "deepseek" -> R.drawable.upstream_logo_deepseek
    "gemini" -> if (!limitProvider && name.trim().equals("gemini", ignoreCase = true)) R.drawable.upstream_logo_gemini_cli
        else R.drawable.upstream_logo_gemini
    "xai" -> R.drawable.upstream_logo_xai
    "meta" -> R.drawable.upstream_logo_meta
    "mistral" -> R.drawable.upstream_logo_mistral
    "qwen" -> R.drawable.upstream_logo_qwen
    "kimi" -> R.drawable.upstream_logo_kimi
    "zai" -> R.drawable.upstream_logo_zai
    "cohere" -> R.drawable.upstream_logo_cohere
    "xiaomi" -> R.drawable.upstream_logo_xiaomi
    "cline" -> R.drawable.upstream_logo_cline
    "devin" -> R.drawable.upstream_logo_devin
    "minimax" -> R.drawable.upstream_logo_minimax
    "doubao" -> R.drawable.upstream_logo_doubao
    "hunyuan" -> R.drawable.upstream_logo_hunyuan
    "nvidia" -> R.drawable.upstream_logo_nvidia
    "ernie" -> R.drawable.upstream_logo_ernie
    "longcat" -> R.drawable.upstream_logo_longcat
    "stepfun" -> R.drawable.upstream_logo_stepfun
    "ollama" -> R.drawable.upstream_logo_ollama
    "junie" -> R.drawable.upstream_logo_junie
    "opencodereview" -> R.drawable.upstream_logo_opencodereview
    "opencode" -> R.drawable.upstream_logo_opencode
    "openrouter" -> R.drawable.upstream_logo_openrouter
    "zed" -> R.drawable.upstream_logo_zed
    "fx" -> R.drawable.upstream_logo_fx
    "goose" -> R.drawable.upstream_logo_goose
    "notion" -> R.drawable.upstream_logo_notion
    "manus" -> R.drawable.upstream_logo_manus
    "hark" -> R.drawable.upstream_logo_hark
    "thinkingmachines" -> R.drawable.upstream_logo_thinkingmachines
    else -> null
}

@Composable
internal fun StatusDot(color: Color, size: Dp) {
    Surface(color = color, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.size(size)) {}
}

@Composable
internal fun UpstreamToolMark(name: String, color: Color, size: Dp, limitProvider: Boolean = false, tile: Boolean = false) {
    val sourceAsset = if (LocalToolIcons.current) upstreamToolAsset(name, limitProvider) else null
    val resolvedColor = if (LocalColorfulToolMarks.current) LocalPalette.current.markColor(originalToolColor(name, color)) else Ink
    if (tile && LocalPalette.current.depth != null) {
        IconTile(resolvedColor) { if (sourceAsset == null) StatusDot(resolvedColor, 9.dp) else Icon(painterResource(sourceAsset), contentDescription = null, tint = resolvedColor, modifier = Modifier.size(18.dp)) }
    } else if (sourceAsset == null) {
        StatusDot(resolvedColor, size)
    } else {
        Icon(
            painter = painterResource(sourceAsset),
            contentDescription = null,
            tint = resolvedColor,
            modifier = Modifier.size(size),
        )
    }
}

@Composable
internal fun ModelMark(name: String, color: Color, size: Dp, tile: Boolean = false) {
    val source = LocalModelNames.current.source(name)
    val sourceAsset = if (LocalToolIcons.current) upstreamToolAsset(source) ?: R.drawable.view_model else null
    val resolvedColor = if (LocalColorfulToolMarks.current) LocalPalette.current.markColor(originalToolColor(source, color)) else Ink
    if (tile && LocalPalette.current.depth != null) {
        IconTile(resolvedColor) { if (sourceAsset == null) StatusDot(resolvedColor, 9.dp) else Icon(painterResource(sourceAsset), contentDescription = null, tint = resolvedColor, modifier = Modifier.size(18.dp)) }
    } else if (sourceAsset == null) {
        StatusDot(resolvedColor, size)
    } else {
        Icon(
            painter = painterResource(sourceAsset),
            contentDescription = null,
            tint = resolvedColor,
            modifier = Modifier.size(size),
        )
    }
}

/**
 * The desktop's chosen device type wins. When it is unset ("computer"), the reported platform picks a mark
 * so a Windows tower and a Mac laptop don't share one generic glyph.
 */
internal fun deviceMarkKind(kind: String, platform: String): String = if (kind != "computer") kind else when (platform.lowercase(java.util.Locale.US)) {
    "win32", "windows" -> "windows"
    "darwin", "macos" -> "laptop"
    "linux" -> "linux"
    else -> kind
}

internal fun deviceHardwareIcon(kind: String): Int = when (kind) {
    "windows" -> R.drawable.device_windows
    "laptop" -> R.drawable.upstream_device_laptop
    "mini" -> R.drawable.upstream_device_mini
    "workstation" -> R.drawable.upstream_device_workstation
    "server" -> R.drawable.upstream_device_server
    "cloud" -> R.drawable.upstream_device_cloud
    "linux" -> R.drawable.upstream_device_linux
    else -> R.drawable.view_device
}

@Composable
internal fun DeviceHardwareMark(kind: String, color: Color, size: Dp, tile: Boolean = false) {
    if (tile && LocalPalette.current.depth != null) IconTile(color) { Icon(painterResource(deviceHardwareIcon(kind)), contentDescription = null, tint = color, modifier = Modifier.size(18.dp)) }
    else Icon(painterResource(deviceHardwareIcon(kind)), contentDescription = null, tint = color, modifier = Modifier.size(size))
}

internal fun DashboardDestination.iconRes(): Int = when (this) {
    DashboardDestination.Home -> R.drawable.view_home
    DashboardDestination.Tools -> R.drawable.view_tool
    DashboardDestination.Status -> R.drawable.view_status
    DashboardDestination.Devices -> R.drawable.view_device
    DashboardDestination.Models -> R.drawable.view_model
    DashboardDestination.Projects -> R.drawable.view_project
    DashboardDestination.Sessions -> R.drawable.view_session
    DashboardDestination.Limits -> R.drawable.view_limits
    DashboardDestination.Trends -> R.drawable.view_trends
    DashboardDestination.LiveFlow -> R.drawable.view_flow
    DashboardDestination.Leaderboard -> R.drawable.view_leaderboard
    DashboardDestination.System -> R.drawable.view_system
    DashboardDestination.Settings -> R.drawable.action_settings
}
