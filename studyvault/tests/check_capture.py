from PIL import Image
import sys,pathlib,collections
if sys.argv[1]=='bubble':
 im=Image.open(sys.argv[2]).convert('RGB'); w,h=im.size
 # StudyVault bubble is a unique solid green (#176d60). Fixture pixels never have g=255-r and b=96 with r=23,g=109.
 pts=[(x,y) for y in range(h) for x in range(max(0,w//2),w) if im.getpixel((x,y))==(23,109,96)]
 if len(pts)<100: raise SystemExit('Floating button not found')
 print(sum(x for x,y in pts)//len(pts),sum(y for x,y in pts)//len(pts))
elif sys.argv[1]=='compare':
 ref=Image.open(sys.argv[2]).convert('RGB'); directory=pathlib.Path(sys.argv[3]); parts=sorted(directory.glob('*.png'))
 assert len(parts)>2, f'Only {len(parts)} parts'
 y=0
 for p in parts:
  im=Image.open(p).convert('RGB');assert im.width==ref.width,(p,im.size,ref.size)
  assert y+im.height<=ref.height,'Unexpected extra pixels'
  expected=ref.crop((0,y,ref.width,y+im.height))
  assert im.tobytes()==expected.tobytes(),f'Pixel mismatch at {p}, y={y}'
  y+=im.height
 assert y==ref.height,(y,ref.height)
 assert (directory/'status.txt').read_text().startswith('No further movement detected')
 print(f'PASS exact reconstruction: {len(parts)} strips, {ref.width} x {y} pixels')
