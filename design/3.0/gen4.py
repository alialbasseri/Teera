import pathlib, math
P=pathlib.Path('/home/claude/tm/project')
W,H=390,852
PIPC={1:'#35A8DE',2:'#1F7A3A',3:'#C9437F',4:'#8C8176',5:'#2B4C9B',6:'#D9A21B'}
N,M,F=0.26,0.5,0.74
PIPS={0:[],1:[(M,M)],2:[(N,N),(F,F)],3:[(N,N),(M,M),(F,F)],4:[(N,N),(F,N),(N,F),(F,F)],5:[(N,N),(F,N),(M,M),(N,F),(F,F)],6:[(N,.2),(N,M),(N,.8),(F,.2),(F,M),(F,.8)]}
def tile_svg(a,b,w=40,h=80,uid='t'):
    """SVG group of a standing tile at 0,0 size w x h; a top, b bottom; None = face down"""
    if a is None:
        return f'''<rect x="0" y="0" width="{w}" height="{h}" rx="{w*.16}" fill="url(#back)" stroke="#3E0E0E" stroke-width="1"/>
<rect x="{w*.14}" y="{w*.14}" width="{w*.72}" height="{h-w*.28}" rx="{w*.08}" fill="none" stroke="#C9A24E" stroke-opacity=".55" stroke-width="1"/>'''
    s=f'''<rect x="0" y="0" width="{w}" height="{h}" rx="{w*.16}" fill="url(#ivory)" stroke="#BFB29A" stroke-width="1"/>
<rect x="1.5" y="1.5" width="{w-3}" height="{h-3}" rx="{w*.14}" fill="none" stroke="#FFFFFF" stroke-opacity=".7" stroke-width="1"/>
<line x1="{w*.18}" y1="{h/2}" x2="{w*.82}" y2="{h/2}" stroke="#8C7B62" stroke-width="1.2"/>
<circle cx="{w/2}" cy="{h/2}" r="{w*.05}" fill="#C9A24E"/>'''
    for half,v in ((0,a),(1,b)):
        for (px,py) in PIPS[v]:
            cx=px*w; cy=half*h/2+py*h/2
            s+=f'<circle cx="{cx:.1f}" cy="{cy:.1f}" r="{w*.085:.1f}" fill="{PIPC[v]}"/><circle cx="{cx-w*.025:.1f}" cy="{cy-w*.025:.1f}" r="{w*.03:.1f}" fill="#fff" fill-opacity=".35"/>'
    return s
DEFS='''<defs>
<linearGradient id="ivory" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#FFFDF7"/><stop offset=".6" stop-color="#F4EDDF"/><stop offset="1" stop-color="#DCD0BA"/></linearGradient>
<linearGradient id="back" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#A8322F"/><stop offset="1" stop-color="#5A1414"/></linearGradient>
<linearGradient id="gold" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#FFF0C2"/><stop offset=".45" stop-color="#E8C06A"/><stop offset="1" stop-color="#A67C2E"/></linearGradient>
<radialGradient id="tea"><stop offset="0" stop-color="#4A1405"/><stop offset=".6" stop-color="#8E2E0C"/><stop offset="1" stop-color="#C0561B"/></radialGradient>
<radialGradient id="saucer"><stop offset="0" stop-color="#FFFCF5"/><stop offset="1" stop-color="#E9E2D3"/></radialGradient>
<filter id="sh" x="-30%" y="-30%" width="160%" height="160%"><feDropShadow dx="2" dy="5" stdDeviation="4" flood-color="#000" flood-opacity=".55"/></filter>
</defs>'''
def istikan(cx,cy,r,spoon):
    s=f'<g filter="url(#sh)"><circle cx="{cx}" cy="{cy}" r="{r}" fill="url(#saucer)"/></g>'
    s+=f'<circle cx="{cx}" cy="{cy}" r="{r*.97}" fill="none" stroke="#C9A24E" stroke-width="{r*.05}"/>'
    s+=f'<circle cx="{cx}" cy="{cy}" r="{r*.84}" fill="none" stroke="#2B4C9B" stroke-width="{r*.07}"/>'
    for i in range(12):
        s+=f'<ellipse cx="{cx}" cy="{cy-r*.70}" rx="{r*.03}" ry="{r*.06}" fill="#C9A24E" transform="rotate({i*30} {cx} {cy})"/>'
    s+=f'<g transform="rotate({spoon} {cx} {cy})"><line x1="{cx+r*.35}" y1="{cy}" x2="{cx+r*1.25}" y2="{cy}" stroke="#B8BCC2" stroke-width="{r*.07}" stroke-linecap="round"/><ellipse cx="{cx+r*.4}" cy="{cy}" rx="{r*.13}" ry="{r*.09}" fill="#D4D7DC"/></g>'
    g=r*.52
    s+=f'<circle cx="{cx}" cy="{cy}" r="{g}" fill="#FFFFFF" fill-opacity=".4"/><circle cx="{cx}" cy="{cy}" r="{g*.86}" fill="url(#tea)"/><circle cx="{cx}" cy="{cy}" r="{g}" fill="none" stroke="#C9A24E" stroke-width="{r*.035}"/>'
    s+=f'<ellipse cx="{cx-g*.2}" cy="{cy-g*.5}" rx="{g*.25}" ry="{g*.11}" fill="#FFE2B0" fill-opacity=".35"/>'
    return s
LYING=[((6,6),.80,.03,24),((3,5),.78,.22,-62),(None,.90,.16,76),((1,4),-.04,.22,-18),((0,2),-.07,.40,70),(None,.88,.33,-8),((2,6),-.05,.66,14),((5,5),.02,.80,-64),(None,.86,.74,102),((4,4),.58,.975,58),((0,1),.93,.83,-15),(None,.12,.975,96)]
def table_svg(dim=False, skip_top_right=True):
    s=f'<svg aria-hidden="true" width="{W}" height="{H}" viewBox="0 0 {W} {H}" style="position:absolute;inset:0">{DEFS}'
    for d,fx,fy,ang in LYING:
        x,y=fx*W,fy*H
        a,b=(d if d else (None,None))
        s+=f'<g transform="translate({x:.1f} {y:.1f}) rotate({ang} 20 40)" opacity=".92" filter="url(#sh)">{tile_svg(a,b)}</g>'
    s+=istikan(.13*W,.075*H,.11*W,145)+istikan(W,.29*H,.10*W,-150)
    s+='</svg>'
    return s
def rosette(cx,cy,R):
    # Mesopotamian 12-petal rosette, gold, with inner disc
    s=''
    for i in range(12):
        s+=f'<path d="M{cx} {cy} C {cx-R*.22} {cy-R*.35}, {cx-R*.17} {cy-R*.85}, {cx} {cy-R} C {cx+R*.17} {cy-R*.85}, {cx+R*.22} {cy-R*.35}, {cx} {cy}Z" fill="url(#gold)" stroke="#8A6A2A" stroke-width="1" transform="rotate({i*30} {cx} {cy})"/>'
        s+=f'<line x1="{cx}" y1="{cy-R*.25}" x2="{cx}" y2="{cy-R*.85}" stroke="#A67C2E" stroke-width="1" transform="rotate({i*30} {cx} {cy})"/>'
    s+=f'<circle cx="{cx}" cy="{cy}" r="{R*.30}" fill="url(#gold)" stroke="#8A6A2A" stroke-width="1.2"/><circle cx="{cx}" cy="{cy}" r="{R*.20}" fill="none" stroke="#8A6A2A" stroke-width="1"/>'
    for i in range(8):
        a=i*45*math.pi/180
        s+=f'<circle cx="{cx+R*.25*math.cos(a):.1f}" cy="{cy+R*.25*math.sin(a):.1f}" r="{R*.025:.1f}" fill="#8A6A2A"/>'
    return s
def rosette2(cx,cy,R):
    s=''
    for i in range(12):
        s+=f'<path d="M{cx} {cy-R*.30} C {cx-R*.20} {cy-R*.45}, {cx-R*.16} {cy-R*.86}, {cx} {cy-R} C {cx+R*.16} {cy-R*.86}, {cx+R*.20} {cy-R*.45}, {cx} {cy-R*.30}Z" fill="url(#gold)" stroke="#6E4A18" stroke-width=".8" transform="rotate({i*30} {cx} {cy})"/>'
        s+=f'<path d="M{cx} {cy-R*.36} L{cx} {cy-R*.82}" stroke="#8A6420" stroke-width=".8" transform="rotate({i*30} {cx} {cy})"/>'
    for i in range(12):
        s+=f'<path d="M{cx} {cy-R*.22} C {cx-R*.10} {cy-R*.30}, {cx-R*.08} {cy-R*.52}, {cx} {cy-R*.58} C {cx+R*.08} {cy-R*.52}, {cx+R*.10} {cy-R*.30}, {cx} {cy-R*.22}Z" fill="#FFF0C2" fill-opacity=".9" stroke="#8A6420" stroke-width=".6" transform="rotate({i*30+15} {cx} {cy})"/>'
    s+=f'<circle cx="{cx}" cy="{cy}" r="{R*.24}" fill="url(#gold)" stroke="#6E4A18" stroke-width="1"/><circle cx="{cx}" cy="{cy}" r="{R*.15}" fill="#1E3F73" stroke="#FFF0C2" stroke-width="1.2"/><circle cx="{cx}" cy="{cy}" r="{R*.06}" fill="#E8C06A"/>'
    return s
HERO_MODE='D'
def _tile(a,b,tw,th,cx,cy,ang):
    return f'<g transform="rotate({ang} {cx} {cy})" filter="url(#sh)"><g transform="translate({cx-tw/2} {cy-th/2})">{tile_svg(a,b,tw,th)}</g></g>'
def hero(cx=195,top=24,size=160):
    Wd=size+90
    s=f'<svg role="img" aria-label="شعار طيرة: وردة آشورية وأحجار دومينا" width="{Wd}" height="{size}" viewBox="0 0 {Wd} {size}" style="position:absolute;top:{top}px;left:{cx-Wd/2}px;overflow:visible">{DEFS}'
    c=Wd/2; my=size*.60; R=size*.34
    if HERO_MODE=='A':   # two tiles crossed, upper halves clearly out
        s+=_tile(6,6,40,80,c-34,my-40,-24)+_tile(3,5,40,80,c+34,my-40,24)
    elif HERO_MODE=='B': # tiles as wings at the sides, not behind
        s+=_tile(6,6,34,68,c-R*1.12-22,my+6,-62)+_tile(1,4,34,68,c+R*1.12+22,my+6,62)
    elif HERO_MODE=='D': pass
    elif HERO_MODE=='C': # one double six standing behind like a crown
        s+=_tile(6,6,42,84,c,my-R*1.12-14,0)
    s+=f'<g filter="url(#sh)"><circle cx="{c}" cy="{my}" r="{R*1.12}" fill="#16355F" stroke="url(#gold)" stroke-width="4"/></g>'
    s+=f'<circle cx="{c}" cy="{my}" r="{R*1.02}" fill="none" stroke="#E8C06A" stroke-width=".8" stroke-dasharray="2 3"/>'
    s+=rosette2(c,my,R*.92)
    s+='</svg>'
    return s

GOLDBTN='background:linear-gradient(180deg,#FFF0C2 0%,#EBC56E 38%,#C99A45 78%,#A67C2E 100%);color:#2E1C0C;box-shadow:inset 0 2px 0 #FFF8DD,inset 0 -3px 0 #8A6420,0 5px 0 #5A3B1C,0 10px 18px #000A'
CARD='background:linear-gradient(180deg,#2A1B0EF0,#150D06F0);border:1px solid #A67C2E;box-shadow:inset 0 1px 0 #F0D79A30,0 6px 16px #0008'
CHUNK='background:linear-gradient(180deg,#4A2E16,#2E1C0C);border:1.5px solid #C4923F;box-shadow:inset 0 2px 0 #E2B86540,inset 0 -3px 0 #120B05,0 4px 0 #120B05,0 8px 14px #0009'
FLAME='<svg aria-hidden="true" width="16" height="16" viewBox="0 0 24 24"><path d="M12 2c2.5 4.5 7 6 7 12a7 7 0 0 1-14 0c0-3.5 2-5 3.5-8 1 2.5 2 3.5 3.5 3.5C12 7 12 4.5 12 2z" fill="#F08A2C"/><path d="M12 12c1.2 2 3 2.6 3 5a3 3 0 0 1-6 0c0-1.5 1-2.3 1.6-3.5.5 1 1 1.4 1.4 1.4z" fill="#FFD36B"/></svg>'
COIN='<svg aria-hidden="true" width="17" height="17" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10" fill="#E8C06A" stroke="#8A6420" stroke-width="1.5"/><circle cx="12" cy="12" r="6.5" fill="none" stroke="#8A6420" stroke-width="1"/><path d="M12 8.5v7" stroke="#6E4A18" stroke-width="1.8" stroke-linecap="round"/></svg>'
I={'home':'M3 11l9-7 9 7v9h-6v-6H9v6H3z','quests':'M8 4h8l1 3H7zM6 7h12v13H6zM9 12l2 2 4-4','rank':'M7 4h10v4a5 5 0 0 1-10 0zM7 6H4v1a3 3 0 0 0 3 3M17 6h3v1a3 3 0 0 1-3 3M12 13v4M8 21h8','shop':'M4 8h16l-1.5 12h-13zM8.5 8V7a3.5 3.5 0 0 1 7 0v1','me':'M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 21a8 8 0 0 1 16 0','friends':'M9 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7zM2 20a7 7 0 0 1 14 0M16 4.5a3.5 3.5 0 0 1 0 6.5M18 14a6 6 0 0 1 4 6','bot':'M5 9h14v10H5zM12 5v4M9 14h.01M15 14h.01M9 17h6','eye':'M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12zM12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z','back':'M9 6l6 6-6 6','wifi':'M2 9a15 15 0 0 1 20 0M5 12.5a10 10 0 0 1 14 0M8.5 16a5 5 0 0 1 7 0M12 19.5h.01','plus':'M12 5v14M5 12h14','trophy':'M7 4h10v4a5 5 0 0 1-10 0zM12 13v4M8 21h8','palette':'M12 3a9 9 0 1 0 0 18c1.2 0 1.8-.8 1.8-1.7 0-1.3-1-1.6-1-2.7 0-1 .8-1.6 1.8-1.6H17a4 4 0 0 0 4-4C21 6.5 17 3 12 3zM7.5 12h.01M9.5 7.5h.01M14.5 7.5h.01'}
def ic(k,c,s=22,sw=1.9): return f'<svg aria-hidden="true" width="{s}" height="{s}" viewBox="0 0 24 24" fill="none" stroke="{c}" stroke-width="{sw}" stroke-linecap="round" stroke-linejoin="round"><path d="{I[k]}"/></svg>'

def head(title): return f'''<!doctype html>
<html lang="ar" dir="rtl">
<head>
<meta charset="utf-8">
<title>{title}</title>
<script src="./support.js"></script>
</head>
<body>
<x-dc>
<helmet>
<link href="https://fonts.googleapis.com/css2?family=Aref+Ruqaa:wght@700&amp;family=Cinzel:wght@700&amp;family=El+Messiri:wght@400;500;600;700&amp;display=swap" rel="stylesheet">
<style>
body{{margin:0}}
a{{color:#F0D79A}}a:hover{{color:#fff}}
button,input{{font-family:inherit}}
.grain{{background-image:repeating-linear-gradient(178.6deg,#0000 0 5px,#0000001a 5px 6px)}}
.logo{{background:linear-gradient(180deg,#FFF0C2 0%,#E8C06A 45%,#A67C2E 100%);-webkit-background-clip:text;background-clip:text;color:transparent}}
</style>
</helmet>
<div dir="rtl" style="width:{W}px;height:{H}px;position:relative;overflow:hidden;font-family:'El Messiri',sans-serif;color:#FBF6EC;background:linear-gradient(180deg,#55371F 0%,#3A2616 55%,#1E1309 100%)">
<div class="grain" aria-hidden="true" style="position:absolute;inset:0"></div>
<div aria-hidden="true" style="position:absolute;inset:0;background:radial-gradient(70% 45% at 50% 28%,#FFC46B4D 0%,#FFC46B14 45%,#0000 75%)"></div>
'''
DIM='<div aria-hidden="true" style="position:absolute;inset:0;background:radial-gradient(62% 52% at 50% 60%,#120A04C4 0%,#120A0475 55%,#120A0400 100%)"></div>\n'
TAIL='''</div>
</x-dc>
<script type="text/x-dc" data-dc-script data-props='{"$preview":{"width":390,"height":852}}'>
class Component extends DCLogic {
renderVals() { return {}; }
}
</script>
</body>
</html>
'''
TROPHY=f'<a href="#" aria-label="البطولات والكؤوس" style="position:absolute;top:14px;right:14px;width:44px;height:44px;border-radius:50%;{CARD};display:flex;align-items:center;justify-content:center">{ic("trophy","#F0D79A",22)}</a>\n<a href="#" aria-label="غيّر الثيم" style="position:absolute;top:66px;right:14px;width:44px;height:44px;border-radius:50%;{CARD};display:flex;align-items:center;justify-content:center">{ic("palette","#F0D79A",22)}</a>\n'
def profile(top):
    return f'''<a href="#" aria-label="بروفايلك" style="position:absolute;top:{top}px;left:20px;right:20px;height:64px;box-sizing:border-box;text-decoration:none;color:#FBF6EC;display:flex;align-items:center;gap:12px;padding:0 12px;border-radius:18px;{CARD}">
<span style="position:relative;width:50px;height:50px;flex:none;border-radius:50%;background:conic-gradient(from 30deg,#FFF0C2,#C99A45,#FFF8DD,#A67C2E,#FFF0C2);padding:3px;box-sizing:border-box;box-shadow:0 3px 8px #000A">
<span style="display:flex;width:100%;height:100%;border-radius:50%;background:radial-gradient(circle at 35% 30%,#2B5DA8,#16355F);align-items:center;justify-content:center;font-weight:700;font-size:20px;color:#F0D79A">ع</span>
<span style="position:absolute;bottom:-3px;left:-5px;min-width:20px;height:20px;border-radius:10px;{GOLDBTN};box-shadow:0 2px 4px #0009;font-size:11px;font-weight:700;display:flex;align-items:center;justify-content:center;padding:0 4px;box-sizing:border-box">14</span></span>
<span style="flex:1;min-width:0"><span style="display:block;font-weight:700;font-size:17px;line-height:1.25">علي</span><span style="display:block;font-size:12px;color:#E2C88E">بطل الشهر</span></span>
<span style="display:flex;align-items:center;gap:5px;font-size:15px;font-weight:700;height:32px;padding:0 10px;border-radius:16px;background:#0000008C;border:1px solid #A67C2E99">{FLAME}23</span>
<span style="display:flex;align-items:center;gap:5px;font-size:15px;font-weight:700;height:32px;padding:0 10px;border-radius:16px;background:#0000008C;border:1px solid #A67C2E99">{COIN}1,250</span>
</a>
'''
def nav(active='home'):
    items=[('quests','المهام','2'),('rank','الدوري',''),('home','الرئيسية',''),('shop','المتجر',''),('me','البروفايل','')]
    s=f'''<nav aria-label="القائمة" style="position:absolute;left:14px;right:14px;bottom:18px;height:66px;border-radius:33px;background:linear-gradient(180deg,#2E1E10F5,#120B05F5);border:1.5px solid #C4923F;box-shadow:0 12px 26px #000C,inset 0 1px 0 #F6DE9C40;display:grid;grid-template-columns:repeat(5,minmax(0,1fr));align-items:center">
'''
    for k,l,b in items:
        if k=='home':
            on = active=='home'
            s+=f'''<a href="#" {'aria-current="page"' if on else ''} style="position:relative;justify-self:center;align-self:start;margin-top:-26px;display:flex;flex-direction:column;align-items:center;gap:3px;text-decoration:none;color:#F6DE9C;font-size:12px;font-weight:700">
<span style="width:66px;height:66px;border-radius:50%;{GOLDBTN};border:3px solid #2E1E10;outline:2px solid #C4923F;display:flex;align-items:center;justify-content:center">{ic('home','#2E1C0C',30,2.1)}</span>{l}</a>
'''
        else:
            badge=f'<span style="position:absolute;top:-2px;right:14px;width:18px;height:18px;border-radius:50%;background:linear-gradient(#E0662A,#A8400F);color:#fff;font-size:11px;font-weight:700;display:flex;align-items:center;justify-content:center;border:2px solid #1E1309">{b}</span>' if b else ''
            s+=f'<a href="#" style="position:relative;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:3px;min-height:52px;text-decoration:none;color:#E2D2B2;font-size:11.5px">{ic(k,"#E8CF98",23)}{l}{badge}</a>\n'
    return s+'</nav>\n'
def footer(top):
    return f'''<div style="position:absolute;top:{top}px;left:0;right:0;display:flex;flex-direction:column;align-items:center;gap:6px;font-size:13px;color:#E2C88E">
<div style="display:flex;gap:10px;align-items:center"><a href="#" style="text-decoration:none">القوانين</a><span aria-hidden="true" style="color:#8A6A2A">◆</span><a href="#" style="text-decoration:none">شنو الجديد</a><span aria-hidden="true" style="color:#8A6A2A">◆</span><a href="#" style="text-decoration:none">بلّغ أو اقترح</a></div>
<div dir="ltr" style="display:flex;align-items:center;gap:8px;margin-top:2px"><span aria-hidden="true" style="width:34px;height:1px;background:linear-gradient(90deg,#0000,#C99A45)"></span><span style="font-size:10px;letter-spacing:2.5px;color:#BFA982">POWERED BY</span><a href="#" style="text-decoration:none;font-family:'Cinzel',serif;font-weight:700;font-size:14px;letter-spacing:1.5px;background:linear-gradient(180deg,#FFF0C2,#E8C06A 50%,#A67C2E);-webkit-background-clip:text;background-clip:text;color:transparent">TECH VISION</a><span aria-hidden="true" style="width:34px;height:1px;background:linear-gradient(90deg,#C99A45,#0000)"></span></div>
<div style="font-size:11px;color:#9C8866">نسخة 3.0.0</div>
</div>
'''
def tilebtn(k,t,sub,badge=''):
    b=f'<span style="position:absolute;top:8px;left:8px;font-size:10.5px;font-weight:700;background:#1F7A3A;color:#fff;border-radius:8px;padding:0 6px;line-height:17px">{badge}</span>' if badge else ''
    return f'''<a href="#" style="position:relative;text-decoration:none;color:#FBF6EC;height:100px;border-radius:16px;{CHUNK};display:flex;flex-direction:column;align-items:center;justify-content:center;gap:5px">{b}
<span style="width:42px;height:42px;border-radius:50%;background:radial-gradient(circle at 35% 30%,#FFF0C2,#E8C06A 45%,#A67C2E);border:1.5px solid #5A3B1C;display:flex;align-items:center;justify-content:center;box-shadow:0 3px 6px #0009">{ic(k,'#3A2616',22,2.1)}</span>
<span style="font-size:14.5px;font-weight:700;line-height:1.1">{t}</span><span style="font-size:11px;color:#D9C29A;line-height:1">{sub}</span></a>
'''
HOME=head('طيرة: الرئيسية المرتبة')+table_svg()+DIM+TROPHY+hero(top=30)+'''<div class="logo" style="position:absolute;top:186px;left:0;right:0;text-align:center;font-family:'Aref Ruqaa',serif;font-weight:700;font-size:66px;line-height:1.1;filter:drop-shadow(0 3px 0 #4A2E16) drop-shadow(0 6px 10px #0009)">طيرة</div>
<div style="position:absolute;top:262px;left:0;right:0;text-align:center;font-size:14px;color:#E2C88E;letter-spacing:.3px">دومينا عراقية · أربعة · فريقين</div>
'''+profile(300)+f'''<a href="#" style="position:absolute;top:388px;left:20px;right:20px;height:64px;border-radius:18px;{GOLDBTN};text-decoration:none;display:flex;align-items:center;justify-content:center;gap:12px">
<span style="font-size:23px;font-weight:700">العب ويا ناس</span><span style="display:flex;align-items:center;gap:5px;font-size:12px;font-weight:700;background:#2E1C0C;color:#F6DE9C;border-radius:10px;padding:2px 8px"><span aria-hidden="true" style="width:7px;height:7px;border-radius:50%;background:#5FD07A"></span>38 أونلاين</span></a>
<div style="position:absolute;top:476px;left:20px;right:20px;display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:10px">
'''+tilebtn('friends','ويا جماعتك','غرفة أو كود','3')+tilebtn('bot','ويا البوتات','تدرّب')+tilebtn('eye','تفرّج','5 طاولات')+f'''</div>
<a href="#" style="position:absolute;top:594px;left:20px;right:20px;height:48px;box-sizing:border-box;border-radius:14px;background:linear-gradient(100deg,#1E3F73F2,#16355FF2);border:1px solid #9CC4FF66;text-decoration:none;color:#EAF2FF;display:flex;align-items:center;gap:10px;padding:0 12px;box-shadow:0 6px 14px #0008">
<svg aria-hidden="true" width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#DDEBFF" stroke-width="1.6" stroke-linecap="round"><path d="M12 2v20M3.3 7l17.4 10M3.3 17L20.7 7M12 2l-2 2M12 2l2 2M12 22l-2-2M12 22l2-2"/></svg>
<span style="flex:1;font-size:13px"><b>موسم الشتاء</b> · اربح 10 ألعاب وخذ إطار الثلج</span><span style="font-size:13px;font-weight:700;background:#DDEBFF;color:#16355F;border-radius:9px;padding:1px 8px">7/10</span></a>
'''+footer(658)+nav()+TAIL
(P/'Home3.dc.html').write_text(HOME)

# Friends page
def sect(t): return f'<div style="font-size:13px;font-weight:700;color:#E2C88E;margin:16px 2px 8px">{t}</div>'
FR=head('طيرة: صفحة العب ويا جماعتك')+table_svg()+'<div aria-hidden="true" style="position:absolute;inset:0;background:#120A04B8"></div>\n'+f'''<div style="position:absolute;top:0;left:0;right:0;height:70px;display:flex;align-items:center;gap:10px;padding:0 14px;background:linear-gradient(180deg,#120B05,#120B0500)">
<a href="#" aria-label="رجوع" style="width:44px;height:44px;border-radius:50%;{CARD};display:flex;align-items:center;justify-content:center">{ic('back','#F0D79A',22,2.2)}</a>
<span style="flex:1;font-size:21px;font-weight:700">العب ويا جماعتك</span></div>
<div style="position:absolute;top:76px;left:20px;right:20px">
<a href="#" style="display:flex;align-items:center;gap:12px;height:76px;box-sizing:border-box;padding:0 14px;border-radius:18px;{GOLDBTN};text-decoration:none">
<span dir="ltr" style="display:flex;gap:3px" aria-hidden="true">{''.join('<span style="width:20px;height:28px;border-radius:5px;background:#2E1C0C;color:#F6DE9C;font-size:15px;font-weight:700;display:flex;align-items:center;justify-content:center">'+c+'</span>' for c in 'KHAN')}</span>
<span style="flex:1"><span style="display:block;font-size:19px;font-weight:700">ارجع لغرفتك</span><span style="display:block;font-size:12px;color:#5A3B1C">سارة ونور بالغرفة هسه</span></span>{ic('back','#2E1C0C',22,2.4).replace('M9 6l6 6-6 6','M15 6l-6 6 6 6')}</a>
<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px;margin-top:12px">
<a href="#" style="text-decoration:none;color:#FBF6EC;height:96px;border-radius:16px;{CHUNK};display:flex;flex-direction:column;align-items:center;justify-content:center;gap:6px"><span style="width:42px;height:42px;border-radius:50%;background:radial-gradient(circle at 35% 30%,#FFF0C2,#E8C06A 45%,#A67C2E);display:flex;align-items:center;justify-content:center">{ic('plus','#3A2616',24,2.4)}</span><span style="font-size:15px;font-weight:700">افتح غرفة جديدة</span></a>
<a href="#" style="text-decoration:none;color:#FBF6EC;height:96px;border-radius:16px;{CHUNK};display:flex;flex-direction:column;align-items:center;justify-content:center;gap:6px"><span style="width:42px;height:42px;border-radius:50%;background:radial-gradient(circle at 35% 30%,#FFF0C2,#E8C06A 45%,#A67C2E);display:flex;align-items:center;justify-content:center">{ic('wifi','#3A2616',22,2.2)}</span><span style="font-size:15px;font-weight:700">بنفس الواي فاي</span></a>
</div>
{sect('عندك كود غرفة؟')}
<div style="display:flex;height:56px;border-radius:16px;overflow:hidden;{CARD}"><label style="flex:1;display:flex;align-items:center;gap:8px;padding:0 14px;font-size:15px;color:#A79274">اكتب الكود هنا<input aria-label="كود الغرفة" style="width:0;opacity:0;border:0"></label><button style="width:92px;border:0;{GOLDBTN};box-shadow:none;font-size:16px;font-weight:700;border-radius:0">ادخل</button></div>
{sect('جماعتك · 3 أونلاين')}
<div style="position:relative">
<div style="display:flex;gap:10px;overflow:hidden">
'''
for n,c,st,btn in [('سارة','#1E3F73','بغرفة KHAN','انضم'),('نور','#7E2430','بالرئيسية','ادعيه'),('عمر','#1A6B3C','يلعب ويا ناس','تفرّج'),('حسن','#55371F','قبل ساعتين','')]:
    on = st!='قبل ساعتين'
    FR+=f'''<div style="flex:none;width:104px;height:150px;box-sizing:border-box;border-radius:16px;{CARD};display:flex;flex-direction:column;align-items:center;justify-content:center;gap:5px;padding:8px">
<span style="position:relative;width:48px;height:48px;border-radius:50%;background:radial-gradient(circle at 35% 30%,{c}, #120B05 140%);border:2px solid #C4923F;display:flex;align-items:center;justify-content:center;font-weight:700;font-size:18px;color:#F0D79A">{n[0]}{'<span style="position:absolute;bottom:0;left:0;width:12px;height:12px;border-radius:50%;background:#5FD07A;border:2px solid #150D06"></span>' if on else ''}</span>
<span style="font-size:15px;font-weight:700;line-height:1.1">{n}</span><span style="font-size:11px;color:{'#9FD9AE' if on else '#9C8866'};line-height:1.1">{st}</span>
{f'<a href="#" style="width:72px;height:30px;border-radius:10px;text-decoration:none;{GOLDBTN};box-shadow:inset 0 1px 0 #FFF8DD,0 3px 0 #5A3B1C;display:flex;align-items:center;justify-content:center;font-size:13px;font-weight:700">{btn}</a>' if btn else '<span style="height:30px"></span>'}</div>
'''
FR+=f'''</div>
<button aria-label="جماعة أكثر" style="position:absolute;left:-10px;top:57px;width:36px;height:36px;border-radius:50%;border:1.5px solid #C4923F;{GOLDBTN};box-shadow:0 4px 10px #000A;display:flex;align-items:center;justify-content:center;padding:0">{ic('back','#2E1C0C',20,2.6).replace('M9 6l6 6-6 6','M15 6l-6 6 6 6')}</button>
<div style="display:flex;justify-content:center;gap:5px;margin-top:8px" aria-hidden="true"><span style="width:16px;height:5px;border-radius:3px;background:#E8C06A"></span><span style="width:5px;height:5px;border-radius:3px;background:#8A6A2A"></span><span style="width:5px;height:5px;border-radius:3px;background:#8A6A2A"></span></div>
</div>
'''
FR+='</div>\n'+nav('none')+TAIL
(P/'Friends3.dc.html').write_text(FR)
