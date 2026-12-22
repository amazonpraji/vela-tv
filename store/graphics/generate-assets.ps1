# Generates Vela TV's launcher icons and Play Store graphics with System.Drawing (GDI+).
# Run from anywhere:  powershell -NoProfile -ExecutionPolicy Bypass -File store\graphics\generate-assets.ps1
#
# Outputs:
#   app/src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png + ic_launcher_round.png
#   app/src/main/res/drawable-xhdpi/tv_banner.png            (Android TV banner, 320x180)
#   store/graphics/play-icon-512.png                         (Play Console app icon, 512x512)
#   store/graphics/feature-graphic-1024x500.png              (Play Store feature graphic)
#   store/graphics/tv-banner-320x180.png                     (copy of the TV banner)
#
# The adaptive icon (API 26+) is the vector pair in res/drawable/ic_launcher_foreground.xml,
# ic_launcher_monochrome.xml and res/mipmap-anydpi-v26/*.xml; keep the two in sync.

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$res = Join-Path $root 'app\src\main\res'
$outDir = $PSScriptRoot

$navy = '#0B1020'
$navySoft = '#141B31'
$blue = '#3B82F6'
$cyan = '#22D3EE'
$muted = '#9CA3AF'
$light = '#E5E7EB'

function Color([string]$hex) { return [System.Drawing.ColorTranslator]::FromHtml($hex) }

function New-RoundRectPath([single]$x, [single]$y, [single]$w, [single]$h, [single]$r) {
    $p = [System.Drawing.Drawing2D.GraphicsPath]::new()
    if ($r -le 0) {
        $p.AddRectangle([System.Drawing.RectangleF]::new($x, $y, $w, $h))
        return $p
    }
    $d = 2 * $r
    $p.AddArc($x, $y, $d, $d, 180, 90)
    $p.AddArc($x + $w - $d, $y, $d, $d, 270, 90)
    $p.AddArc($x + $w - $d, $y + $h - $d, $d, $d, 0, 90)
    $p.AddArc($x, $y + $h - $d, $d, $d, 90, 90)
    $p.CloseFigure()
    return $p
}

function New-Canvas([int]$w, [int]$h, [bool]$transparent) {
    $bmp = [System.Drawing.Bitmap]::new($w, $h, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAliasGridFit
    if ($transparent) { $g.Clear([System.Drawing.Color]::Transparent) }
    return @{ Bitmap = $bmp; Graphics = $g }
}

function Draw-VelaMark($g, [single]$x, [single]$y, [single]$size) {
    $s = $size / 108.0
    $blueBrush = [System.Drawing.SolidBrush]::new((Color $blue))
    $navyBrush = [System.Drawing.SolidBrush]::new((Color $navy))
    $whiteBrush = [System.Drawing.SolidBrush]::new([System.Drawing.Color]::White)

    $body = New-RoundRectPath ($x + 22 * $s) ($y + 32 * $s) (64 * $s) (44 * $s) (7 * $s)
    $g.FillPath($blueBrush, $body)
    $body.Dispose()

    $screen = New-RoundRectPath ($x + 33 * $s) ($y + 41 * $s) (42 * $s) (26 * $s) (4 * $s)
    $g.FillPath($navyBrush, $screen)
    $screen.Dispose()

    $points = [System.Drawing.PointF[]]@(
        [System.Drawing.PointF]::new([single]($x + 48 * $s), [single]($y + 47 * $s)),
        [System.Drawing.PointF]::new([single]($x + 62 * $s), [single]($y + 54 * $s)),
        [System.Drawing.PointF]::new([single]($x + 48 * $s), [single]($y + 61 * $s))
    )
    $g.FillPolygon($whiteBrush, $points)

    $blueBrush.Dispose(); $navyBrush.Dispose(); $whiteBrush.Dispose()
}

function Save-Png($bitmap, [string]$path) {
    $dir = Split-Path -Parent $path
    if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Force -Path $dir | Out-Null }
    $bitmap.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
}

function New-SquareIcon([int]$size, [string]$shape) {
    $c = New-Canvas $size $size $true
    $g = $c.Graphics
    $bgBrush = [System.Drawing.SolidBrush]::new((Color $navy))

    if ($shape -eq 'circle') {
        $g.FillEllipse($bgBrush, 0, 0, $size, $size)
    } elseif ($shape -eq 'rounded') {
        $p = New-RoundRectPath 0 0 $size $size ($size * 0.22)
        $g.FillPath($bgBrush, $p); $p.Dispose()
    } else {
        $g.FillRectangle($bgBrush, 0, 0, $size, $size)
    }
    $bgBrush.Dispose()

    Draw-VelaMark $g 0 0 $size
    $g.Dispose()
    return $c.Bitmap
}

function New-Font([string]$name, [single]$px, [bool]$bold) {
    $style = if ($bold) { [System.Drawing.FontStyle]::Bold } else { [System.Drawing.FontStyle]::Regular }
    return [System.Drawing.Font]::new($name, $px, $style, [System.Drawing.GraphicsUnit]::Pixel)
}

function Draw-FittedText($g, [string]$text, [string]$fontName, [bool]$bold, [single]$maxPx, [single]$minPx, [single]$maxWidth, [string]$hex, [single]$x, [single]$y) {
    $px = $maxPx
    while ($true) {
        $font = New-Font $fontName $px $bold
        $w = $g.MeasureString($text, $font).Width
        if ($w -le $maxWidth -or $px -le $minPx) { break }
        $font.Dispose()
        $px = [Math]::Max($minPx, $px - 1)
    }
    $brush = [System.Drawing.SolidBrush]::new((Color $hex))
    $g.DrawString($text, $font, $brush, $x, $y)
    $brush.Dispose(); $font.Dispose()
}

# ---------------------------------------------------------------------------
# 1. Legacy launcher PNGs (API 24-25) - adaptive icons are used from API 26.
# ---------------------------------------------------------------------------
$buckets = @{ 'mdpi' = 48; 'hdpi' = 72; 'xhdpi' = 96; 'xxhdpi' = 144; 'xxxhdpi' = 192 }
foreach ($bucket in $buckets.Keys) {
    $size = $buckets[$bucket]
    $dir = Join-Path $res "mipmap-$bucket"
    $square = New-SquareIcon $size 'rounded'
    Save-Png $square (Join-Path $dir 'ic_launcher.png'); $square.Dispose()
    $round = New-SquareIcon $size 'circle'
    Save-Png $round (Join-Path $dir 'ic_launcher_round.png'); $round.Dispose()
}

# ---------------------------------------------------------------------------
# 2. Play Console icon: 512x512, 32-bit PNG, full-bleed square.
# ---------------------------------------------------------------------------
$playIcon = New-SquareIcon 512 'full'
Save-Png $playIcon (Join-Path $outDir 'play-icon-512.png'); $playIcon.Dispose()

# ---------------------------------------------------------------------------
# 3. Feature graphic: 1024x500.
# ---------------------------------------------------------------------------
$fg = New-Canvas 1024 500 $false
$g = $fg.Graphics
$rect = [System.Drawing.Rectangle]::new(0, 0, 1024, 500)
$grad = [System.Drawing.Drawing2D.LinearGradientBrush]::new($rect, (Color '#0B1020'), (Color '#16224A'), 25.0)
$g.FillRectangle($grad, $rect); $grad.Dispose()

# Soft brand glows.
$glow1 = [System.Drawing.SolidBrush]::new([System.Drawing.Color]::FromArgb(38, 59, 130, 246))
$g.FillEllipse($glow1, -140, 60, 520, 520)
$glow2 = [System.Drawing.SolidBrush]::new([System.Drawing.Color]::FromArgb(24, 34, 211, 238))
$g.FillEllipse($glow2, 640, -180, 560, 560)
$glow1.Dispose(); $glow2.Dispose()

# Icon tile.
$tile = New-RoundRectPath 84 150 200 200 46
$tileFill = [System.Drawing.SolidBrush]::new((Color '#0F1730'))
$g.FillPath($tileFill, $tile); $tileFill.Dispose()
$tilePen = [System.Drawing.Pen]::new((Color $blue), 3.0)
$g.DrawPath($tilePen, $tile); $tilePen.Dispose(); $tile.Dispose()
Draw-VelaMark $g 84 150 200

# Text block.
Draw-FittedText $g 'Vela TV' 'Segoe UI' $true 100 60 600 $light 330 128
Draw-FittedText $g 'Free, ad-free IPTV player' 'Segoe UI' $false 36 24 600 '#CBD5E1' 334 262
Draw-FittedText $g 'M3U & Xtream playlists · XMLTV guide · Android TV & phone' 'Segoe UI' $false 21 15 620 '#93C5FD' 336 322
$g.Dispose()
Save-Png $fg.Bitmap (Join-Path $outDir 'feature-graphic-1024x500.png'); $fg.Bitmap.Dispose()

# ---------------------------------------------------------------------------
# 4. Android TV banner: 320x180 (drawable-xhdpi + store copy).
# ---------------------------------------------------------------------------
$tv = New-Canvas 320 180 $false
$g = $tv.Graphics
$tvRect = [System.Drawing.Rectangle]::new(0, 0, 320, 180)
$tvGrad = [System.Drawing.Drawing2D.LinearGradientBrush]::new($tvRect, (Color '#0B1020'), (Color '#16224A'), 20.0)
$g.FillRectangle($tvGrad, $tvRect); $tvGrad.Dispose()
$tvGlow = [System.Drawing.SolidBrush]::new([System.Drawing.Color]::FromArgb(36, 59, 130, 246))
$g.FillEllipse($tvGlow, -60, 20, 200, 200); $tvGlow.Dispose()

$tvTile = New-RoundRectPath 18 54 72 72 17
$tvTileFill = [System.Drawing.SolidBrush]::new((Color '#0F1730'))
$g.FillPath($tvTileFill, $tvTile); $tvTileFill.Dispose()
$tvTilePen = [System.Drawing.Pen]::new((Color $blue), 1.6)
$g.DrawPath($tvTilePen, $tvTile); $tvTilePen.Dispose(); $tvTile.Dispose()
Draw-VelaMark $g 18 54 72

Draw-FittedText $g 'Vela TV' 'Segoe UI' $true 32 24 196 $light 102 50
Draw-FittedText $g 'IPTV player' 'Segoe UI' $false 16 12 196 '#93C5FD' 103 92
Draw-FittedText $g 'Android TV & phone' 'Segoe UI' $false 13 11 196 $muted 103 116
$g.Dispose()
Save-Png $tv.Bitmap (Join-Path $res 'drawable-xhdpi\tv_banner.png')
Save-Png $tv.Bitmap (Join-Path $outDir 'tv-banner-320x180.png'); $tv.Bitmap.Dispose()

Write-Output 'Generated launcher icons, Play icon, feature graphic and TV banner.'
Get-ChildItem $outDir -Filter '*.png' | ForEach-Object { Write-Output ("  store/graphics/{0}  {1} bytes" -f $_.Name, $_.Length) }
Get-ChildItem $res -Recurse -Filter '*.png' | ForEach-Object { Write-Output ("  {0}  {1} bytes" -f $_.FullName.Substring($root.Length + 1), $_.Length) }
