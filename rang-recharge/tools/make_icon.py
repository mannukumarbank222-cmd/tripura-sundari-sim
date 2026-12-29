from PIL import Image, ImageDraw
import os
R=os.path.join(os.path.dirname(__file__),'..','app','src','main','res')
def art(d,S,ox,oy,sc):
    P=lambda x,y:(ox+x*sc,oy+y*sc)
    # phone body
    d.rounded_rectangle([P(0.28,0.10),P(0.72,0.90)],radius=int(0.08*sc),fill=(255,255,255))
    d.rounded_rectangle([P(0.32,0.18),P(0.68,0.78)],radius=int(0.03*sc),fill=(30,91,216))
    d.ellipse([P(0.47,0.81),P(0.53,0.87)],fill=(30,91,216))
    # lightning bolt
    d.polygon([P(0.53,0.22),P(0.38,0.50),P(0.49,0.50),P(0.44,0.74),P(0.62,0.42),P(0.51,0.42),P(0.58,0.22)],fill=(255,196,0))
def bg(d,S,rnd):
    for i in range(S):
        t=i/S; c=(int(13+(30-13)*t),int(44+(91-44)*t),int(138+(216-138)*t))
        d.line([(0,i),(S,i)],fill=c)
def legacy(size,rnd=False):
    S=size*4
    base=Image.new('RGBA',(S,S),(0,0,0,0)); g=Image.new('RGBA',(S,S)); bg(ImageDraw.Draw(g),S,rnd)
    m=Image.new('L',(S,S),0); md=ImageDraw.Draw(m)
    if rnd: md.ellipse([0,0,S-1,S-1],fill=255)
    else: md.rounded_rectangle([0,0,S-1,S-1],radius=int(S*0.22),fill=255)
    base.paste(g,(0,0),m); art(ImageDraw.Draw(base),S,S*0.1,S*0.1,S*0.8)
    return base.resize((size,size),Image.LANCZOS)
def fg(size):
    S=size*4; im=Image.new('RGBA',(S,S),(0,0,0,0)); art(ImageDraw.Draw(im),S,S*0.25,S*0.25,S*0.5)
    return im.resize((size,size),Image.LANCZOS)
for dn,s in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    p=os.path.join(R,'mipmap-'+dn); os.makedirs(p,exist_ok=True)
    legacy(s).save(p+'/ic_launcher.png'); legacy(s,True).save(p+'/ic_launcher_round.png')
    fg(int(s*108/48)).save(p+'/ic_launcher_fg.png')
p=os.path.join(R,'mipmap-anydpi-v26'); os.makedirs(p,exist_ok=True)
x='<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n<background android:drawable="@color/ic_bg"/>\n<foreground android:drawable="@mipmap/ic_launcher_fg"/>\n</adaptive-icon>\n'
open(p+'/ic_launcher.xml','w').write(x); open(p+'/ic_launcher_round.xml','w').write(x)
open(os.path.join(R,'values','colors.xml'),'w').write('<resources><color name="ic_bg">#1E5BD8</color></resources>\n')
legacy(512).save(os.path.join(os.path.dirname(__file__),'icon_512.png'))
