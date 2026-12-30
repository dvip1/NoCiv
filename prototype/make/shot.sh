#!/bin/bash
# Pictures of screens without opening a window:  make/shot.sh <folder> map map/unit city/buy …
# SIZE=1280,720 make/shot.sh … for a small window. At most three browsers run at once, whoever starts them.
# It waits until every picture of a screen is loaded, so nothing is missing.
out="$(realpath -m "$1")"; shift; cd "$(dirname "$0")/.."; mkdir -p "$out"
n=$(( $# > 12 ? 3 : $# > 4 ? 2 : 1 ))
for ((i=0;i<n;i++)); do p=(); for ((j=i+1;j<=$#;j+=n)); do p+=("${!j}"); done; python3 make/look.py --shots "$out" "${p[@]}" & done; wait
