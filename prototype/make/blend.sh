#!/bin/bash
# Blender without a window, one at a time and with 8 of the 16 threads:  make/blend.sh make/pieces.py -- 48
# Never use the graphics card here (sc.cycles.device='CPU', also don't ask which cards there are): that crashes Blender on this computer.
cd "$(dirname "$0")/.."; exec 9>/tmp/nociv-blender.lock; flock 9; THREADS=${THREADS:-8} nice -n 5 blender -b -P "$@" 2>&1 | grep -iv "^fra:\|^$\|deprecat\|^00:.*render  *|" 
