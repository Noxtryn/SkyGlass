#!/bin/bash
# The film: pictures of film.html and the music cut by music.py in one file. TRACK=<the track, see music.py> film.sh <folder with f-0000.jpg ...> <out.mp4> [quality, 0 best, default 22] [most bits a second, default 4500k]
# Before: ART_FILES=<folder with sb/ (places) and cut/ (cards, cut.py)> python3 render.py "film.html?from=0&to=5202" <folder>; it can be done in parts.
set -e; here=$(dirname "$(readlink -f "$0")"); n=$(ls "$1" | grep -c '^f-.*jpg$'); [ "$n" = 5202 ] || { echo "$n pictures, 5202 expected"; exit 1; }
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT; python3 "$here/music.py" "${TRACK:?the track, see music.py}" "$tmp/score.wav"
ffmpeg -v error -y -framerate 60 -i "$1/f-%04d.jpg" -i "$tmp/score.wav" -vf "scale=out_range=tv:out_color_matrix=bt709,format=yuv420p" -color_range tv -colorspace bt709 -color_primaries bt709 -color_trc bt709 -shortest -c:v libx264 -preset medium -threads ${THREADS:-0} -crf ${3:-22} -maxrate ${4:-4500k} -bufsize 12M -c:a aac -b:a 224k -movflags +faststart "$2"
