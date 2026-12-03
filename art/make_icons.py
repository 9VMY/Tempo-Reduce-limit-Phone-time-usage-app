# Run from the tempo repo folder, with tempo-launcher next to it.
import math, os, sys
from PIL import Image, ImageDraw, ImageFilter
CAT = [
"..X...........X..",
".X.X.........X.X.",
".X..X.......X..X.",
".X...XXXXXXX...X.",
"X...............X",
"X...............X",
"X...EE.....EE...X",
"X...EE.....EE...X",
"X...............X",
"X.BB....N....BB.X",
"X.....M.M.M.....X",
".X.....M.M.....X.",
"..XXXXXXXXXXXXX..",
]
RED=(215,25,33)
def fg(S, ink, bgdots, ring, glow):
    im=Image.new('RGBA',(S,S),(0,0,0,0))
    d=ImageDraw.Draw(im)
    cols,rows=17,13
    pitch=S*0.62/ (cols+1) * 0.62/0.62
    pitch=S*0.40/cols          # cat spans ~40% of the 108dp canvas (inside the safe zone)
    ox=S/2-pitch*(cols-1)/2; oy=S/2-pitch*(rows-1)/2+S*0.01
    r=pitch*0.38
    layer=Image.new('RGBA',(S,S),(0,0,0,0)); ld=ImageDraw.Draw(layer)
    for y,row in enumerate(CAT):
        for x,ch in enumerate(row):
            cx=ox+x*pitch; cy=oy+y*pitch
            if ch=='.':
                if bgdots: d.ellipse((cx-r*0.45,cy-r*0.45,cx+r*0.45,cy+r*0.45),fill=bgdots)
                continue
            col = RED if ch=='N' else ((RED[0],RED[1],RED[2],150) if ch=='B' else ink)
            rr = r*1.15 if ch in 'EN' else r
            ld.ellipse((cx-rr,cy-rr,cx+rr,cy+rr),fill=col)
    if ring:
        n=36; R=S*0.305
        for i in range(n):
            a=math.radians(-90+360*i/n); cx=S/2+math.cos(a)*R; cy=S/2+math.sin(a)*R
            if i==0: col=RED; rr=pitch*0.5
            elif i<=26: col=ink; rr=pitch*0.32
            else: col=bgdots or (ink[0],ink[1],ink[2],60); rr=pitch*0.26
            ld.ellipse((cx-rr,cy-rr,cx+rr,cy+rr),fill=col)
    if glow:
        g=layer.filter(ImageFilter.GaussianBlur(pitch*0.5))
        a=g.split()[3].point(lambda v:int(v*0.55)); g.putalpha(a)
        im=Image.alpha_composite(im,g)
    return Image.alpha_composite(im,layer)
def bg(S, base, dot):
    im=Image.new('RGBA',(S,S),base+(255,))
    ov=Image.new('RGBA',(S,S),(0,0,0,0))
    d=ImageDraw.Draw(ov); step=S/27
    y=step/2
    while y<S:
        x=step/2
        while x<S: d.ellipse((x-S*0.0035,y-S*0.0035,x+S*0.0035,y+S*0.0035),fill=dot); x+=step
        y+=step
    return Image.alpha_composite(im,ov)
def build(outdir, dark, ring, names_round=True):
    base=(0,0,0) if dark else (236,236,233)
    ink=(242,242,242,255) if dark else (14,14,14,255)
    dots=(255,255,255,22) if dark else (0,0,0,18)
    S=1024
    B=bg(S,base,dots); F=fg(S,ink,(255,255,255,26) if dark else (0,0,0,22),ring,dark)
    full=Image.alpha_composite(B,F)
    dens={'mdpi':1,'hdpi':1.5,'xhdpi':2,'xxhdpi':3,'xxxhdpi':4}
    for k,m in dens.items():
        dd=os.path.join(outdir,'res','mipmap-'+k); os.makedirs(dd,exist_ok=True)
        a=int(108*m); B.resize((a,a),Image.LANCZOS).save(os.path.join(dd,'ic_launcher_bg.png'))
        F.resize((a,a),Image.LANCZOS).save(os.path.join(dd,'ic_launcher_fg.png'))
        s=int(48*m)
        # legacy: crop the middle 72/108 (what launchers show), rounded square and circle
        c=full.crop((int(S*18/108),int(S*18/108),int(S*90/108),int(S*90/108))).resize((s*4,s*4),Image.LANCZOS)
        for shape,name in (('sq','ic_launcher.png'),('ci','ic_launcher_round.png')):
            mask=Image.new('L',c.size,0); md=ImageDraw.Draw(mask)
            if shape=='sq': md.rounded_rectangle((0,0,c.size[0]-1,c.size[1]-1),int(c.size[0]*0.24),fill=255)
            else: md.ellipse((0,0,c.size[0]-1,c.size[1]-1),fill=255)
            o=Image.new('RGBA',c.size,(0,0,0,0)); o.paste(c,(0,0),mask)
            o.resize((s,s),Image.LANCZOS).save(os.path.join(dd,name))
    return full
t=build('.',True,True)
l=build('../tempo-launcher',False,False)
os.makedirs('art',exist_ok=True)
t.save('art/tempo_logo_1024.png')
l.save('../tempo-launcher/icon_1024.png')
prev=Image.new('RGB',(1100,560),(30,30,30))
for i,im in enumerate((t,l)):
    m=Image.new('L',(512,512),0); ImageDraw.Draw(m).rounded_rectangle((0,0,511,511),120,fill=255)
    c=im.crop((171,171,853,853)).resize((512,512),Image.LANCZOS)
    prev.paste(c.convert('RGB'),(24+i*552,24),m)
prev.save('art/icons_preview.png')
print('ok')
