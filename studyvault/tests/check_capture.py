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

elif sys.argv[1]=='preflight':
 import xml.etree.ElementTree as ET,re
 screen=Image.open(sys.argv[2]).convert('RGB')
 ref=Image.open(sys.argv[3]).convert('RGB')
 nodes=ET.parse(sys.argv[4]).getroot().iter('node')
 scroll=next((n for n in nodes if n.attrib.get('class')=='android.widget.ScrollView' and n.attrib.get('scrollable')=='true'),None)
 assert scroll is not None, 'Fixture must be genuinely scrollable'
 x0,y0,x1,y1=map(int,re.findall(r'\d+',scroll.attrib['bounds']))
 assert x1-x0==ref.width and y1-y0>100
 # Exclude the overlay and screen edges; check actual fixture pixels.
 x=x0+ref.width//4
 patch=screen.crop((x,y0+50,x+64,y0+114))
 expected=ref.crop((x-x0,50,x-x0+64,114))
 assert patch.tobytes()==expected.tobytes(),'Reference image is not drawn correctly in test fixture'
 print('PASS fixture preflight: content actually displayed and scrollable')
