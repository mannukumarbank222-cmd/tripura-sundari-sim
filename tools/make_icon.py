from PIL import Image, ImageDraw
import os
R='/workspace/work/train-game/repo/app/src/main/res'
def loco(d, S, ox, oy, sc):
    # sc: size of loco drawing box; draw WDG4G-like front: orange body, blue band, windows, headlights
    def P(x,y): return (ox+x*sc, oy+y*sc)
    # body (front face) trapezoid with rounded top
    d.polygon([P(0.18,0.30),P(0.82,0.30),P(0.90,0.88),P(0.10,0.88)], fill=(242,120,20))
    d.rounded_rectangle([P(0.20,0.18),P(0.80,0.40)], radius=int(0.08*sc), fill=(242,120,20))
    # cab windows
    d.rounded_rectangle([P(0.25,0.24),P(0.47,0.40)], radius=int(0.03*sc), fill=(30,40,60))
    d.rounded_rectangle([P(0.53,0.24),P(0.75,0.40)], radius=int(0.03*sc), fill=(30,40,60))
    d.polygon([P(0.28,0.26),P(0.36,0.26),P(0.30,0.36),P(0.27,0.36)], fill=(120,160,210))
    # blue band
    d.polygon([P(0.14,0.52),P(0.86,0.52),P(0.875,0.64),P(0.125,0.64)], fill=(20,70,170))
    # yellow stripes (safety chevrons) at bottom
    d.polygon([P(0.11,0.78),P(0.89,0.78),P(0.90,0.88),P(0.10,0.88)], fill=(250,210,30))
    for i in range(6):
        x=0.12+i*0.135
        d.polygon([P(x,0.88),P(x+0.06,0.78),P(x+0.11,0.78),P(x+0.05,0.88)], fill=(30,30,30))
    # headlights
    for cx in (0.28,0.72):
        d.ellipse([P(cx-0.06,0.44),P(cx+0.06,0.52)], fill=(255,250,200), outline=(80,80,80))
    d.ellipse([P(0.46,0.19),P(0.54,0.24)], fill=(255,250,200))
    # number
    # buffers / coupler
    d.rectangle([P(0.44,0.88),P(0.56,0.95)], fill=(60,60,60))
    # rails
    d.line([P(0.0,0.97),P(1.0,0.97)], fill=(200,200,210), width=max(1,int(0.025*sc)))
def legacy(size, rnd=False):
    S=size*4
    im=Image.new('RGBA',(S,S),(0,0,0,0)); d=ImageDraw.Draw(im)
    if rnd: d.ellipse([0,0,S-1,S-1], fill=(18,60,140))
    else: d.rounded_rectangle([0,0,S-1,S-1], radius=int(S*0.2), fill=(18,60,140))
    d.ellipse([S*0.1,S*0.62,S*0.9,S*1.15], fill=(40,110,60))
    loco(d,S,S*0.12,S*0.08,S*0.76)
    return im.resize((size,size), Image.LANCZOS)
def fg(size):
    S=size*4
    im=Image.new('RGBA',(S,S),(0,0,0,0)); d=ImageDraw.Draw(im)
    loco(d,S,S*0.22,S*0.18,S*0.56)
    return im.resize((size,size), Image.LANCZOS)
for dens,px in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    o=os.path.join(R,'mipmap-'+dens); os.makedirs(o,exist_ok=True)
    legacy(px).save(os.path.join(o,'ic_launcher.png'))
    legacy(px,True).save(os.path.join(o,'ic_launcher_round.png'))
    fg(int(px*108/48)).save(os.path.join(o,'ic_launcher_fg.png'))
os.makedirs(R+'/mipmap-anydpi-v26',exist_ok=True)
for n in ('ic_launcher','ic_launcher_round'):
    open(R+'/mipmap-anydpi-v26/%s.xml'%n,'w').write('<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n  <background android:drawable="@color/ic_bg"/>\n  <foreground android:drawable="@mipmap/ic_launcher_fg"/>\n</adaptive-icon>\n')
legacy(512).save('/workspace/work/train-game/icon_512.png')
print('ok')
