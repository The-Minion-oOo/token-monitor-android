package io.github.theminionooo.tokenmonitor.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VendorMappingTest {
    @Test
    fun miniMaxCodeUsesTheVendorMarkWithoutRenamingTheProviderOrModels() {
        assertEquals("MiniMax Code", "mcode".displayName())
        assertEquals("minimax", vendorOf("mcode"))
        assertEquals("minimax", vendorOf("MiniMax Code"))
        assertEquals(io.github.theminionooo.tokenmonitor.R.drawable.upstream_logo_minimax, upstreamToolAsset("mcode"))
        assertEquals(originalToolColor("minimax", androidx.compose.ui.graphics.Color.White), originalToolColor("mcode", androidx.compose.ui.graphics.Color.White))
        assertEquals("Minimax", "minimax".providerLabel())
        assertEquals("minimax-m2.5", "minimax-m2.5".displayName())
        assertNull(vendorOf("mcode-helper"))
    }

    @Test
    fun modelsMapToTheVendorBehindThem() {
        assertEquals("openai", vendorOf("gpt-5.6-sol"))
        assertEquals("openai", vendorOf("GPT-5.5"))
        assertEquals("openai", vendorOf("o3-mini"))
        assertEquals("openai", vendorOf("codex-auto-review"))
        assertEquals("openai", vendorOf("codex"))
        assertEquals("claude", vendorOf("claude-fable-5-1"))
        assertEquals("claude", vendorOf("Claude Code"))
        assertEquals("deepseek", vendorOf("deepseek-v4-pro"))
        assertEquals("gemini", vendorOf("gemini-3-pro"))
        assertEquals("gemini", vendorOf("gemma-3"))
        assertEquals("xai", vendorOf("grok-4"))
        assertEquals("meta", vendorOf("llama-4-maverick"))
        assertEquals("mistral", vendorOf("codestral-latest"))
        assertEquals("qwen", vendorOf("qwen3-coder"))
        assertEquals("qwen", vendorOf("qmodel_latest"))
        assertEquals("nvidia", vendorOf("nemotron-3-super"))
        assertEquals("stepfun", vendorOf("step-3.5-flash"))
        assertEquals("kimi", vendorOf("moonshot-kimi-k2"))
        assertEquals("zai", vendorOf("glm-5.2"))
        assertEquals("cohere", vendorOf("command-r-plus"))
        assertEquals("xiaomi", vendorOf("mimo-v2"))
        assertEquals("cline", vendorOf("cline"))
        assertEquals("devin", vendorOf("devin"))
        assertEquals("devin", vendorOf("swe-agent"))
        assertEquals("devin", vendorOf("cognition-labs"))
        assertEquals("minimax", vendorOf("abab-7"))
        assertEquals("doubao", vendorOf("doubao-seed"))
        assertEquals("hunyuan", vendorOf("hunyuan-t1"))
        assertEquals("hunyuan", vendorOf("hy3-preview"))
        assertEquals("hunyuan", vendorOf("hy4-turbo"))
        assertEquals("ernie", vendorOf("ernie-5.0-thinking"))
        assertEquals("ernie", vendorOf("baidu/ernie-4.5-turbo"))
        assertNull(vendorOf("bernie-7b"))
        assertEquals("kimi", vendorOf("k3-256k"))
        assertEquals("meta", vendorOf("muse-spark-1"))
        assertEquals("opencode", vendorOf("big-pickle"))
        assertEquals("opencode", vendorOf("opencode"))
        assertEquals("openrouter", vendorOf("openrouter/auto"))
        assertEquals("zed", vendorOf("zed-agent"))
    }

    @Test
    fun labelsFollowTheDesktop() {
        assertEquals("Muse Code", "muse".displayName())
        assertEquals("meta", vendorOf("muse"))
        assertEquals("meta", vendorOf("Muse Code"))
        assertEquals(io.github.theminionooo.tokenmonitor.R.drawable.upstream_logo_meta, upstreamToolAsset("muse"))
        assertEquals(androidx.compose.ui.graphics.Color(0xFF0866FF), originalToolColor("muse", androidx.compose.ui.graphics.Color.White))
        assertEquals("Claude", "claude".displayName())
        assertEquals("Claude", "claude".providerLabel())
        assertEquals("OpenCode", "opencode".displayName())
        assertEquals("LM Studio", "lmstudio".displayName())
        assertEquals("NVIDIA", "nvidia".displayName())
        assertEquals("StepFun", "stepfun".displayName())
        assertEquals("Xiaomi MiMo", "mimo".displayName())
        assertEquals("Xiaomi MiMo", "micode".displayName())
        assertEquals("Pi", "pi".displayName())
        assertEquals("Oh My Pi", "omp".displayName())
        assertEquals("Devin", "devin".displayName())
        assertEquals("TypeSafe", "typesafe".providerLabel())
        assertEquals("Factory Droid", "droid".displayName())
        assertEquals("Factory Droid", "factory".providerLabel())
        assertEquals("Third-party APIs", "thirdparty".providerLabel())
        assertEquals("gpt-5.6-sol", "gpt-5.6-sol".displayName())
        assertEquals("claude-fable-5-1", "claude-fable-5-1".displayName())
        assertEquals("stealth/ox-alpha", "stealth/ox-alpha".displayName())
        assertEquals("Studio Workstation", "studio_workstation".displayName())
        assertEquals("Claude", "claude".providerName())
    }

    @Test
    fun everyDesktopToolAndQuotaProviderHasAMark() {
        val tools = "claude codex opencode hermes openclaw cursor antigravity gemini cline amp droid kimi qwen grok copilot pi omp senpi goose zed " +
            "kilo commandcode mimo muse zcode kiro codebuddy workbuddy proma catpaw qoder qodercn reasonix dsh cherrystudio lmstudio unsloth devin " +
            "fx mcode mistral prime-agent jcode junie opencodereview raven augment"
        val providers = "claude codex opencode hermes cursor antigravity cline factory kimi grok copilot zed commandcode mimo muse zai zaiteam kiro " +
            "workbuddy qoder deepseek devin minimax mistral gemini typesafe openrouter volcengine ollama trae alibaba stepfun notion manus hark " +
            "opendesign vercel thirdparty"
        assertEquals(emptyList<String>(), tools.split(' ').filter { upstreamToolAsset(it) == null })
        assertEquals(emptyList<String>(), providers.split(' ').filter { upstreamToolAsset(it, limitProvider = true) == null })
        // The tool's own mark, not the one of the vendor its name suggests.
        assertEquals(io.github.theminionooo.tokenmonitor.R.drawable.upstream_logo_antigravity, upstreamToolAsset("antigravity"))
        assertEquals(androidx.compose.ui.graphics.Color(0xFF9046FF), originalToolColor("kiro", androidx.compose.ui.graphics.Color.White))
        assertEquals(androidx.compose.ui.graphics.Color.White, originalToolColor("copilot", androidx.compose.ui.graphics.Color.White))
    }

    @Test
    fun unknownNamesStayNeutral() {
        assertNull(vendorOf("stealth/ox-alpha"))
        assertNull(vendorOf("local-model"))
        assertNull(vendorOf(""))
    }

    @Test fun `LongCat models and Gemini CLI have their own marks`() {
        assertEquals("longcat", vendorOf("LongCat-Flash-Chat"))
        assertEquals(io.github.theminionooo.tokenmonitor.R.drawable.upstream_logo_longcat, upstreamToolAsset("longcat-flash-chat"))
        assertEquals(androidx.compose.ui.graphics.Color(0xFF29E154), originalToolColor("longcat-flash-chat", androidx.compose.ui.graphics.Color.White))
        assertEquals(io.github.theminionooo.tokenmonitor.R.drawable.upstream_logo_gemini_cli, upstreamToolAsset("gemini"))
        assertEquals(io.github.theminionooo.tokenmonitor.R.drawable.upstream_logo_gemini, upstreamToolAsset("gemini", limitProvider = true))
        assertEquals(io.github.theminionooo.tokenmonitor.R.drawable.upstream_logo_gemini, upstreamToolAsset("gemini-3-pro"))
    }
}
