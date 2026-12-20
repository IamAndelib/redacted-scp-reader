#!/bin/bash
# Makes the app's font files from the originals in google/fonts: the letters, weights and features the app uses, so they
# stay small. Symbols that are missing come from the phone's own fonts. Needs fonttools 4.60.1.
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
license() { curl -sfL "https://raw.githubusercontent.com/google/fonts/$commit/ofl/$1/OFL.txt" -o "$project/docs/fonts/$1-OFL.txt"; }

mkdir -p "$project/core/designsystem/src/main/res/font" "$project/docs/fonts"
font literata "literata/Literata%5Bopsz,wght%5D.ttf" opsz=7:72 wght=400:700
font literata_italic "literata/Literata-Italic%5Bopsz,wght%5D.ttf" opsz=18 wght=400:700
font inter "inter/Inter%5Bopsz,wght%5D.ttf" opsz=14 wght=400:700
font jetbrains_mono "jetbrainsmono/JetBrainsMono%5Bwght%5D.ttf" wght=400:700
license literata; license inter; license jetbrainsmono
