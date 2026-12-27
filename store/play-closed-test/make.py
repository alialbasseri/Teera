from PIL import Image, ImageDraw, ImageFilter
import math
W,H,FPS=1920,1080,30
S='/mnt/project-files/teera-store/play-closed-test/'
def bg():
    im=Image.new('RGB',(W,H)); d=ImageDraw.Draw(im)
    for y in range(H):
        t=y/H; a=(0x55,0x37,0x1F); b=(0x1E,0x13,0x09)
        d.line([(0,y),(W,y)],fill=tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3)))
    return im
BG=bg()
feat=Image.open(S+'feature-C-home.png').convert('RGB')
def phone(path,h=880):
    im=Image.open(path).convert('RGB'); w=int(im.width*h/im.height); im=im.resize((w,h),Image.LANCZOS)
    r=36; m=Image.new('L',(w,h),0); ImageDraw.Draw(m).rounded_rectangle([0,0,w-1,h-1],r,fill=255)
    fr=Image.new('RGBA',(w+12,h+12),(0,0,0,0)); ImageDraw.Draw(fr).rounded_rectangle([0,0,w+11,h+11],r+6,fill=(0xC4,0x92,0x3F,255))
    fr.paste(im,(6,6),m); return fr
P=[phone(S+'screenshots/'+f) for f in ['1-table-ar.png','2-home-ar.png','3-shop-ar.png','4-quests-ar.png','5-profile-ar.png','6-rules-ar.png']]
def ease(t): return 0.5-0.5*math.cos(math.pi*max(0,min(1,t)))
def feat_frame(t,dur):
    s=1.0+0.05*(t/dur); w=int(W*s*0.92); h=int(feat.height*w/feat.width)
    im=BG.copy(); im.paste(feat.resize((w,h),Image.LANCZOS),((W-w)//2,(H-h)//2)); return im
def shadow(im,ph,x,y):
    sh=Image.new('RGBA',ph.size,(0,0,0,0)); ImageDraw.Draw(sh).rounded_rectangle([0,0,ph.width-1,ph.height-1],40,fill=(0,0,0,150))
    sh=sh.filter(ImageFilter.GaussianBlur(18)); im.paste(sh,(x+14,y+20),sh); im.paste(ph,(x,y),ph)
def pair_frame(a,b,t,dur):
    e=ease(t/0.8); drift=int(20*t/dur)
    im=BG.copy(); gap=120; tw=a.width+b.width+gap; x0=(W-tw)//2; y=(H-a.height)//2
    shadow(im,a,x0-int((1-e)*300)+drift,y); shadow(im,b,x0+a.width+gap+int((1-e)*300)-drift,y); return im
scenes=[('f',3.0,None)]+[('p',3.5,(P[i],P[i+1])) for i in (0,2,4)]+[('f',3.0,None)]
frames=[]
for k,dur,arg in scenes:
    n=int(dur*FPS); frames.append([feat_frame(i/FPS,dur) if k=='f' else pair_frame(arg[0],arg[1],i/FPS,dur) for i in range(n)])
X=int(0.5*FPS); idx=0
out=[]
for si,fr in enumerate(frames):
    for i,f in enumerate(fr):
        if si>0 and i<X:
            prev=frames[si-1][-1]; f=Image.blend(prev,f,i/X)
        out.append(f)
for i,f in enumerate(out): f.save('/home/user/vid/frames/%04d.png'%i)
print(len(out))
