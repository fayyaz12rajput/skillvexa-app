from PIL import Image
from collections import deque
import sys
src, dst = sys.argv[1], sys.argv[2]
im = Image.open(src).convert('RGBA')
w,h = im.size
px = im.load()
# flood fill near-white connected to border -> transparent, feather edge
seen = bytearray(w*h)
q = deque()
def near_white(x,y):
    r,g,b,a = px[x,y]
    return r>242 and g>242 and b>242
for x in range(w):
    for y in (0,h-1):
        if near_white(x,y) and not seen[y*w+x]: seen[y*w+x]=1; q.append((x,y))
for y in range(h):
    for x in (0,w-1):
        if near_white(x,y) and not seen[y*w+x]: seen[y*w+x]=1; q.append((x,y))
while q:
    x,y = q.popleft()
    r,g,b,a = px[x,y]
    # alpha by distance from white for soft edge
    d = 255 - min(r,g,b)
    alpha = 0 if d < 8 else min(255, d*10)
    px[x,y] = (r,g,b,alpha)
    for nx,ny in ((x+1,y),(x-1,y),(x,y+1),(x,y-1)):
        if 0<=nx<w and 0<=ny<h and not seen[ny*w+nx] and near_white(nx,ny):
            seen[ny*w+nx]=1; q.append((nx,ny))
im.save(dst)
print(dst, im.size)
