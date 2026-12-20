# Generates Play Store graphics (app icon + feature graphic) with GDI+.
# Run from the repository root: powershell -File playstore/tools/generate-graphics.ps1
Add-Type -AssemblyName System.Drawing

$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$out = Join-Path $root "playstore\graphics"
New-Item -ItemType Directory -Force $out | Out-Null

function New-RoundedPath([float]$x, [float]$y, [float]$w, [float]$h, [float]$r) {
    $p = New-Object System.Drawing.Drawing2D.GraphicsPath
    $d = $r * 2
    $p.AddArc($x, $y, $d, $d, 180, 90)
    $p.AddArc($x + $w - $d, $y, $d, $d, 270, 90)
    $p.AddArc($x + $w - $d, $y + $h - $d, $d, $d, 0, 90)
    $p.AddArc($x, $y + $h - $d, $d, $d, 90, 90)
    $p.CloseFigure()
    return $p
}

function Fill-Round($g, $brush, [float]$x, [float]$y, [float]$w, [float]$h, [float]$r) {
    $p = New-RoundedPath $x $y $w $h $r
    $g.FillPath($brush, $p)
    $p.Dispose()
}

function Stroke-Round($g, $pen, [float]$x, [float]$y, [float]$w, [float]$h, [float]$r) {
    $p = New-RoundedPath $x $y $w $h $r
    $g.DrawPath($pen, $p)
    $p.Dispose()
}

function Color([string]$hex) { [System.Drawing.ColorTranslator]::FromHtml($hex) }

# ---------------------------------------------------------------- app icon 512
$icon = New-Object System.Drawing.Bitmap 512, 512
$g = [System.Drawing.Graphics]::FromImage($icon)
$g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
$g.Clear((Color "#FFF8F1"))
$scale = 512.0 / 108.0
function S([float]$v) { return $v * $script:scale }
$quadrants = @(
    @("#00FF00", 10, 10), @("#FFFF00", 58, 10),
    @("#FF0000", 10, 58), @("#0000FF", 58, 58)
)
foreach ($q in $quadrants) {
    $b = New-Object System.Drawing.SolidBrush (Color $q[0])
    Fill-Round $g $b (S $q[1]) (S $q[2]) (S 40) (S 40) (S 6)
    $b.Dispose()
}
$white = New-Object System.Drawing.SolidBrush (Color "#FFFFFF")
Fill-Round $g $white (S 34) (S 34) (S 40) (S 40) (S 5)
$white.Dispose()
$pen = New-Object System.Drawing.Pen (Color "#241C1A"), (S 3)
Stroke-Round $g $pen (S 34) (S 34) (S 40) (S 40) (S 5)
$pen.Dispose()
$dark = New-Object System.Drawing.SolidBrush (Color "#241C1A")
$g.FillEllipse($dark, (S 50) - (S 4), (S 50) - (S 4), (S 8), (S 8))
$dark.Dispose()
$g.Dispose()
$icon.Save((Join-Path $out "app-icon-512.png"), [System.Drawing.Imaging.ImageFormat]::Png)
$icon.Dispose()

# ------------------------------------------------------- feature graphic 1024x500
$fg = New-Object System.Drawing.Bitmap 1024, 500
$g = [System.Drawing.Graphics]::FromImage($fg)
$g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
$g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAliasGridFit
$g.Clear((Color "#17110D"))

# Soft warm glow bands behind the board.
$glow = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(26, 231, 178, 58))
$g.FillEllipse($glow, 560, -120, 620, 620)
$glow.Dispose()
$glow2 = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(20, 214, 69, 69))
$g.FillEllipse($glow2, 700, 160, 460, 460)
$glow2.Dispose()

# Mini board on the right.
$bx = 648.0; $by = 68.0; $board = 360.0; $cell = $board / 15.0
$shadow = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(120, 0, 0, 0))
Fill-Round $g $shadow ($bx + 8) ($by + 12) $board $board 34
$shadow.Dispose()
$boardBrush = New-Object System.Drawing.SolidBrush (Color "#FFF8F1")
Fill-Round $g $boardBrush $bx $by $board $board 28
$boardBrush.Dispose()

$colours = @{
    "RED"   = "#FF0000"; "GREEN" = "#00FF00"; "YELLOW" = "#FFFF00"; "BLUE" = "#0000FF"
}
$baseAt = @(
    @("RED", 9, 0), @("GREEN", 0, 0), @("YELLOW", 0, 9), @("BLUE", 9, 9)
)
foreach ($b in $baseAt) {
    $c = Color $colours[$b[0]]
    $outer = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(150, $c))
    Fill-Round $g $outer ($bx + $b[1] * $cell) ($by + $b[2] * $cell) (6 * $cell) (6 * $cell) (10)
    $outer.Dispose()
    $inner = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(220, $c))
    Fill-Round $g $inner ($bx + ($b[1] + 1) * $cell) ($by + ($b[2] + 1) * $cell) (4 * $cell) (4 * $cell) (8)
    $inner.Dispose()
}

# Ring cells (the cross arms).
$ringBrush = New-Object System.Drawing.SolidBrush (Color "#EADCC8")
for ($i = 0; $i -lt 15; $i++) {
    foreach ($pos in @(@($i, 6), @($i, 7), @($i, 8), @(6, $i), @(7, $i), @(8, $i))) {
        if ($pos[0] -ge 6 -and $pos[0] -le 8 -and $pos[1] -ge 6 -and $pos[1] -le 8) { continue }
        Fill-Round $g $ringBrush ($bx + $pos[1] * $cell + 1) ($by + $pos[0] * $cell + 1) ($cell - 2) ($cell - 2) 2
    }
}
$ringBrush.Dispose()

# Home lanes.
$laneAt = @(
    @("RED", 7, 8, "V"), @("YELLOW", 7, 1, "V"), @("BLUE", 8, 7, "H"), @("GREEN", 1, 7, "H")
)
foreach ($lane in $laneAt) {
    $c = Color $colours[$lane[0]]
    for ($k = 0; $k -lt 6; $k++) {
        $a = 90 + $k * 22
        $b = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb([Math]::Min(255, $a), $c))
        $x = if ($lane[3] -eq "V") { $lane[1] } else { $lane[2] + $k }
        $y = if ($lane[3] -eq "V") { $lane[2] + $k } else { $lane[1] }
        Fill-Round $g $b ($bx + $x * $cell + 1) ($by + $y * $cell + 1) ($cell - 2) ($cell - 2) 2
        $b.Dispose()
    }
}

# Centre triangles.
$cx = $bx + 7.5 * $cell; $cy = $by + 7.5 * $cell
$tl = New-Object System.Drawing.PointF ($bx + 6 * $cell), ($by + 6 * $cell)
$tr = New-Object System.Drawing.PointF ($bx + 9 * $cell), ($by + 6 * $cell)
$br = New-Object System.Drawing.PointF ($bx + 9 * $cell), ($by + 9 * $cell)
$bl = New-Object System.Drawing.PointF ($bx + 6 * $cell), ($by + 9 * $cell)
$mid = New-Object System.Drawing.PointF $cx, $cy
function Fill-Tri($g, $brush, $a, $b, $c) {
    $pts = [System.Drawing.PointF[]]@($a, $b, $c)
    $g.FillPolygon($brush, $pts)
}
foreach ($tri in @(
    @("YELLOW", $tl, $tr), @("BLUE", $tr, $br), @("RED", $br, $bl), @("GREEN", $bl, $tl)
)) {
    $b = New-Object System.Drawing.SolidBrush (Color $colours[$tri[0]])
    Fill-Tri $g $b $tri[1] $tri[2] $mid
    $b.Dispose()
}

# Die overlapping the board's lower-left.
$dieSize = 92.0; $dx = $bx - 40; $dy = $by + $board - 58
$dieShadow = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(110, 0, 0, 0))
Fill-Round $g $dieShadow ($dx + 5) ($dy + 7) $dieSize $dieSize 20
$dieShadow.Dispose()
$dieBrush = New-Object System.Drawing.SolidBrush (Color "#F3E9D6")
Fill-Round $g $dieBrush $dx $dy $dieSize $dieSize 20
$dieBrush.Dispose()
$pip = New-Object System.Drawing.SolidBrush (Color "#2A211B")
$r = 8.0
foreach ($p in @(@(0.28, 0.28), @(0.5, 0.5), @(0.72, 0.72), @(0.72, 0.28), @(0.28, 0.72))) {
    $g.FillEllipse($pip, $dx + $dieSize * $p[0] - $r / 2, $dy + $dieSize * $p[1] - $r / 2, $r, $r)
}
$pip.Dispose()

# Title block.
$titleFont = New-Object System.Drawing.Font "Arial", 76, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)
$subFont = New-Object System.Drawing.Font "Arial", 27, ([System.Drawing.FontStyle]::Regular), ([System.Drawing.GraphicsUnit]::Pixel)
$tagFont = New-Object System.Drawing.Font "Arial", 21, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)
$titleBrush = New-Object System.Drawing.SolidBrush (Color "#FFF8F1")
$subBrush = New-Object System.Drawing.SolidBrush (Color "#D8C7B4")
$tagBrush = New-Object System.Drawing.SolidBrush (Color "#B9A48F")
$g.DrawString("Bihari Ludo", $titleFont, $titleBrush, 58, 128)
$g.DrawString("Stacked gottis | Bonus runs | Gesture dice", $subFont, $subBrush, 62, 232)
$g.DrawString("OFFLINE PASS-AND-PLAY | 2-4 PLAYERS", $tagFont, $tagBrush, 64, 284)

$titleFont.Dispose(); $subFont.Dispose(); $tagFont.Dispose()
$titleBrush.Dispose(); $subBrush.Dispose(); $tagBrush.Dispose()
$g.Dispose()
$fg.Save((Join-Path $out "feature-graphic-1024x500.png"), [System.Drawing.Imaging.ImageFormat]::Png)
$fg.Dispose()

Write-Host "Wrote graphics to $out"
