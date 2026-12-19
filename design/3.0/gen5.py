import sys; sys.path.insert(0,'/home/claude/tm')
import gen4 as g
import random, math
P=g.P; W,H=g.W,g.H
random.seed(7)
def snow(n=60,h=H,big=False):
    s=f'<svg aria-hidden="true" width="{W}" height="{h}" viewBox="0 0 {W} {h}" style="position:absolute;inset:0;pointer-events:none">'
    for i in range(n):
        x=random.uniform(0,W); y=random.uniform(0,h); r=random.choice([1,1.3,1.6,2,2.6]) if not big else random.uniform(1.5,3.5)
        s+=f'<circle cx="{x:.0f}" cy="{y:.0f}" r="{r}" fill="#fff" fill-opacity="{random.uniform(.35,.85):.2f}"/>'
    return s+'</svg>\n'
def garland(y=8,n=9):
    s=f'<svg aria-hidden="true" width="{W}" height="56" viewBox="0 0 {W} 56" style="position:absolute;top:{y}px;left:0">'
    seg=W/n
    d='M-4 4 '+' '.join(f'Q {i*seg+seg/2:.1f} 22 {(i+1)*seg:.1f} 4' for i in range(n))
    s+=f'<path d="{d}" fill="none" stroke="#14201A" stroke-width="2.2"/><path d="{d}" fill="none" stroke="#3B5446" stroke-width=".8"/>'
    cols=['#FFC94A','#FF5A4E','#5FD0FF','#7BE08A','#FF8AD0']
    k=0
    for i in range(n):
        for t in (.28,.72):
            x=i*seg+seg*t; yy=4+18*(1-(2*t-1)**2)*.95
            c=cols[k%5]; k+=1
            s+=f'<g transform="translate({x:.1f} {yy:.1f}) rotate({(t-.5)*30:.0f})"><circle cx="0" cy="12" r="10" fill="{c}" fill-opacity=".22"/><rect x="-2.6" y="0" width="5.2" height="4.5" rx="1" fill="#55605A"/><path d="M-3.6 4.5 Q-4.6 10 0 15 Q4.6 10 3.6 4.5Z" fill="{c}"/><ellipse cx="-1.2" cy="8" rx="1" ry="2.2" fill="#fff" fill-opacity=".7"/></g>'
    return s+'</svg>\n'
FROST='<div aria-hidden="true" style="position:absolute;inset:0;pointer-events:none;background:radial-gradient(120% 60% at 50% -10%,#DDEBFF33,#0000 55%),radial-gradient(60% 40% at 0% 100%,#DDEBFF2E,#0000 70%),radial-gradient(60% 40% at 100% 100%,#DDEBFF2E,#0000 70%)"></div>\n'
_cap=[0]
def _smooth(pts):
    d=f'M{pts[0][0]:.1f} {pts[0][1]:.1f} '
    for i in range(len(pts)-1):
        p0=pts[i-1] if i>0 else pts[i]; p1=pts[i]; p2=pts[i+1]; p3=pts[i+2] if i+2<len(pts) else p2
        c1=(p1[0]+(p2[0]-p0[0])/6,p1[1]+(p2[1]-p0[1])/6); c2=(p2[0]-(p3[0]-p1[0])/6,p2[1]-(p3[1]-p1[1])/6)
        d+=f'C{c1[0]:.1f} {c1[1]:.1f} {c2[0]:.1f} {c2[1]:.1f} {p2[0]:.1f} {p2[1]:.1f} '
    return d
def _snowpath(top_pts, bottom_pts):
    return _smooth(top_pts)+' L'+' L'.join(f'{x:.1f} {y:.1f}' for x,y in bottom_pts)+' Z'
def _snowdefs(uid):
    return f'<defs><linearGradient id="{uid}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#FFFFFF"/><stop offset=".55" stop-color="#F3F8FF"/><stop offset="1" stop-color="#C9DAF0"/></linearGradient></defs>'
def snowcap(left,top,width,th=10):
    """smooth snow drift resting on a straight edge at y=top+th"""
    _cap[0]+=1; uid=f'sc{_cap[0]}'
    r=random.Random(width*13+left); ph=r.uniform(0,6); ph2=r.uniform(0,6)
    base=th; n=28; pts=[]
    for i in range(n+1):
        t=i/n; env=math.sin(math.pi*t)**.55
        bump=.78+.14*math.sin(t*9+ph)+.08*math.sin(t*23+ph2)
        pts.append((t*width, base-th*env*bump))
    bottom=[(width,base)]
    for k in sorted([r.uniform(.25,.4),r.uniform(.62,.78)],reverse=True):
        x=k*width; w=3.5; h=3+r.uniform(0,2.5)
        bottom+= [(x+w,base),(x+w*.4,base+h*.8),(x,base+h),(x-w*.4,base+h*.8),(x-w,base)]
    bottom.append((0,base))
    d=_snowpath(pts,bottom)
    return f"""<svg aria-hidden="true" width="{width}" height="{th+8}" viewBox="0 0 {width} {th+8}" style="position:absolute;left:{left}px;top:{top}px;overflow:visible;filter:drop-shadow(0 1.5px 1.5px #0006)">{_snowdefs(uid)}<path d="{d}" fill="url(#{uid})"/><path d="{_smooth(pts)}" fill="none" stroke="#fff" stroke-width="1"/></svg>"""
def snowarc(cx,cy,R,a1=205,a2=335,th=9):
    """snow lying on top of a circle (page coords)"""
    _cap[0]+=1; uid=f'sc{_cap[0]}'
    n=24; outer=[]; inner=[]
    for i in range(n+1):
        t=i/n; a=math.radians(a1+(a2-a1)*t); env=math.sin(math.pi*t)**.6
        rr=R+th*env*(.85+.15*math.sin(t*11))
        outer.append((cx+rr*math.cos(a),cy+rr*math.sin(a)))
        inner.append((cx+R*math.cos(a),cy+R*math.sin(a)))
    d=_smooth(outer)+' L'+' L'.join(f'{x:.1f} {y:.1f}' for x,y in reversed(inner))+' Z'
    return f'<svg aria-hidden="true" width="{W}" height="{H}" viewBox="0 0 {W} {H}" style="position:absolute;left:0;top:0;pointer-events:none;overflow:visible;filter:drop-shadow(0 1.5px 1.5px #0006)">{_snowdefs(uid)}<path d="{d}" fill="url(#{uid})"/><path d="{_smooth(outer)}" fill="none" stroke="#fff" stroke-width="1"/></svg>'
def falling(n=46,top=0,h=H,seed=3):
    r=random.Random(seed)
    s=f'<svg aria-hidden="true" width="{W}" height="{h}" viewBox="0 0 {W} {h}" style="position:absolute;left:0;top:{top}px;pointer-events:none;overflow:hidden"><style>@keyframes fall{{from{{transform:translateY(-20px)}}to{{transform:translateY({h+20}px)}}}}@keyframes sway{{0%,100%{{transform:translateX(-6px)}}50%{{transform:translateX(6px)}}}}@media (prefers-reduced-motion:reduce){{.fl,.sw{{animation:none!important}}}}</style>'
    for i in range(n):
        x=r.uniform(0,W); rad=r.choice([1.2,1.6,2,2.4,3]); dur=r.uniform(7,16)*(3.2/ (rad+1)); dl=-r.uniform(0,dur)
        s+=f'<g class="fl" style="animation:fall {dur:.1f}s linear {dl:.1f}s infinite"><g class="sw" style="animation:sway {r.uniform(2.5,5):.1f}s ease-in-out {-r.uniform(0,4):.1f}s infinite"><circle cx="{x:.0f}" cy="0" r="{rad}" fill="#fff" fill-opacity="{r.uniform(.5,.95):.2f}"/></g></g>'
    return s+'</svg>\n'
# --- Winter home: reuse Home3 with overlays
home=(P/'Home3.dc.html').read_text()
home=home.replace('<title>طيرة: الرئيسية المرتبة</title>','<title>ثيم الشتاء: الرئيسية</title>')
home=home.replace('background:linear-gradient(180deg,#55371F 0%,#3A2616 55%,#1E1309 100%)','background:linear-gradient(180deg,#4A3A33 0%,#33261F 55%,#17110D 100%)')
home=home.replace('#FFC46B4D 0%,#FFC46B14 45%','#BFD9FF40 0%,#BFD9FF12 45%')
# insert garland+snow after DIM
anchor=g.TROPHY
home=home.replace(anchor, FROST+garland(-4)+anchor,1)
# snowcap on logo + play button + santa hat on avatar
home=home.replace('<span style="font-size:23px;font-weight:700">العب ويا ناس</span>','<span style="font-size:23px;font-weight:700">العب ويا ناس</span>',1)
home=home.replace('<a href="#" style="position:absolute;top:388px','<div style="position:absolute;top:376px;left:34px;z-index:2">'+snowcap(0,2,322,10)+'</div>\n<a href="#" style="position:absolute;top:388px',1)
hat='<svg aria-hidden="true" width="40" height="34" viewBox="0 0 40 34" style="position:absolute;top:-20px;right:-10px;transform:rotate(18deg)"><path d="M4 26 Q14 2 30 6 Q36 8 38 18 L30 14 Q22 12 18 26Z" fill="#C0302A"/><rect x="2" y="23" width="22" height="8" rx="4" fill="#FBFDFF"/><circle cx="37" cy="19" r="4" fill="#FBFDFF"/></svg>'
home=home.replace('<span style="position:absolute;bottom:-3px;left:-5px;min-width:20px',hat+'<span style="position:absolute;bottom:-3px;left:-5px;min-width:20px',1)
# winter frame: icy ring instead of gold on avatar
home=home.replace('background:conic-gradient(from 30deg,#FFF0C2,#C99A45,#FFF8DD,#A67C2E,#FFF0C2)','background:conic-gradient(from 30deg,#FFFFFF,#9CC4FF,#E8F3FF,#5E8FD6,#FFFFFF)',1)
# event banner bigger message
home=home.replace('<b>موسم الشتاء</b> · اربح 10 ألعاب وخذ إطار الثلج','<b>باقي على راس السنة</b> 12 يوم · 7 ساعات')
NAVSNOW='<div aria-hidden="true" style="position:absolute;left:0;top:0;pointer-events:none">'+snowcap(44,759,108,9)+snowcap(238,759,108,9)+snowarc(195,775,34.5,212,328,8)+'</div>'
home=home.replace(g.TAIL,falling(40)+NAVSNOW+g.TAIL)
(P/'WinterHome.dc.html').write_text(home)

# --- Winter table
def seat(cx,cy,name,col,team,turn=False):
    ring='box-shadow:0 0 0 3px #FFD36B,0 0 18px #FFD36B' if turn else 'box-shadow:0 3px 8px #000A'
    return f"""<div style="position:absolute;left:{cx-40}px;top:{cy-26}px;width:80px;display:flex;flex-direction:column;align-items:center;gap:3px">
<span style="width:48px;height:48px;border-radius:50%;background:radial-gradient(circle at 35% 30%,{col},#0B1830 150%);border:2px solid #E8F3FF;{ring};display:flex;align-items:center;justify-content:center;font-weight:700;font-size:19px;color:#FBFDFF">{name[0]}</span>
<span style="font-size:12.5px;font-weight:700;line-height:1;color:#FBF6EC;text-shadow:0 1px 2px #000">{name}</span><span style="font-size:10.5px;line-height:1;color:{'#9FE3B0' if team in ('شريكك','فريق عمر') else '#FFB3A8'}">{team}</span></div>"""
TW,TH=24,48
def tv(a,b,cx,cy): return f'<g filter="url(#sh)" transform="translate({cx-TW/2} {cy-TH/2})">{g.tile_svg(a,b,TW,TH)}</g>'
def th(a,b,cx,cy): return f'<g filter="url(#sh)" transform="rotate(-90 {cx} {cy}) translate({cx-TW/2} {cy-TH/2})">{g.tile_svg(a,b,TW,TH)}</g>'
CX,CY=195,354
chain=tv(6,6,CX,CY)
chain+=th(5,6,CX+TW/2+TH/2+1,CY)
chain+=th(6,2,CX-TW/2-TH/2-1,CY)
chain+=tv(4,6,CX,CY-TH-1)+tv(1,4,CX,CY-TH*2-2)
chain+=tv(6,3,CX,CY+TH+1)+tv(3,0,CX,CY+TH*2+2)
board=f'<svg aria-hidden="true" width="{W}" height="{H}" viewBox="0 0 {W} {H}" style="position:absolute;left:0;top:0">{g.DEFS}{chain}</svg>'
hand=''.join(f'<div style="width:46px;height:90px;filter:drop-shadow(0 4px 3px #0009)"><svg aria-hidden="true" width="46" height="90" viewBox="0 0 46 90">{g.DEFS}{g.tile_svg(a,b,46,90)}</svg></div>' for a,b in [(2,5),(1,1),(0,3),(4,6),(5,5),(2,2)])
RAIL='background:linear-gradient(160deg,#F4F8FF 0%,#B9CCE6 18%,#6F8DB8 50%,#3A557F 82%,#22385A 100%);box-shadow:0 14px 28px #000D,inset 0 2px 0 #FFFFFFAA,inset 0 -3px 0 #16284299,inset 2px 0 0 #FFFFFF44,inset -2px 0 0 #0000004D'
FELT='background:radial-gradient(70% 45% at 50% 30%,#2A6EA8 0%,#165286 40%,#0D3863 75%,#071F3A 100%);box-shadow:inset 0 0 0 1.5px #C9A24E,inset 0 0 0 5px #0A223E,inset 0 0 0 6px #E8F3FF33,inset 0 8px 26px #000B,inset 0 -6px 20px #0008'

def _corner(x,y,sx,sy):
    return f'<g transform="translate({x} {y}) scale({sx} {sy})" fill="none" stroke="#E2B865" stroke-width="1.2" stroke-linecap="round"><path d="M0 26 Q0 0 26 0"/><path d="M6 26 Q6 6 26 6" stroke-opacity=".6"/><circle cx="10" cy="10" r="2.2" fill="#E2B865" stroke="none"/><path d="M14 2 q4 4 0 8 M2 14 q4 4 8 0"/></g>'
def _frost(x,y,sx,sy):
    r=random.Random(int(x*3+y))
    p=''
    for i in range(7):
        ang=r.uniform(5,85); L=r.uniform(26,58)
        ex=math.cos(math.radians(ang))*L; ey=math.sin(math.radians(ang))*L
        p+=f'M0 0 L{ex:.1f} {ey:.1f} '
        for k in (.4,.7):
            bx,by=ex*k,ey*k; l2=L*.22
            for d in (-35,35):
                a2=math.radians(ang+d); p+=f'M{bx:.1f} {by:.1f} l{math.cos(a2)*l2:.1f} {math.sin(a2)*l2:.1f} '
    return f'<g transform="translate({x} {y}) scale({sx} {sy})"><circle r="70" fill="url(#frostg)"/><path d="{p}" stroke="#F4F9FF" stroke-opacity=".55" stroke-width=".9" fill="none" stroke-linecap="round"/></g>'
FW,FH=336,510
FELTSVG=f"""<svg aria-hidden="true" width="100%" height="100%" viewBox="0 0 {FW} {FH}" preserveAspectRatio="none" style="position:absolute;inset:0">
<defs><filter id="felt" x="0" y="0" width="100%" height="100%"><feTurbulence type="fractalNoise" baseFrequency=".9" numOctaves="2" seed="4"/><feColorMatrix values="0 0 0 0 1  0 0 0 0 1  0 0 0 0 1  0 0 0 .09 0"/></filter>
<radialGradient id="frostg"><stop offset="0" stop-color="#EAF4FF" stop-opacity=".35"/><stop offset="1" stop-color="#EAF4FF" stop-opacity="0"/></radialGradient>
<radialGradient id="lamp" cx=".5" cy=".42" r=".6"><stop offset="0" stop-color="#BFE0FF" stop-opacity=".22"/><stop offset="1" stop-color="#BFE0FF" stop-opacity="0"/></radialGradient></defs>
<rect width="{FW}" height="{FH}" filter="url(#felt)"/>
<rect width="{FW}" height="{FH}" fill="url(#lamp)"/>
<rect x="12" y="12" width="{FW-24}" height="{FH-24}" rx="12" fill="none" stroke="#E2B865" stroke-opacity=".75" stroke-width="1.2"/>
<rect x="17" y="17" width="{FW-34}" height="{FH-34}" rx="9" fill="none" stroke="#E8F3FF" stroke-opacity=".35" stroke-width="1" stroke-dasharray="4 4"/>
{_corner(22,22,1,1)}{_corner(FW-22,22,-1,1)}{_corner(22,FH-22,1,-1)}{_corner(FW-22,FH-22,-1,-1)}
<g opacity=".10" transform="translate({FW/2} {FH*.52})">{''.join(f'<ellipse cx="0" cy="-52" rx="11" ry="40" fill="#F0D79A" transform="rotate({i*30})"/>' for i in range(12))}<circle r="16" fill="#F0D79A"/></g>
{_frost(0,0,1,1)}{_frost(FW,0,-1,1)}{_frost(0,FH,1,-1)}{_frost(FW,FH,-1,-1)}
</svg>"""
table=g.head('ثيم الشتاء: الطاولة').replace('background:linear-gradient(180deg,#55371F 0%,#3A2616 55%,#1E1309 100%)','background:radial-gradient(120% 70% at 50% 40%,#1A2C4A,#0B1830 70%)')+f"""<div style="position:absolute;top:12px;left:32px;right:32px;height:54px;border-radius:18px;{RAIL};padding:4px;box-sizing:border-box">
<div style="width:100%;height:100%;border-radius:14px;background:linear-gradient(180deg,#0F2747,#081831);box-shadow:inset 0 0 0 1px #C9A24E,inset 0 3px 8px #000A;display:grid;grid-template-columns:1fr 84px 1fr;align-items:center">
<div style="display:flex;flex-direction:column;align-items:center;gap:2px"><span style="font-size:11px;color:#9FE3B0;line-height:1">فريقك</span><span style="font-size:21px;font-weight:700;color:#FFFFFF;line-height:1">37</span></div>
<div></div>
<div style="display:flex;flex-direction:column;align-items:center;gap:2px"><span style="font-size:11px;color:#FFB3A8;line-height:1">خصمك</span><span style="font-size:21px;font-weight:700;color:#FFFFFF;line-height:1">112</span></div>
</div></div>
<div style="position:absolute;top:6px;left:159px;width:72px;height:72px;border-radius:50%;background:conic-gradient(from 20deg,#FFF0C2,#C99A45,#FFF8DD,#A67C2E,#FFF0C2);padding:4px;box-sizing:border-box;box-shadow:0 6px 14px #000C;z-index:2">
<div style="width:100%;height:100%;border-radius:50%;background:radial-gradient(circle at 40% 30%,#1E4A86,#0A1E3C);display:flex;flex-direction:column;align-items:center;justify-content:center;box-shadow:inset 0 2px 6px #000A"><span style="font-size:10px;color:#E8D3A0;line-height:1">الهدف</span><span style="font-size:22px;font-weight:700;color:#FFE9A8;line-height:1.05">201</span></div></div>
<div style="position:absolute;top:68px;left:163px;width:64px;height:20px;border-radius:10px;background:linear-gradient(180deg,#FFF0C2,#C99A45);color:#2E1C0C;font-size:11.5px;font-weight:700;display:flex;align-items:center;justify-content:center;z-index:3;box-shadow:0 3px 6px #000A">گيم 4</div>
<div style="position:absolute;top:86px;left:14px;right:14px;height:536px;border-radius:30px;{RAIL};padding:13px;box-sizing:border-box">
<div style="position:relative;width:100%;height:100%;border-radius:19px;overflow:hidden;{FELT}">
{FELTSVG}</div></div>
<div aria-hidden="true" style="position:absolute;left:0;top:0">{snowcap(40,76,104,10)}{snowcap(246,76,104,10)}</div>
{board}
{falling(36,seed=5)}{seat(195,146,'عمر','#1A6B3C','شريكك')}{seat(62,354,'نور','#7E2430','خصمك',True)}{seat(328,354,'سارة','#1E3F73','خصمك')}
<div style="position:absolute;left:10px;right:10px;top:634px;bottom:12px;border-radius:26px;{RAIL};padding:9px;box-sizing:border-box">
<div style="position:relative;width:100%;height:100%;border-radius:18px;overflow:hidden;background:radial-gradient(90% 80% at 50% 20%,#173E6A,#0A2240 70%,#061631);box-shadow:inset 0 0 0 1.2px #C9A24E,inset 0 6px 16px #000B">
<div style="display:flex;align-items:center;gap:6px;padding:9px 10px 0">
<span style="display:flex;align-items:center;gap:7px;height:30px;padding:0 10px;flex:none;border-radius:15px;background:linear-gradient(180deg,#FFE9A8,#E2B865);color:#2E1C0C;font-size:13px;font-weight:700;box-shadow:0 0 14px #FFD36B88"><span style="width:7px;height:7px;border-radius:50%;background:#7E2430"></span>دور نور</span>
<span style="flex:1"></span>
<button aria-label="المايك: اضغط وتكلّم" style="width:40px;height:40px;flex:none;border-radius:50%;border:none;padding:3px;background:conic-gradient(from 20deg,#FFF0C2,#C99A45,#FFF8DD,#A67C2E,#FFF0C2);box-shadow:0 3px 8px #000A;display:flex"><span style="flex:1;border-radius:50%;background:radial-gradient(circle at 40% 30%,#1E4A86,#0A1E3C);display:flex;align-items:center;justify-content:center"><svg aria-hidden="true" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#F0D79A" stroke-width="1.9" stroke-linecap="round"><path d="M12 3a3 3 0 0 0-3 3v6a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3zM5 11a7 7 0 0 0 14 0M12 18v3"/></svg></span></button>
<button aria-label="صوت اللاعبين: اضغط حتى تكتمهم" style="width:40px;height:40px;flex:none;border-radius:50%;border:none;padding:3px;background:conic-gradient(from 20deg,#FFF0C2,#C99A45,#FFF8DD,#A67C2E,#FFF0C2);box-shadow:0 3px 8px #000A;display:flex"><span style="flex:1;border-radius:50%;background:radial-gradient(circle at 40% 30%,#1E4A86,#0A1E3C);display:flex;align-items:center;justify-content:center"><svg aria-hidden="true" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#F0D79A" stroke-width="1.9" stroke-linecap="round"><path d="M4 10v4h4l5 4V6L8 10zM16 9a4 4 0 0 1 0 6M18.5 6.5a8 8 0 0 1 0 11"/></svg></span></button>
<button aria-label="الشات" style="width:40px;height:40px;flex:none;border-radius:50%;border:none;padding:3px;background:conic-gradient(from 20deg,#FFF0C2,#C99A45,#FFF8DD,#A67C2E,#FFF0C2);box-shadow:0 3px 8px #000A;display:flex"><span style="flex:1;border-radius:50%;background:radial-gradient(circle at 40% 30%,#1E4A86,#0A1E3C);display:flex;align-items:center;justify-content:center"><svg aria-hidden="true" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#F0D79A" stroke-width="1.9" stroke-linecap="round"><path d="M4 5h16v11H9l-5 4zM8 10h8M8 13h5"/></svg></span></button>
<button aria-label="السمايلات والستيكرات" style="width:40px;height:40px;flex:none;border-radius:50%;border:none;padding:3px;background:conic-gradient(from 20deg,#FFF0C2,#C99A45,#FFF8DD,#A67C2E,#FFF0C2);box-shadow:0 3px 8px #000A;display:flex"><span style="flex:1;border-radius:50%;background:radial-gradient(circle at 40% 30%,#1E4A86,#0A1E3C);display:flex;align-items:center;justify-content:center"><svg aria-hidden="true" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#F0D79A" stroke-width="1.9" stroke-linecap="round"><path d="M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM8.5 14.5a4.5 4.5 0 0 0 7 0M9 10h.01M15 10h.01"/></svg></span></button>
<button aria-label="الأصوات" style="width:40px;height:40px;flex:none;border-radius:50%;border:none;padding:3px;background:conic-gradient(from 20deg,#FFF0C2,#C99A45,#FFF8DD,#A67C2E,#FFF0C2);box-shadow:0 3px 8px #000A;display:flex"><span style="flex:1;border-radius:50%;background:radial-gradient(circle at 40% 30%,#1E4A86,#0A1E3C);display:flex;align-items:center;justify-content:center"><svg aria-hidden="true" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#F0D79A" stroke-width="1.9" stroke-linecap="round"><path d="M9 18V5l11-2v13M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0zM20 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z"/></svg></span></button>
</div>
<div style="position:absolute;left:10px;right:10px;bottom:10px;height:14px;border-radius:7px;background:linear-gradient(180deg,#E8F0FB,#9DB4D4 45%,#4E6B96);box-shadow:0 3px 6px #000A,inset 0 1px 0 #fff"></div>
<div style="position:absolute;left:0;right:0;bottom:18px;display:flex;justify-content:center;gap:6px">{hand}</div>
</div></div>
"""+g.TAIL
(P/'WinterTable.dc.html').write_text(table)

# --- Stickers sheet
def stk(svg,label,sound):
    return f'''<div style="display:flex;flex-direction:column;align-items:center;gap:6px">
<div style="width:104px;height:104px;border-radius:24px;background:radial-gradient(circle at 50% 35%,#2B5DA8,#0F3256);border:2px solid #9CC4FF88;display:flex;align-items:center;justify-content:center;box-shadow:0 6px 14px #000A">{svg}</div>
<span style="font-size:14px;font-weight:700">{label}</span><span style="display:flex;align-items:center;gap:4px;font-size:11px;color:#BFD4F2"><svg aria-hidden="true" width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#BFD4F2" stroke-width="2"><path d="M4 10v4h4l5 4V6L8 10z"/></svg>{sound}</span></div>'''
snowman='<svg aria-hidden="true" width="80" height="80" viewBox="0 0 80 80"><circle cx="40" cy="54" r="20" fill="#FBFDFF"/><circle cx="40" cy="28" r="14" fill="#FBFDFF"/><path d="M28 18h24l-3-12H31z" fill="#2E1C0C"/><rect x="26" y="16" width="28" height="4" rx="2" fill="#C0302A"/><circle cx="35" cy="27" r="1.8" fill="#222"/><circle cx="45" cy="27" r="1.8" fill="#222"/><path d="M40 31l8 2-8 2z" fill="#E0662A"/><path d="M30 40q10 6 20 0" stroke="#C0302A" stroke-width="5" fill="none" stroke-linecap="round"/><circle cx="40" cy="50" r="2" fill="#222"/><circle cx="40" cy="58" r="2" fill="#222"/><path d="M58 20l4-4M60 26l6-1" stroke="#9CC4FF" stroke-width="2" stroke-linecap="round"/></svg>'
fireworks='<svg aria-hidden="true" width="80" height="80" viewBox="0 0 80 80">'+''.join(f'<line x1="{cx}" y1="{cy}" x2="{cx+r*math.cos(a*math.pi/6):.1f}" y2="{cy+r*math.sin(a*math.pi/6):.1f}" stroke="{c}" stroke-width="2.4" stroke-linecap="round"/>' for cx,cy,r,c in [(30,30,18,'#FFD36B'),(54,46,14,'#FF7FB0'),(28,60,10,'#6FD3FF')] for a in range(12))+'<text x="40" y="78" text-anchor="middle" font-size="12" font-weight="700" fill="#FFF0C2" font-family="El Messiri">2027</text></svg>'
teaglass='<svg aria-hidden="true" width="80" height="80" viewBox="0 0 80 80"><path d="M28 30h24l-3 34a4 4 0 0 1-4 4H35a4 4 0 0 1-4-4z" fill="#FFFFFF66" stroke="#E8F3FF" stroke-width="1.5"/><path d="M29.5 38h21l-2.5 26a3 3 0 0 1-3 3H35a3 3 0 0 1-3-3z" fill="#B3471A"/><ellipse cx="40" cy="70" rx="20" ry="4" fill="#E8C06A"/><path d="M34 24q-4-6 0-12M40 24q-4-6 0-12M46 24q-4-6 0-12" stroke="#FBFDFF" stroke-width="2.2" fill="none" stroke-linecap="round" opacity=".9"/></svg>'
snowball='<svg aria-hidden="true" width="80" height="80" viewBox="0 0 80 80"><circle cx="34" cy="44" r="18" fill="#FBFDFF"/><path d="M22 40a14 14 0 0 1 10-12" stroke="#9CC4FF" stroke-width="3" fill="none" stroke-linecap="round"/><path d="M54 30l14-8M56 40h16M54 50l14 8" stroke="#DDEBFF" stroke-width="3" stroke-linecap="round"/></svg>'
gift='<svg aria-hidden="true" width="80" height="80" viewBox="0 0 80 80"><rect x="16" y="32" width="48" height="36" rx="4" fill="#C0302A"/><rect x="12" y="24" width="56" height="12" rx="3" fill="#E0463F"/><rect x="36" y="24" width="8" height="44" fill="#E8C06A"/><path d="M40 24c-6-12-20-10-14 0M40 24c6-12 20-10 14 0" stroke="#E8C06A" stroke-width="4" fill="none"/></svg>'
cold='<svg aria-hidden="true" width="80" height="80" viewBox="0 0 80 80"><circle cx="40" cy="42" r="24" fill="#9CC4FF"/><circle cx="31" cy="38" r="3.5" fill="#0B1830"/><circle cx="49" cy="38" r="3.5" fill="#0B1830"/><path d="M28 52h24" stroke="#0B1830" stroke-width="3" stroke-linecap="round"/>'+''.join(f'<rect x="{x}" y="49" width="3" height="6" fill="#FBFDFF"/>' for x in range(30,51,5))+'<path d="M18 22q22-16 44 0" stroke="#FBFDFF" stroke-width="6" fill="none" stroke-linecap="round"/><path d="M62 54l6 6M66 50l6 2" stroke="#DDEBFF" stroke-width="2" stroke-linecap="round"/></svg>'
sheet=g.head('ثيم الشتاء: الستيكرات والإطار').replace('background:linear-gradient(180deg,#55371F 0%,#3A2616 55%,#1E1309 100%)','background:linear-gradient(180deg,#16233A,#0B1830)')+falling(24,seed=9)+f'''<div style="position:absolute;top:28px;left:0;right:0;text-align:center"><div style="font-size:24px;font-weight:700">ستيكرات الشتاء</div><div style="font-size:13px;color:#BFD4F2">كل واحد ويا صوته · ينفتحون من زر الوجه بالطاولة</div></div>
<div style="position:absolute;top:110px;left:20px;right:20px;display:grid;grid-template-columns:repeat(3,minmax(0,1fr));row-gap:18px;justify-items:center">
{stk(cold,'برد!','سنن تتطقطق')}{stk(teaglass,'چاي حار','صب چاي')}{stk(snowball,'طيرة ثلج','ضربة ثلج')}{stk(gift,'هدية','فتح هدية')}{stk(snowman,'رجل الثلج','ضحكة')}{stk(fireworks,'سنة حلوة','ألعاب نارية')}
</div>
<div style="position:absolute;top:520px;left:0;right:0;text-align:center;font-size:20px;font-weight:700">الإطارات</div>
<div style="position:absolute;top:556px;left:0;right:0;display:flex;justify-content:center;gap:10px;align-items:flex-start">
{''.join(f"""<div style="width:150px;display:flex;flex-direction:column;align-items:center;gap:8px"><span style="position:relative;width:96px;height:96px;border-radius:50%;background:{bg};padding:5px;box-sizing:border-box;box-shadow:0 0 18px {glow}">
<span style="display:flex;width:100%;height:100%;border-radius:50%;background:radial-gradient(circle at 35% 30%,#2B5DA8,#16355F);align-items:center;justify-content:center;font-weight:700;font-size:34px;color:#F0D79A">ع</span>{extra}</span><span style="font-size:13px;font-weight:700">{t}</span><span style="font-size:11px;color:#BFD4F2">{how}</span></div>""" for bg,glow,extra,t,how in [
('conic-gradient(from 30deg,#FFFFFF,#9CC4FF,#E8F3FF,#5E8FD6,#FFFFFF)','#9CC4FF88','<svg aria-hidden="true" width="96" height="40" viewBox="0 0 96 40" style="position:absolute;top:-12px;left:0"><path d="M10 30 Q18 8 30 16 Q40 2 52 14 Q64 4 74 16 Q86 8 88 30 Q70 22 50 24 Q30 22 10 30Z" fill="#FBFDFF"/></svg>','إطار الثلج','اربح 10 ألعاب'),
('conic-gradient(from 0deg,#FFD36B,#E0662A,#FF7FB0,#6FD3FF,#7BE08A,#FFD36B)','#FFD36B88','<svg aria-hidden="true" width="44" height="36" viewBox="0 0 40 34" style="position:absolute;top:-22px;right:-8px;transform:rotate(18deg)"><path d="M4 26 Q14 2 30 6 Q36 8 38 18 L30 14 Q22 12 18 26Z" fill="#C0302A"/><rect x="2" y="23" width="22" height="8" rx="4" fill="#FBFDFF"/><circle cx="37" cy="19" r="4" fill="#FBFDFF"/></svg>','إطار راس السنة','العب ليلة راس السنة')])}
</div>
<div style="position:absolute;bottom:28px;left:20px;right:20px;border-radius:16px;background:#16233A;border:1px solid #9CC4FF66;padding:12px 14px;font-size:12.5px;color:#DDEBFF;line-height:1.6">الأصوات والموسيقى أسويها بالذكاء الصناعي بعد ما توافق على الشكل. الموسيقى: لحن شتوي هادي بالعود والأجراس يشتغل بالرئيسية بس.</div>
'''+g.TAIL
(P/'WinterStickers.dc.html').write_text(sheet)

# --- Event page: horizontal reward path + countdown
nodes=[('1','العب لعبة','20 دينار',True),('3','اربح 3','ستيكر برد!',True),('5','العب ويا جماعتك','50 دينار',True),('7','اربح 7','إطار الثلج',False),('10','اربح 10','طاولة الشتاء',False),('15','اربح 15','100 دينار',False)]
path=''
for i,(n,t,r,done) in enumerate(nodes):
    cur= (not done) and nodes[i-1][3]
    bg='radial-gradient(circle at 35% 30%,#FFFFFF,#9CC4FF 50%,#3D6FB8)' if done else ('radial-gradient(circle at 35% 30%,#FFF0C2,#E8C06A 50%,#A67C2E)' if cur else '#16233A')
    sz=66 if cur else 56
    path+=f'''<div style="flex:none;width:87.5px;display:flex;flex-direction:column;align-items:center">
<span style="height:72px;display:flex;align-items:center;justify-content:center"><span style="width:{sz}px;height:{sz}px;border-radius:50%;background:{bg};border:2px solid {'#FFD36B' if cur else '#9CC4FF'};display:flex;align-items:center;justify-content:center;font-size:21px;font-weight:700;color:{'#0B1830' if (done or cur) else '#BFD4F2'};box-shadow:{'0 0 20px #FFD36B' if cur else '0 4px 10px #000A'}">{'✓' if done else n}</span></span>
<span style="height:36px;margin-top:6px;display:flex;align-items:flex-start;justify-content:center;font-size:12.5px;font-weight:700;text-align:center;line-height:1.3;padding:0 4px">{t}</span><span style="font-size:11px;line-height:1.2;color:{'#FFE9A8' if cur else '#BFD4F2'};text-align:center">{r}</span></div>'''
event=g.head('ثيم الشتاء: صفحة الحدث').replace('background:linear-gradient(180deg,#55371F 0%,#3A2616 55%,#1E1309 100%)','background:linear-gradient(180deg,#16233A,#0B1830)')+falling(40)+garland(-6)+f'''<div style="position:absolute;top:70px;left:0;right:0;text-align:center"><div style="font-size:28px;font-weight:700">موسم الشتاء</div><div style="font-size:13px;color:#BFD4F2">20 كانون الأول إلى 20 كانون الثاني</div></div>
<div style="position:absolute;top:150px;left:20px;right:20px;border-radius:20px;background:linear-gradient(180deg,#2B4C9B,#16355F);border:1.5px solid #9CC4FF;padding:16px;text-align:center;box-shadow:0 8px 20px #000A">
<div style="font-size:14px;color:#DDEBFF">باقي على راس السنة</div>
<div dir="ltr" style="display:flex;justify-content:center;gap:10px;margin-top:8px">{''.join(f'<div style="width:62px;border-radius:12px;background:#0B1830;border:1px solid #9CC4FF66;padding:6px 0"><div style="font-size:28px;font-weight:700;color:#FFE9A8">{v}</div><div style="font-size:11px;color:#BFD4F2">{l}</div></div>' for v,l in [('12','يوم'),('07','ساعة'),('41','دقيقة')])}</div>
<div style="font-size:12px;color:#DDEBFF;margin-top:10px">نص الليل بتوقيت بغداد: ألعاب نارية بكل الطاولات، واللي يلعب ياخذ إطار راس السنة</div></div>
<div style="position:absolute;top:372px;left:20px;right:20px;display:flex;justify-content:space-between;align-items:center"><span style="font-size:17px;font-weight:700">طريق الجوائز</span><span style="font-size:13px;color:#FFE9A8">ربحت 7 من 15</span></div>
<div style="position:absolute;top:410px;left:20px;right:20px;height:150px;overflow:hidden">
<div aria-hidden="true" style="position:absolute;top:34px;right:43.75px;width:400px;height:4px;border-radius:2px;background:linear-gradient(270deg,#9CC4FF 0 175px,#3A4E6E 175px)"></div>
<div style="position:relative;display:flex">{path}</div>
<div aria-hidden="true" style="position:absolute;top:0;bottom:0;left:0;width:30px;background:linear-gradient(90deg,#0E1D35,#0E1D3500)"></div></div>
<div style="position:absolute;top:580px;left:0;right:0;display:flex;justify-content:center;align-items:center;gap:12px">
<button aria-label="الجوائز السابقة" style="width:42px;height:42px;border-radius:50%;border:1.5px solid #9CC4FF;background:#16233A;color:#DDEBFF;display:flex;align-items:center;justify-content:center"><svg aria-hidden="true" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M9 6l6 6-6 6"/></svg></button>
<span aria-hidden="true" style="display:flex;gap:5px"><span style="width:18px;height:5px;border-radius:3px;background:#FFE9A8"></span><span style="width:5px;height:5px;border-radius:3px;background:#3A4E6E"></span></span>
<button aria-label="الجوائز الجاية" style="width:42px;height:42px;border-radius:50%;border:1.5px solid #FFD36B;background:linear-gradient(#FFF0C2,#C99A45);color:#2E1C0C;display:flex;align-items:center;justify-content:center"><svg aria-hidden="true" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M15 6l-6 6 6 6"/></svg></button></div>
<a href="#" style="position:absolute;top:662px;left:20px;right:20px;height:60px;border-radius:18px;{g.GOLDBTN};text-decoration:none;display:flex;align-items:center;justify-content:center;font-size:21px;font-weight:700">العب هسه وكمّل الطريق</a>
'''+g.nav('none')+NAVSNOW+g.TAIL
(P/'WinterEvent.dc.html').write_text(event)

# --- Theme picker (opens from the palette button on home)
base=(P/'Home3.dc.html').read_text()
def mini(bg,accent,felt,snowy=False,locked=False):
    sn=''.join(f'<circle cx="{random.uniform(4,124):.0f}" cy="{random.uniform(4,150):.0f}" r="{random.choice([1,1.4,1.8])}" fill="#fff" fill-opacity=".8"/>' for _ in range(22)) if snowy else ''
    lk='<rect width="128" height="156" fill="#000" fill-opacity=".45"/><g transform="translate(52 56)"><rect x="2" y="18" width="20" height="18" rx="3" fill="#E2B865"/><path d="M6 18v-5a6 6 0 0 1 12 0v5" stroke="#E2B865" stroke-width="3" fill="none"/></g>' if locked else ''
    return f'''<svg aria-hidden="true" width="128" height="156" viewBox="0 0 128 156" style="display:block;border-radius:12px"><rect width="128" height="156" fill="{bg}"/>
<rect x="14" y="74" width="100" height="58" rx="8" fill="{felt}" stroke="{accent}" stroke-width="2"/>
<g transform="translate(64 38)"><circle r="22" fill="#16355F" stroke="#E2B865" stroke-width="2"/>{''.join(f'<ellipse cx="0" cy="-11" rx="3" ry="9" fill="#E8C06A" transform="rotate({i*30})"/>' for i in range(12))}<circle r="4" fill="#E8C06A"/></g>
<g transform="translate(44 92)">{g.tile_svg(6,6,12,24)}</g><g transform="translate(60 92)">{g.tile_svg(3,5,12,24)}</g><g transform="translate(76 92)">{g.tile_svg(1,4,12,24)}</g>{sn}{lk}</svg>'''
def tcard(name,sub,prev,state):
    if state=='on':
        btn='<span style="height:34px;border-radius:12px;background:#1F7A3A;color:#fff;font-size:13px;font-weight:700;display:flex;align-items:center;justify-content:center;gap:6px">✓ مستخدم</span>'; bd='#FFD36B'
    elif state=='ad':
        btn=f'<a href="#" style="height:34px;border-radius:12px;{g.GOLDBTN};text-decoration:none;font-size:13px;font-weight:700;display:flex;align-items:center;justify-content:center;gap:6px"><svg aria-hidden="true" width="14" height="14" viewBox="0 0 24 24"><path d="M7 4l13 8-13 8z" fill="#2E1C0C"/></svg>افتحه بإعلان</a>'; bd='#C4923F'
    else:
        btn='<span style="height:34px;border-radius:12px;border:1px solid #6B5333;color:#BFA67A;font-size:13px;display:flex;align-items:center;justify-content:center">قريباً</span>'; bd='#6B5333'
    return f'''<div style="flex:none;width:150px;border-radius:18px;padding:11px;box-sizing:border-box;background:linear-gradient(180deg,#3A2614,#1E1309);border:1.5px solid {bd};display:flex;flex-direction:column;gap:8px;box-shadow:0 6px 14px #000A">
{prev}<div style="text-align:center"><div style="font-size:15px;font-weight:700;line-height:1.2">{name}</div><div style="font-size:11px;color:#BFA67A;margin-top:2px">{sub}</div></div>{btn}</div>'''
sheet=f'''<div aria-hidden="true" style="position:absolute;inset:0;background:#000A"></div>
<section aria-label="اختار الثيم" style="position:absolute;left:0;right:0;bottom:0;height:440px;border-radius:28px 28px 0 0;background:linear-gradient(180deg,#2E1E10,#140C06);border-top:1.5px solid #C4923F;box-shadow:0 -10px 30px #000C">
<div style="width:44px;height:5px;border-radius:3px;background:#6B5333;margin:10px auto 0"></div>
<div style="display:flex;align-items:center;justify-content:space-between;padding:14px 20px 0"><span style="font-size:22px;font-weight:700">اختار الثيم</span>
<button aria-label="سكّر" style="width:38px;height:38px;border-radius:50%;border:1px solid #6B5333;background:#1E1309;color:#F0D79A;font-size:18px;display:flex;align-items:center;justify-content:center"><svg aria-hidden="true" width="16" height="16" viewBox="0 0 24 24" stroke="#F0D79A" stroke-width="2.4" stroke-linecap="round"><path d="M6 6l12 12M18 6L6 18"/></svg></button></div>
<div style="font-size:12.5px;color:#BFA67A;padding:2px 20px 0">كل الثيمات ببلاش، تنفتح بإعلان واحد</div>
<div style="display:flex;gap:12px;padding:16px 20px 0;overflow:hidden">
{tcard('الكلاسيكي','قهوة وخشب',mini('#4A2E16','#C4923F','#1F5C3A'),'on')}
{tcard('الشتاء وراس السنة','ثلج وأضواء',mini('#16233A','#9CC4FF','#165286',snowy=True),'ad')}
{tcard('رمضان','فوانيس وهلال',mini('#2A1A3A','#E2B865','#3A2458',locked=True),'soon')}
</div>
<div style="display:flex;justify-content:center;align-items:center;gap:6px;margin-top:16px"><span style="width:18px;height:5px;border-radius:3px;background:#E2B865"></span><span style="width:5px;height:5px;border-radius:3px;background:#6B5333"></span><span style="font-size:11px;color:#BFA67A;margin-right:6px">اسحب يسار للباقي ←</span></div>
</section>'''
picker=base.replace('<title>طيرة: الرئيسية المرتبة</title>','<title>اختيار الثيم</title>').replace(g.TAIL,sheet+g.TAIL)
(P/'ThemePicker.dc.html').write_text(picker)
import json
cp=P/'canvas.json'; c=json.loads(cp.read_text())
c['boards']['ThemePicker.dc.html']={"x":4*470,"y":0,"w":390,"h":852,"title":"زر الثيم: اختيار الثيم","page":"w"}
if 'ThemePicker.dc.html' not in c['order']: c['order'].append('ThemePicker.dc.html')
cp.write_text(json.dumps(c,ensure_ascii=False))

# --- Spectator view: same table, tray with separate buttons, no hand
import re as _re
t=(P/'WinterTable.dc.html').read_text()
i=t.index('<div style="display:flex;align-items:center;gap:6px;padding:9px 10px 0">')
j=t.index('</div></div>',i)
btns=_re.findall(r'<button aria-label="[^"]*".*?</button>',t[i:j],_re.S)
keep=btns
flag=keep[0].replace(_re.search(r'aria-label="[^"]*"',keep[0]).group(0),'aria-label="بلّغ عن لاعب"')
flag=_re.sub(r'<path d="[^"]*"/>','<path d="M5 21V4M5 4h11l-2 4 2 4H5"/>',flag)
spec_inner=f'''<div style="display:flex;align-items:center;gap:6px;padding:9px 10px 0">
<span aria-label="5 يتفرجون" style="display:flex;align-items:center;gap:5px;height:30px;padding:0 8px;flex:none;border-radius:15px;background:#0A1E3C;border:1px solid #9CC4FF88;color:#DDEBFF;font-size:13px;font-weight:700"><svg aria-hidden="true" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#DDEBFF" stroke-width="2"><path d="M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/></svg>5</span>
<span style="flex:1"></span>
{''.join(keep)}{flag}
</div>
<div style="display:flex;align-items:center;gap:10px;padding:14px 14px 0"><span style="display:flex;padding-left:8px"><span style="width:30px;height:30px;border-radius:50%;margin-left:-8px;border:2px solid #0A2240;background:#6B3FA0;display:inline-flex;align-items:center;justify-content:center;font-size:12px;font-weight:700;color:#fff">ح</span><span style="width:30px;height:30px;border-radius:50%;margin-left:-8px;border:2px solid #0A2240;background:#1A6B3C;display:inline-flex;align-items:center;justify-content:center;font-size:12px;font-weight:700;color:#fff">ز</span><span style="width:30px;height:30px;border-radius:50%;margin-left:-8px;border:2px solid #0A2240;background:#7E2430;display:inline-flex;align-items:center;justify-content:center;font-size:12px;font-weight:700;color:#fff">م</span><span style="width:30px;height:30px;border-radius:50%;margin-left:-8px;border:2px solid #0A2240;background:#1E3F73;display:inline-flex;align-items:center;justify-content:center;font-size:12px;font-weight:700;color:#fff">ك</span><span style="width:30px;height:30px;border-radius:50%;margin-left:-8px;border:2px solid #0A2240;background:#A0632B;display:inline-flex;align-items:center;justify-content:center;font-size:12px;font-weight:700;color:#fff">ر</span></span><span style="font-size:12.5px;color:#BFD4F2">يتفرجون ويّاك</span></div>
<div style="position:absolute;left:14px;right:14px;bottom:14px;display:flex;align-items:center;gap:10px">
<div style="flex:1;font-size:12.5px;line-height:1.5;color:#BFD4F2">ورق اللاعبين مخفي عنك</div>
<a href="#" style="flex:none;height:46px;padding:0 16px;border-radius:14px;{g.GOLDBTN};text-decoration:none;display:flex;align-items:center;font-size:15px;font-weight:700">اطلع من الطاولة</a>
</div>'''
spec=t[:i]+spec_inner+t[j:]
spec=spec.replace('<title>ثيم الشتاء: الطاولة</title>','<title>المتفرج</title>')
spec=spec.replace(g.TAIL,seat(195,528,'علي','#7A5A1E','فريق عمر')+g.TAIL)
spec=spec.replace('>فريقك</span>','>عمر وعلي</span>').replace('>خصمك</span><span style="font-size:21px','>نور وسارة</span><span style="font-size:21px')
spec=spec.replace('>شريكك</span>','>فريق علي</span>').replace('>خصمك</span>','>فريق سارة</span>',1).replace('>خصمك</span>','>فريق نور</span>',1)

(P/'WinterSpectator.dc.html').write_text(spec)
import json
cp=P/'canvas.json'; c=json.loads(cp.read_text())
c['boards']['WinterSpectator.dc.html']={"x":5*470,"y":0,"w":390,"h":852,"title":"المتفرج","page":"w"}
if 'WinterSpectator.dc.html' not in c['order']: c['order'].append('WinterSpectator.dc.html')
cp.write_text(json.dumps(c,ensure_ascii=False))
