# Drives a complete Bihari Ludo game on a connected device with real
# taps/drags (adb input), logging every step. Used for end-to-end device tests.
#
#   powershell -ExecutionPolicy Bypass -File tools\playthrough.ps1 -MaxSteps 60
#
# It assumes the app is installed (debug build) and running.
param(
    [string]$Device = "ab082808",
    [int]$MaxSteps = 4000,
    [string]$Log = "playthrough.log"
)

$ErrorActionPreference = "Continue"
$dumpFile = Join-Path (Get-Location) ".playthrough-window.xml"

function Invoke-Adb([string[]]$adbArgs) {
    return & adb -s $Device @adbArgs
}

function Get-Ui {
    for ($try = 0; $try -lt 3; $try++) {
        Invoke-Adb @("shell", "uiautomator", "dump", "/sdcard/window.xml") | Out-Null
        Invoke-Adb @("pull", "/sdcard/window.xml", $dumpFile) 2>$null | Out-Null
        try {
            return [xml](Get-Content $dumpFile)
        } catch {
            Start-Sleep -Milliseconds 400
        }
    }
    return $null
}

function Get-Center([string]$bounds) {
    if ($bounds -match '\[(\d+),(\d+)\]\[(\d+),(\d+)\]') {
        return @(
            [int](([int]$matches[1] + [int]$matches[3]) / 2),
            [int](([int]$matches[2] + [int]$matches[4]) / 2)
        )
    }
    return $null
}

function Nodes($ui, [string]$text) {
    if ($ui -eq $null) { return @() }
    return @($ui.SelectNodes("//node[contains(@content-desc,'$text')]"))
}

function TextNodes($ui, [string]$text) {
    if ($ui -eq $null) { return @() }
    return @($ui.SelectNodes("//node[contains(@text,'$text')]"))
}

function Tap([string]$bounds) {
    $c = Get-Center $bounds
    if ($c) { Invoke-Adb @("shell", "input", "tap", "$($c[0])", "$($c[1])") | Out-Null }
}

function Swipe([string]$fromBounds, [string]$toBounds) {
    $a = Get-Center $fromBounds
    $b = Get-Center $toBounds
    if ($a -and $b) {
        Invoke-Adb @("shell", "input", "swipe", "$($a[0])", "$($a[1])", "$($b[0])", "$($b[1])", "400") | Out-Null
    }
}

function Log-Line([string]$line) {
    $stamp = Get-Date -Format "HH:mm:ss"
    Add-Content -Path $Log -Value "$stamp  $line" -Encoding utf8; Write-Host "$stamp  $line"
}

Set-Content -Path $Log -Value "" -Encoding utf8
Log-Line "starting playthrough (max $MaxSteps steps)"

$stuck = 0
$offline = 0
$lastSignature = ""
for ($step = 1; $step -le $MaxSteps; $step++) {
    $ui = Get-Ui
    if ($ui -eq $null) {
        $offline++
        if ($offline -ge 30) { Log-Line "step ${step}: device unavailable - stopping"; break }
        Log-Line "step ${step}: no UI dump, retrying"
        Start-Sleep -Milliseconds 800
        continue
    }
    $offline = 0

    if ((TextNodes $ui "wins!").Count -gt 0 -or (TextNodes $ui "GAME OVER").Count -gt 0 -or (TextNodes $ui "New game").Count -gt 0) {
        Log-Line "step ${step}: GAME OVER - summary screen reached"
        Invoke-Adb @("exec-out", "screencap", "-p") > "playthrough-final.png"
        break
    }

    $chips = @(Nodes $ui "Dice value")
    $movable = @(Nodes $ui "movable")
    $die = @(Nodes $ui "die. Shake")

    $header = @(TextNodes $ui "current turn")
    $active = if ($header.Count -gt 0) { $header[0].GetAttribute("content-desc") } else { "" }
    $hint = @($ui.SelectNodes("//node[contains(@text,'null and void') or contains(@text,'bonus run') or contains(@text,'No six') or contains(@text,'blocked') or contains(@text,'Blocked')]") |
        ForEach-Object { $_.text })
    $signature = "$active|$($chips.Count)|$($movable.Count)|$($hint -join ';')"

    if ($chips.Count -gt 0 -and $movable.Count -gt 0) {
        $progressed = $false
        foreach ($chip in $chips) {
            if ($progressed) { break }
            foreach ($piece in $movable) {
                if ($progressed) { break }
                Swipe $chip.bounds $piece.bounds
                Start-Sleep -Milliseconds 900
                $after = Get-Ui
                $chipsAfter = @(Nodes $after "Dice value")
                if ($chipsAfter.Count -lt $chips.Count) {
                    $moved = $piece.GetAttribute("content-desc")
                    Log-Line "step ${step}: spent $($chip.GetAttribute('content-desc')) on [$moved]"
                    $progressed = $true
                }
            }
        }
        if (-not $progressed) { Log-Line "step ${step}: no drag combination worked (chips=$($chips.Count) movable=$($movable.Count))" }
    } elseif ($die.Count -gt 0) {
        $b = $die[0].bounds
        $c = Get-Center $b
        if ($c) {
            Invoke-Adb @("shell", "input", "swipe", "$($c[0] - 60)", "$($c[1] + 40)", "$($c[0] + 80)", "$($c[1] - 90)", "250") | Out-Null
            Log-Line "step ${step}: rolled the die ($active)"
            Start-Sleep -Milliseconds 1100
        }
    } else {
        Log-Line "step ${step}: waiting ($signature)"
        Start-Sleep -Milliseconds 800
    }

    if ($signature -eq $lastSignature) {
        $stuck++
        if ($stuck -ge 25) {
            Log-Line "step ${step}: no progress after 25 identical states - stopping"
            break
        }
    } else {
        $stuck = 0
        $lastSignature = $signature
    }
}
Log-Line "playthrough finished"
