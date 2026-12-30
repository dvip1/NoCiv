#!/bin/bash
# The small pictures for #all, of every state in screens/index.js, or only of the screens you name:  make/overview.sh [id …]
cd "$(dirname "$0")/.."; t=$(mktemp -d); mkdir -p overview
mapfile -t r < <(python3 - "$@" <<'P'
import re,sys
s=open('screens/index.js').read()
for i,st in re.findall(r"\{id:'([\w-]+)'.*?states:\{(.*?)\}",s):
    if i in('parts','all') or sys.argv[1:] and i not in sys.argv[1:]: continue
    for k in re.findall(r"(?:^|,)'?([\w/-]*)'?:'",st): print(i+('/'+k if k else ''))
P
)
make/shot.sh "$t" "${r[@]}"; python3 -c "
from PIL import Image;import glob,os
for f in glob.glob('$t/*.png'): Image.open(f).convert('RGB').resize((640,360),Image.LANCZOS).save('overview/'+os.path.basename(f)[:-4]+'.jpg',quality=88)"; ls overview | wc -l; rm -rf "$t"
