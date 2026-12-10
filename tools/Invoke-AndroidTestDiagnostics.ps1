#requires -Version 7.0
[CmdletBinding()]
param(
    [string] $AdbPath,
    [string] $Serial,
    [string] $Runner = 'com.example.calcstudiopro.test/androidx.test.runner.AndroidJUnitRunner',
    [string[]] $TestSelector,
    [ValidateRange(15, 600)] [int] $TimeoutSeconds = 120,
    [string] $LogDirectory = (Join-Path ([IO.Path]::GetTempPath()) (
        'android-test-diagnostics-' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff')
    ))
)

$ErrorActionPreference = 'Stop'
if (-not $AdbPath) {
    $resolvedAdb = Get-Command adb -CommandType Application -ErrorAction SilentlyContinue
    if ($resolvedAdb) { $AdbPath = $resolvedAdb.Source }
    else {
        $sdkRoot = if ($env:ANDROID_HOME) { $env:ANDROID_HOME }
        elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT }
        elseif ($env:LOCALAPPDATA) { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
        if ($sdkRoot) { $AdbPath = Join-Path $sdkRoot 'platform-tools\adb.exe' }
    }
}
if (-not $AdbPath -or -not (Test-Path -LiteralPath $AdbPath -PathType Leaf)) {
    throw 'ADB introuvable. Indiquez son chemin via -AdbPath.'
}
$AdbPath = (Resolve-Path -LiteralPath $AdbPath).Path
if (-not $TestSelector) {
    $root = 'com.example.calcstudiopro'
    $TestSelector = @(
        "$root.diagnostics.InstrumentationSmokeTest#runnerWithoutUi"
        "$root.diagnostics.InstrumentationSmokeTest#launchesEmptyComponentActivity"
        "$root.diagnostics.ComposeSmokeTest"
        "$root.finance.FinanceFormTest"
        "$root.finance.FinanceNavigationTest"
        "$root.functions.FunctionStudyScreenTest"
    )
}
New-Item -ItemType Directory -Force -Path $LogDirectory | Out-Null
$LogDirectory = (Resolve-Path -LiteralPath $LogDirectory).Path
Write-Host "Journaux dans $LogDirectory"

function Invoke-BoundedAdb {
    param([string] $Label, [int] $Seconds, [string[]] $Arguments)
    $start = [Diagnostics.ProcessStartInfo]::new($AdbPath)
    $start.UseShellExecute = $false
    $start.RedirectStandardOutput = $true
    $start.RedirectStandardError = $true
    foreach ($argument in $Arguments) { $start.ArgumentList.Add($argument) }

    $process = [Diagnostics.Process]::Start($start)
    try {
        $stdout = $process.StandardOutput.ReadToEndAsync()
        $stderr = $process.StandardError.ReadToEndAsync()
        $timedOut = -not $process.WaitForExit($Seconds * 1000)
        if ($timedOut) {
            # Stop the host client only. The device may still have an active instrumentation.
            if (-not $process.HasExited) { $process.Kill() }
            [void] $process.WaitForExit(3000)
        }
        $out = if ($stdout.Wait(2000)) { $stdout.Result } else { '' }
        $err = if ($stderr.Wait(2000)) { $stderr.Result } else { '' }
        $exitCode = if ($timedOut) { 124 } else { $process.ExitCode }
        Set-Content -LiteralPath (Join-Path $LogDirectory "$Label.stdout.txt") -Value $out -Encoding utf8
        Set-Content -LiteralPath (Join-Path $LogDirectory "$Label.stderr.txt") -Value $err -Encoding utf8
        return [pscustomobject]@{ ExitCode = $exitCode; Out = $out; ErrorText = $err }
    } finally {
        $process.Dispose()
    }
}

$devices = Invoke-BoundedAdb 'devices' 15 @('devices', '-l')
if ($devices.ExitCode -ne 0) { throw "Échec de la détection ADB. $($devices.ErrorText)" }
$ready = @($devices.Out -split '\r?\n' | ForEach-Object {
    if ($_ -match '^(\S+)\s+device(?:\s|$)') { $Matches[1] }
})
if (-not $Serial -and $ready.Count -eq 1) { $Serial = $ready[0] }
if (-not $Serial -or $Serial -notin $ready) {
    throw 'Sélectionnez un appareil ADB autorisé avec -Serial si plusieurs sont présents. Consultez devices.stdout.txt.'
}
$target = @('-s', $Serial)
$list = Invoke-BoundedAdb 'instrumentations' 15 ($target + @('shell', 'pm', 'list', 'instrumentation'))
if ($list.ExitCode -ne 0 -or -not $list.Out.Contains("instrumentation:$Runner ")) {
    throw 'Runner absent ou inaccessible. Installez les APK Debug et AndroidTest correspondants, puis relancez.'
}

$failed = $false
for ($index = 0; $index -lt $TestSelector.Count; $index++) {
    $selector = $TestSelector[$index]
    if ($selector -notmatch '^[A-Za-z0-9_.$]+(#[A-Za-z0-9_$]+)?$') {
        throw "Sélecteur de classe ou de méthode invalide. $selector"
    }
    $step = 'step-{0:D2}' -f ($index + 1)
    Write-Host "Lancement de $selector"
    $logcat = Start-Process -FilePath $AdbPath -ArgumentList ($target + @(
        'logcat', '-T', '1', 'TestRunner:V', 'CalcTestStep:V', 'AndroidRuntime:E', '*:S'
    )) -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput (Join-Path $LogDirectory "$step-logcat.stdout.txt") `
        -RedirectStandardError (Join-Path $LogDirectory "$step-logcat.stderr.txt")
    try {
        $run = Invoke-BoundedAdb $step $TimeoutSeconds ($target + @(
            'shell', 'am', 'instrument', '-w', '-r', '-e', 'class', $selector, $Runner
        ))
    } finally {
        if (-not $logcat.HasExited) { $logcat.Kill(); [void] $logcat.WaitForExit(3000) }
        $logcat.Dispose()
    }
    if ($run.ExitCode -eq 124) {
        $null = Invoke-BoundedAdb "$step-active" 15 ($target + @('shell', 'dumpsys', 'activity', 'instrumentation'))
        Write-Warning "Délai de $TimeoutSeconds s dépassé. L’instrumentation peut rester active sur l’appareil."
        exit 124
    }
    if ($run.ExitCode -eq 0 -and $run.Out -match '(?m)^OK \([1-9]\d* tests?\)\s*$') {
        Write-Host "$selector réussi."
        continue
    }
    $failed = $true
    Write-Warning "Échec ou résultat incomplet pour $selector. Voir $step.stdout.txt."
}
if ($failed) { exit 1 }
