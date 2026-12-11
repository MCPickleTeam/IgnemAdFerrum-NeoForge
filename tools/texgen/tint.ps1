# Recolouring a pattern into a metal without losing its drawing: every pixel keeps its own lightness relative to the
# pattern (so all the shading, outline, highlights and grain stay as drawn), only the hue and saturation are the
# metal's, and the whole is scaled so its mean lightness is the metal's. Dot-source it: . "$PSScriptRoot\tint.ps1"
Add-Type -AssemblyName System.Drawing

function Hsl2Rgb([double]$h, [double]$s, [double]$l, [int]$a) {
  if ($s -le 0.0001) { $v = [int][Math]::Round($l * 255); return [System.Drawing.Color]::FromArgb($a, $v, $v, $v) }
  $q = if ($l -lt 0.5) { $l * (1 + $s) } else { $l + $s - $l * $s }
  $p = 2 * $l - $q
  $hk = $h / 360.0
  $rgb = foreach ($t in @(($hk + 1.0 / 3), $hk, ($hk - 1.0 / 3))) {
    $tc = $t; if ($tc -lt 0) { $tc += 1 }; if ($tc -gt 1) { $tc -= 1 }
    if ($tc -lt 1.0 / 6) { $p + ($q - $p) * 6 * $tc } elseif ($tc -lt 0.5) { $q } elseif ($tc -lt 2.0 / 3) { $p + ($q - $p) * (2.0 / 3 - $tc) * 6 } else { $p }
  }
  return [System.Drawing.Color]::FromArgb($a, [int][Math]::Round($rgb[0] * 255), [int][Math]::Round($rgb[1] * 255), [int][Math]::Round($rgb[2] * 255))
}

# the colour of a metal, read off a texture of it (its ingot): mean hue (as a direction), mean saturation, mean lightness
function MetalTone($bitmap) {
  $x = 0.0; $y = 0.0; $s = 0.0; $l = 0.0; $n = 0
  for ($j = 0; $j -lt $bitmap.Height; $j++) { for ($i = 0; $i -lt $bitmap.Width; $i++) {
    $c = $bitmap.GetPixel($i, $j); if ($c.A -lt 128) { continue }
    $sat = $c.GetSaturation(); $rad = $c.GetHue() * [Math]::PI / 180
    $x += [Math]::Cos($rad) * $sat; $y += [Math]::Sin($rad) * $sat; $s += $sat; $l += $c.GetBrightness(); $n++
  } }
  $hue = [Math]::Atan2($y, $x) * 180 / [Math]::PI; if ($hue -lt 0) { $hue += 360 }
  return @{ hue = $hue; sat = $s / $n; light = $l / $n }
}

# a tone from a hex colour (an alloy's tint)
function HexTone($hex) {
  $c = [System.Drawing.ColorTranslator]::FromHtml($hex)
  return @{ hue = $c.GetHue(); sat = $c.GetSaturation(); light = $c.GetBrightness() }
}

# the pattern in the metal's tone: lightness kept per pixel, scaled to the metal's mean (highlights eased, not clipped)
# $scale: how light against the metal (a part a little darker than its ingot); $all: wood and leather recoloured too
function Tint($pattern, $tone, $scale = 0.84, [switch]$all, $satScale = 0.72) {
  $sum = 0.0; $n = 0
  for ($j = 0; $j -lt $pattern.Height; $j++) { for ($i = 0; $i -lt $pattern.Width; $i++) { $c = $pattern.GetPixel($i, $j); if ($c.A -ge 128) { $sum += $c.GetBrightness(); $n++ } } }
  # a part reads a little darker than the ingot it is cut from (as the hand-drawn ones do)
  $k = if ($n -gt 0 -and $sum -gt 0) { $scale * $tone.light / ($sum / $n) } else { 1.0 }
  # a grey metal (iron, steel, tin, silver) stays all but grey: its faint hue is not pushed onto the pattern
  $sat = if ($tone.sat -lt 0.18) { $tone.sat * 0.35 } else { $tone.sat * $satScale }
  $out = New-Object System.Drawing.Bitmap($pattern.Width, $pattern.Height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($j = 0; $j -lt $pattern.Height; $j++) { for ($i = 0; $i -lt $pattern.Width; $i++) {
    $c = $pattern.GetPixel($i, $j); if ($c.A -lt 8) { continue }
    if (-not $all -and $c.GetSaturation() -gt 0.28 -and $c.GetBrightness() -gt 0.12) { $out.SetPixel($i, $j, $c); continue }   # leather, wood: as drawn
    $l = $c.GetBrightness() * $k
    if ($l -gt 0.8) { $l = 0.8 + (1 - [Math]::Exp(-($l - 0.8) * 3)) * 0.18 }    # ease the brightest towards white
    # shadows a little less saturated, as metal is
    $s = [Math]::Min(1.0, $sat * (0.55 + 0.6 * [Math]::Min(1.0, $l / [Math]::Max(0.05, $tone.light))))
    $out.SetPixel($i, $j, (Hsl2Rgb $tone.hue $s ([Math]::Min(1.0, $l)) $c.A))
  } }
  return $out
}
