package io.github.theminionooo.tokenmonitor.ui

import io.github.theminionooo.tokenmonitor.data.storage.AppFont
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class UiPolishTest {
    @Test fun desktopDeviceTypeWinsOverThePlatform() {
        assertEquals("laptop", deviceMarkKind("laptop", "win32"))
        assertEquals("workstation", deviceMarkKind("workstation", "darwin"))
    }

    @Test fun unsetDeviceTypeFallsBackToThePlatform() {
        assertEquals("windows", deviceMarkKind("computer", "win32"))
        assertEquals("laptop", deviceMarkKind("computer", "darwin"))
        assertEquals("linux", deviceMarkKind("computer", "linux"))
        assertEquals("computer", deviceMarkKind("computer", "freebsd"))
    }

    @Test fun windowsMarkHasItsOwnIcon() {
        assertNotEquals(deviceHardwareIcon("computer"), deviceHardwareIcon("windows"))
    }

    @Test fun toolsWithoutAVendorColourGetTheSameColourWhateverTheirCasing() {
        for (theme in listOf(InterfaceTheme.Default, InterfaceTheme.Porcelain, InterfaceTheme.Obsidian)) {
            val palette = Palette.from(theme)
            assertEquals(palette.toolColor("opencode"), palette.toolColor("OpenCode"))
            assertEquals(palette.toolColor("opencode"), palette.toolColor(" opencode "))
        }
    }

    @Test fun vendorToolsKeepTheirVendorColour() {
        val palette = Palette.from(InterfaceTheme.Porcelain)
        assertEquals(originalToolColor("codex", palette.blue), palette.toolColor("codex"))
        assertEquals(originalToolColor("claude", palette.blue), palette.toolColor("Claude Code"))
    }

    @Test fun systemFontStaysTheDefault() {
        assertEquals(tokenMonitorTypography(1).bodyMedium.fontFamily, tokenMonitorTypography(1, AppFont.System).bodyMedium.fontFamily)
        assertNotEquals(tokenMonitorTypography(1).bodyMedium.fontFamily, tokenMonitorTypography(1, AppFont.JetBrainsMono).bodyMedium.fontFamily)
        // The figure keeps the system sans face in both modes.
        assertEquals(tokenMonitorTypography(1).displayMedium.fontFamily, tokenMonitorTypography(1, AppFont.JetBrainsMono).displayMedium.fontFamily)
    }
}
