# SPDX-FileCopyrightText: 2026 Sam Lin
# SPDX-License-Identifier: GPL-3.0-or-later
<#
.SYNOPSIS
Builds the user guide pictures in docs/user-guide/images from raw screenshots.

.DESCRIPTION
Crops, scales and annotates full-screen screenshots taken with `adb exec-out screencap -p` on a
1080 x 2400 (420 dpi) phone and a 1280 x 720 (160 dpi) head unit. Crop boxes and callout positions
are in raw screenshot pixels; re-shoot a picture and adjust its entry below when the UI changes.
See docs/user-guide/SCREENSHOTS.md for how the raw screenshots are taken.

eq-bottom, overlay-quick and overlay-adjust come from a 1220 x 2712 phone resized to 1080 wide;
eq-bottom and overlay-adjust are several scroll positions stitched into one tall raw picture.

RawDir layout: <RawDir>/<lang>/<id>.png for each entry in $Crops, plus btn-confirmed.png,
btn-unconfirmed.png and btn-off.png (home screen with the floating button at 995,1020).

.EXAMPLE
powershell -File scripts\guide_images.ps1 -RawDir C:\temp\guide-raw

.EXAMPLE
powershell -File scripts\guide_images.ps1 -RawDir C:\temp\guide-raw -Only */overlay-quick,*/overlay-adjust

Rebuilds only the matching pictures, so the other raw screenshots are not needed. With -Only the
floating button color strip is left as it is. From an already open PowerShell, call the script
directly (& scripts\guide_images.ps1) to pass several patterns.
#>
param(
    [Parameter(Mandatory = $true)][string]$RawDir,
    [string]$OutDir,
    [string[]]$Only
)
$ErrorActionPreference = 'Stop'
# Windows PowerShell 5.1 does not set $PSScriptRoot while evaluating parameter defaults.
if (-not $OutDir) { $OutDir = Join-Path $PSScriptRoot '..\docs\user-guide\images' }
Add-Type -AssemblyName System.Drawing

# id = left top right bottom, in raw pixels.
$Crops = [ordered]@{
    'zh-TW/quickstart-1'      = 0, 132, 1080, 2400
    'zh-TW/quickstart-2'      = 30, 1105, 1050, 1545
    'zh-TW/listening-1'       = 100, 886, 980, 1586
    'zh-TW/listening-2'       = 100, 934, 980, 1538
    'zh-TW/listening-3'       = 100, 876, 980, 1596
    'zh-TW/eq-top'            = 0, 132, 1080, 2130
    'zh-TW/eq-drag'           = 0, 280, 1080, 2130
    'zh-TW/eq-bottom'         = 0, 470, 1080, 3790
    'zh-TW/presets-list'      = 0, 132, 1080, 2400
    'zh-TW/backup-conflict'   = 100, 718, 980, 1754
    'zh-TW/overlay-collapsed' = 560, 880, 1080, 1160
    'zh-TW/overlay-quick'     = 126, 430, 954, 1956
    'zh-TW/overlay-adjust'    = 126, 173, 954, 3196
    'zh-TW/widgets'           = 50, 530, 1030, 1150
    'zh-TW/keep-running'      = 100, 355, 980, 2117
    'zh-TW/car'               = 0, 40, 1280, 720
    'zh-TW/correction'        = 20, 558, 1060, 1335
    'zh-TW/output'            = 0, 132, 1080, 1115
    'zh-TW/quicksettings'     = 22, 116, 549, 314
    'zh-TW/export'            = 100, 801, 980, 1670
    'en/quickstart-1'         = 0, 132, 1080, 2400
    'en/quickstart-2'         = 30, 1105, 1050, 1545
    'en/listening-1'          = 100, 863, 980, 1610
    'en/listening-2'          = 100, 938, 980, 1534
    'en/listening-3'          = 100, 880, 980, 1593
    'en/eq-top'               = 0, 132, 1080, 2130
    'en/eq-drag'              = 0, 132, 1080, 2130
    'en/eq-bottom'            = 0, 380, 1080, 3790
    'en/presets-list'         = 0, 132, 1080, 2400
    'en/backup-conflict'      = 100, 696, 980, 1776
    'en/overlay-collapsed'    = 0, 530, 1080, 1150
    'en/overlay-quick'        = 126, 430, 954, 1956
    'en/overlay-adjust'       = 126, 173, 954, 3188
    'en/widgets'              = 50, 530, 1030, 1150
    'en/keep-running'         = 100, 308, 980, 2164
    'en/car'                  = 0, 40, 1280, 720
    'en/correction'           = 20, 614, 1060, 1309
    'en/output'               = 0, 132, 1080, 1115
    'en/quicksettings'        = 22, 116, 549, 314
    'en/export'               = 100, 805, 980, 1666
}

# Numbered callouts (x, y, label) in raw pixels; the tables in the guides refer to these numbers.
$Badges = @{
    'zh-TW/eq-top'    = @(@(830, 588, '1'), @(430, 378, '2'), @(52, 820, '3'), @(52, 1700, '4'))
    'en/eq-top'       = @(@(830, 588, '1'), @(430, 378, '2'), @(52, 820, '3'), @(52, 1700, '4'))
    'zh-TW/eq-bottom' = @(@(672, 538, '5'), @(240, 783, '6'), @(390, 1854, '7'), @(340, 3072, '8'))
    'en/eq-bottom'    = @(@(645, 448, '5'), @(365, 691, '6'), @(540, 1850, '7'), @(398, 3066, '8'))
}

# Home screen and Quick Settings pictures: keep only SonicLibre's own surfaces (x, y, width, height, corner radius;
# radius = width / 2 for the round button) and paint the rest, so no wallpaper or other apps show.
$Widget = @(71, 550, 939, 580, 60)
$Button = @(922, 947, 146, 146, 73)
$Tile = @(42, 136, 487, 158, 79)
$Keep = @{
    'zh-TW/overlay-collapsed' = @(, $Button)
    'en/overlay-collapsed'    = @($Widget, $Button)
    'zh-TW/widgets'           = @(, $Widget)
    'en/widgets'              = @(, $Widget)
    'zh-TW/overlay-quick'     = @(, @(126, 430, 828, 1526, 80))
    'en/overlay-quick'        = @(, @(126, 430, 828, 1526, 80))
    'zh-TW/overlay-adjust'    = @(, @(129, 175, 822, 3021, 78))
    'en/overlay-adjust'       = @(, @(129, 175, 822, 3013, 78))
    'zh-TW/quicksettings'     = @(, $Tile)
    'en/quicksettings'        = @(, $Tile)
}
$Backdrop = [System.Drawing.Color]::FromArgb(255, 17, 19, 24)

function New-RoundRect([int]$x, [int]$y, [int]$w, [int]$h, [int]$r) {
    $p = New-Object System.Drawing.Drawing2D.GraphicsPath
    $d = 2 * $r
    $p.AddArc($x, $y, $d, $d, 180, 90)
    $p.AddArc($x + $w - $d, $y, $d, $d, 270, 90)
    $p.AddArc($x + $w - $d, $y + $h - $d, $d, $d, 0, 90)
    $p.AddArc($x, $y + $h - $d, $d, $d, 90, 90)
    $p.CloseFigure()
    return $p
}

function Set-HighQuality($g) {
    $g.SmoothingMode = 'AntiAlias'
    $g.InterpolationMode = 'HighQualityBicubic'
    $g.PixelOffsetMode = 'HighQuality'
    $g.TextRenderingHint = 'AntiAliasGridFit'
}

function Add-Badge($g, [int]$cx, [int]$cy, [string]$label) {
    $r = 30
    $fill = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 255, 183, 77))
    $pen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(255, 33, 33, 33)), 4
    $g.FillEllipse($fill, $cx - $r, $cy - $r, 2 * $r, 2 * $r)
    $g.DrawEllipse($pen, $cx - $r, $cy - $r, 2 * $r, 2 * $r)
    $font = New-Object System.Drawing.Font('Segoe UI', 26, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
    $fmt = New-Object System.Drawing.StringFormat
    $fmt.Alignment = 'Center'
    $fmt.LineAlignment = 'Center'
    $box = New-Object System.Drawing.RectangleF ($cx - $r), ($cy - $r + 1), (2 * $r), (2 * $r)
    $g.DrawString($label, $font, [System.Drawing.Brushes]::Black, $box, $fmt)
}

function Open-Image([string]$path) {
    # Read through a stream so the source file is not kept locked.
    $bytes = [System.IO.File]::ReadAllBytes($path)
    return [System.Drawing.Image]::FromStream((New-Object System.IO.MemoryStream (, $bytes)))
}

foreach ($id in $Crops.Keys) {
    if ($Only -and -not ($Only | Where-Object { $id -like $_ })) { continue }
    $left, $top, $right, $bottom = $Crops[$id]
    $w = $right - $left
    $h = $bottom - $top
    $src = Open-Image (Join-Path $RawDir "$id.png")
    $full = New-Object System.Drawing.Bitmap $src.Width, $src.Height
    $g = [System.Drawing.Graphics]::FromImage($full)
    Set-HighQuality $g
    if ($Keep.ContainsKey($id)) {
        $g.Clear($Backdrop)
        $region = New-Object System.Drawing.Region ([System.Drawing.Rectangle]::Empty)
        foreach ($k in $Keep[$id]) { $region.Union((New-RoundRect $k[0] $k[1] $k[2] $k[3] $k[4])) }
        $g.Clip = $region
    }
    $g.DrawImage($src, 0, 0, $src.Width, $src.Height)
    $g.ResetClip()
    if ($Badges.ContainsKey($id)) { foreach ($b in $Badges[$id]) { Add-Badge $g $b[0] $b[1] $b[2] } }
    $g.Dispose()
    $src.Dispose()

    # Phone screenshots at 60 %, head unit at 75 %: sharp on high-density screens, small in the repository.
    $scale = if ($id -like '*/car') { 0.75 } else { 0.6 }
    $ow = [int]($w * $scale)
    $oh = [int]($h * $scale)
    $out = New-Object System.Drawing.Bitmap $ow, $oh
    $g = [System.Drawing.Graphics]::FromImage($out)
    Set-HighQuality $g
    $g.DrawImage($full, (New-Object System.Drawing.Rectangle 0, 0, $ow, $oh), (New-Object System.Drawing.Rectangle $left, $top, $w, $h), 'Pixel')
    $g.Dispose()
    $full.Dispose()
    $target = Join-Path $OutDir "$id.png"
    New-Item -ItemType Directory -Force (Split-Path $target) | Out-Null
    $out.Save($target, [System.Drawing.Imaging.ImageFormat]::Png)
    $out.Dispose()
    Write-Output ("{0} -> {1}x{2}" -f $id, $ow, $oh)
}

if ($Only) { return }

# Floating button colors side by side: confirmed, not confirmed, off (language independent).
$d = 150
$gap = 40
$sheet = New-Object System.Drawing.Bitmap ((3 * $d) + (2 * $gap)), $d
$g = [System.Drawing.Graphics]::FromImage($sheet)
Set-HighQuality $g
$i = 0
foreach ($n in 'btn-confirmed', 'btn-unconfirmed', 'btn-off') {
    $src = Open-Image (Join-Path $RawDir "$n.png")
    $ox = $i * ($d + $gap)
    $clip = New-Object System.Drawing.Drawing2D.GraphicsPath
    $clip.AddEllipse($ox + 2, 2, $d - 4, $d - 4)
    $g.SetClip($clip)
    $g.DrawImage($src, (New-Object System.Drawing.Rectangle $ox, 0, $d, $d), (New-Object System.Drawing.Rectangle 920, 945, 150, 150), 'Pixel')
    $g.ResetClip()
    $src.Dispose()
    $i++
}
$g.Dispose()
$sheet.Save((Join-Path $OutDir 'overlay-colors.png'), [System.Drawing.Imaging.ImageFormat]::Png)
$sheet.Dispose()
Write-Output 'overlay-colors'
