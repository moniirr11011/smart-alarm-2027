import sys,subprocess
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.boundsPen import BoundsPen
import math
F=TTFont('app/src/main/res/font/sora_bold.ttf'); gs=F.getGlyphSet(); cm=F.getBestCmap()
def text(t,cx,cy,w):
    x=0; pos=[]
    for c in t: g=cm[ord(c)]; pos.append((g,x)); x+=gs[g].width-18
    bp=BoundsPen(gs)
    for g,o in pos: gs[g].draw(TransformPen(bp,(1,0,0,1,o,0)))
    x0,y0,x1,y1=bp.bounds; s=w/(x1-x0); p=SVGPathPen(gs,ntos=lambda v:f'{v:.2f}'.rstrip('0').rstrip('.'))
    for g,o in pos: gs[g].draw(TransformPen(p,(s,0,0,-s,cx+(o-(x0+x1)/2)*s,cy+(y0+y1)/2*s)))
    return p.getCommands()
def circ(x,y,r): return f'M{x-r},{y}a{r},{r} 0 1,0 {2*r},0a{r},{r} 0 1,0 {-2*r},0z'
D2027=text('2027',54,58.5,50)
def bell(s):
    cx,cy=54+s*19,28.5; a=math.radians(s*40); c,q=math.cos(a),math.sin(a); r=9.5
    p=lambda u,v:(cx+u*c-v*q, cy+u*q+v*c); A=p(-r,2.5);B=p(r,2.5)
    return f'M{A[0]:.2f},{A[1]:.2f}A{r},{r} 0 0,1 {B[0]:.2f},{B[1]:.2f}z'
BELLS=bell(-1)+bell(1)
RAYS=''.join((lambda a:f'M{54+36*math.cos(a):.2f},{58+36*math.sin(a):.2f}L{54+36*math.cos(a):.2f},{58+36*math.sin(a):.2f}')(0) for _ in [0])
FEET='M36,81L31.5,87M72,81L76.5,87'
# foreground: amber clock ring + bells, white disc, huge navy 2027 with hands dot
layers=[('fill',BELLS,'#FFB53D'),('stroke',FEET,'#FFB53D',5),('fill',circ(54,58,31),'#FFB53D'),('fill',circ(54,58,27.6),'#FFFFFF'),
 ('stroke','M54,34.5v4M54,77.5v4','#FF6B4A',2.6),('fill',D2027,'#1B1464')]
def vec(ls,p,mono=False):
    o='<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108"><group android:pivotX="54" android:pivotY="55" android:scaleX="0.88" android:scaleY="0.88">'
    for l in ls:
        c='#FFFFFFFF' if mono else l[2]
        o+=f'<path android:fillColor="{c}" android:pathData="{l[1]}"/>' if l[0]=='fill' else f'<path android:strokeColor="{c}" android:strokeWidth="{l[3]}" android:strokeLineCap="round" android:pathData="{l[1]}"/>'
    open(p,'w').write(o+'</group></vector>')
R='app/src/main/res/'
vec(layers,R+'drawable/ic_launcher_fg.xml')
vec([('fill',BELLS,''),('stroke',FEET,'',5),('stroke',circ(54,58,29),'',3.5),('fill',text('2027',54,58.5,44),'')],R+'drawable/ic_launcher_mono.xml',True)
def svgl(ls): return ''.join(f'<path fill="{l[2]}" d="{l[1]}"/>' if l[0]=='fill' else f'<path fill="none" stroke="{l[2]}" stroke-width="{l[3]}" stroke-linecap="round" d="{l[1]}"/>' for l in ls)
bg='<defs><linearGradient id="g" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#1B1464"/><stop offset=".62" stop-color="#5B2A9D"/><stop offset="1" stop-color="#FF6B4A"/></linearGradient></defs><rect width="108" height="108" fill="url(#g)"/>'
open('store/icon.svg','w').write(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="14 14 80 80">{bg}{svgl(layers)}</svg>')
subprocess.run(['rsvg-convert','-w','512','-h','512','store/icon.svg','-o','store/icon-512.png'],check=True)
T1=text('Smart Alarm',318,72,250); T2=text('2027',318,140,250)
open('store/feature.svg','w').write(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 250">{bg.replace("108","512").replace(chr(34)+"512"+chr(34)+" fill","\"250\" fill",1) if 0 else bg.replace("<rect width=\"108\" height=\"108\"","<rect width=\"512\" height=\"250\"")}<g transform="translate(-6,14) scale(1.95)">{svgl(layers)}</g><path fill="#FFFFFF" d="{T1}"/><path fill="#FFB53D" d="{T2}"/></svg>')
subprocess.run(['rsvg-convert','-w','1024','-h','500','store/feature.svg','-o','store/feature-1024x500.png'],check=True)
