#!/bin/bash
# Makes the app's font files from the originals in google/fonts and Nerd Fonts: the letters, weights, features and icons
# the app uses, so they stay small. Symbols that are missing come from the phone's own fonts. Needs fonttools 4.60.1 (4.69.1 made the interface files).
#   tools/fonts.sh <an empty folder for the downloads>
set -euo pipefail
commit=ba5b6e57f9ba58c967fbe54dafb5eaa12fcc77c9
project=$(cd "$(dirname "$0")/.." && pwd)
cd "$1"
# Latin, Greek, Cyrillic, punctuation, currencies, arrows, mathematics, boxes and bars.
letters=U+0000-052F,U+1E00-1FFF,U+2000-209F,U+20A0-20BF,U+2100-22FF,U+2500-25FF,U+FB00-FB06,U+FFFD

# font <name in the app> <path in google/fonts> <range of every axis...>
font() {
  curl -sfL "https://raw.githubusercontent.com/google/fonts/$commit/ofl/$2" -o "$1.full.ttf"
  fonttools varLib.instancer -q "$1.full.ttf" "${@:3}" -o "$1.axes.ttf"
  pyftsubset "$1.axes.ttf" --unicodes="$letters" --layout-features=kern,liga,mark,mkmk,ccmp,locl,lnum,tnum \
    --name-IDs=0,1,2,3,4,5,6,13,14 --no-hinting --output-file="$project/core/designsystem/src/main/res/font/$1.ttf"
}
# The interface font: JetBrains Mono with the Nerd Fonts icons, in its "Propo" form (icons as wide as they are drawn).
nerd=v3.5.1
nerd_sha=04d5e8f903693f9dd13e16f867e994834e681eb3c72c0d337a770dcda09010cf
# The icons of core/designsystem Glyphs.kt; GlyphsTest checks that each is in the files.
icons=U+F002,U+F00C,U+F00D,U+F011,U+F015,U+F021,U+F023,U+F028,U+F02D,U+F02E,U+F03A,U+F03E,U+F042,U+F04B,U+F04C,U+F053,U+F054,U+F065,U+F067,U+F068,U+F070,U+F071,U+F0AC,U+F0CE,U+F112,U+F15C,U+F187,U+F1EA,U+F0885,U+F0886
interface_font() {
  curl -sfL "https://github.com/ryanoasis/nerd-fonts/releases/download/$nerd/JetBrainsMono.tar.xz" -o nerd.tar.xz
  echo "$nerd_sha  nerd.tar.xz" | sha256sum -c --quiet
  tar -xJf nerd.tar.xz OFL.txt
  cp OFL.txt "$project/docs/fonts/jetbrainsmono-nerd-OFL.txt"
  for weight in Regular Medium SemiBold Bold; do
    tar -xJf nerd.tar.xz "JetBrainsMonoNerdFontPropo-$weight.ttf"
    pyftsubset "JetBrainsMonoNerdFontPropo-$weight.ttf" --unicodes="$letters,$icons" --layout-features=kern,liga,mark,mkmk,ccmp,locl,lnum,tnum \
      --name-IDs=0,1,2,3,4,5,6,13,14 --no-hinting --output-file="$project/core/designsystem/src/main/res/font/interface_${weight,,}.ttf"
  done
}
# OpenDyslexic reserves its name: its files stay whole, as they were made.
dyslexic=1824da5c0e41dc3e13ffc7f3a636dcaf695d61b7
whole_dyslexic() {
  local from="https://raw.githubusercontent.com/antijingoist/opendyslexic/$dyslexic"
  for style in Regular Bold Italic Bold-Italic; do
    local name=${style,,}
    curl -sfL "$from/compiled/OpenDyslexic-$style.otf" -o "$project/core/designsystem/src/main/res/font/dyslexic_${name//-/_}.otf"
  done
  curl -sfL "$from/OFL.txt" -o "$project/docs/fonts/opendyslexic-OFL.txt"
}
license() { curl -sfL "https://raw.githubusercontent.com/google/fonts/$commit/ofl/$1/OFL.txt" -o "$project/docs/fonts/$1-OFL.txt"; }

mkdir -p "$project/core/designsystem/src/main/res/font" "$project/docs/fonts"
font literata "literata/Literata%5Bopsz,wght%5D.ttf" opsz=7:72 wght=400:700
font literata_italic "literata/Literata-Italic%5Bopsz,wght%5D.ttf" opsz=18 wght=400:700
font jetbrains_mono "jetbrainsmono/JetBrainsMono%5Bwght%5D.ttf" wght=400:700
font inter "inter/Inter%5Bopsz,wght%5D.ttf" opsz=18 wght=400:700
font inter_italic "inter/Inter-Italic%5Bopsz,wght%5D.ttf" opsz=18 wght=400:700
font atkinson "atkinsonhyperlegiblenext/AtkinsonHyperlegibleNext%5Bwght%5D.ttf" wght=400:700
font atkinson_italic "atkinsonhyperlegiblenext/AtkinsonHyperlegibleNext-Italic%5Bwght%5D.ttf" wght=400:700
license literata; license jetbrainsmono; license inter; license atkinsonhyperlegiblenext
whole_dyslexic
interface_font
