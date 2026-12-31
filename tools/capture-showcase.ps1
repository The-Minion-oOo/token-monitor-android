param([string]$Device = 'emulator-5554', [string[]]$Themes = @('default','porcelain'))
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
Push-Location $root
try {
    $adb = (Get-Command adb -ErrorAction SilentlyContinue).Source
    if (!$adb) { $adb = Join-Path $env:LOCALAPPDATA 'Android/Sdk/platform-tools/adb.exe' }
    if (!(Test-Path $adb)) { throw 'Install Android platform-tools or put adb on PATH.' }
    & ./gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest -PtokenMonitorPreview=true --console=plain
    if ($LASTEXITCODE) { throw 'Preview build failed.' }
    foreach ($apk in @('app/build/outputs/apk/debug/app-debug.apk','app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk')) {
        & $adb -s $Device install -r $apk
        if ($LASTEXITCODE) { throw "Installation failed: $apk" }
    }
    $runner = 'io.github.theminionooo.tokenmonitor.preview.test/androidx.test.runner.AndroidJUnitRunner'
    $captures = @()
    foreach ($theme in $Themes) {
        # The default run also renders the widget theme and Pages suites; other themes only repeat the app screens.
        $classes = if ($theme -eq 'default') { 'io.github.theminionooo.tokenmonitor.LaunchShowcaseTest,io.github.theminionooo.tokenmonitor.WidgetThemeTest#allShapesUseAppPaletteIncludingLightAndCustomThemes,io.github.theminionooo.tokenmonitor.WidgetDeckDesignTest' } else { 'io.github.theminionooo.tokenmonitor.LaunchShowcaseTest' }
        $result = & $adb -s $Device shell am instrument -w -e showcaseTheme $theme -e class $classes $runner
        $result | Write-Output
        if (($result -join "`n") -notmatch 'OK \(\d+ tests\)') { throw "Showcase tests did not pass for the $theme theme." }
        $suffix = if ($theme -eq 'default') { '' } else { "-$theme" }
        $names = @('home','models','devices','projects','trends','settings','filtered-models','limits','sessions','pair-connection','pair-welcome')
        if ($theme -eq 'default') { $names += @('widget-compact','widget-portrait','widget-wide','widget-overview','widget-large') }
        $captures += @($names | ForEach-Object { @{ source = "launch-$_$suffix.png"; target = "docs/images/$_$suffix.png" } })
        foreach ($language in @('en','gu','hi','zh-CN','zh-TW','ko','ja','pt-BR','es','bn','ta','te')) {
            $captures += @{ source = "launch-widget-language-$language$suffix.png"; target = "docs/images/widget-language-$language$suffix.png" }
        }
    }
    # The samples in Android's widget list. build-showcase.mjs puts them in the app.
    foreach ($sample in @('usage','pages')) {
        $captures += @{ source = "launch-widget-sample-$sample.png"; target = "docs/images/widget-sample-$sample.png" }
    }
    foreach ($theme in @('default','obsidian','porcelain','custom')) {
        $captures += @{ source = "theme-$theme-large-live.png"; target = "docs/images/widget-theme-$theme.png" }
    }
    foreach ($page in @('overview','limits','breakdown','activity')) {
        $captures += @{ source = "widget-deck-$page-default-360x220.png"; target = "docs/images/widget-pages-$page.png" }
        $captures += @{ source = "widget-deck-$page-porcelain-360x220.png"; target = "docs/images/widget-pages-$page-porcelain.png" }
    }
    foreach ($theme in @('obsidian')) {
        $captures += @{ source = "widget-deck-overview-$theme-360x220.png"; target = "docs/images/widget-pages-overview-$theme.png" }
    }
    foreach ($capture in $captures) {
        $start = [System.Diagnostics.ProcessStartInfo]::new()
        $start.FileName = $adb
        $start.Arguments = "-s $Device exec-out run-as io.github.theminionooo.tokenmonitor.preview cat files/$($capture.source)"
        $start.UseShellExecute = $false
        $start.RedirectStandardOutput = $true
        $start.CreateNoWindow = $true
        $process = [System.Diagnostics.Process]::Start($start)
        $target = $capture.target
        $file = [System.IO.File]::Create((Join-Path $root $target))
        try { $process.StandardOutput.BaseStream.CopyTo($file) } finally { $file.Dispose() }
        $process.WaitForExit()
        if ($process.ExitCode) { throw "Capture extraction failed: $($capture.source)" }
        $process.Dispose()
    }
    Write-Output 'Inspect the captures, then run node tools/build-readme-showcase.mjs and node tools/build-showcase.mjs.'
} finally { Pop-Location }
