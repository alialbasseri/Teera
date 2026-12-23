import math, sys
sys.path.insert(0,'/home/user/av')
from shim import render
G=0xFFE2B85C; GD=0xFFA67C2E; IV=0xFFFBF6EC
def star(d,cx,cy,r1,r2,paint,n=5):
    cmds=[]
    for i in range(2*n):
        r=r1 if i%2==0 else r2; a=math.radians(-90+i*180/n)
        cmds.append(('M' if i==0 else 'L', cx+r*math.cos(a), cy+r*math.sin(a)))
    cmds.append(('Z',)); d.path(paint,cmds)

def dallah(d):
    """Dallah: the brass coffee pot with its beak."""
    d.ground(0xFF7A2418,0xFF3E0D07)
    # spout: long beak from the body's shoulder up and out to the right
    d.path(('v',[G,GD],30,70),[('M',60,58),('C',70,52,76,40,86,28),('L',89,30),('C',82,42,76,58,64,66),('Z',)])
    # handle on the left
    d.arc(GD,14,38,22,34,100,170,3.6)
    # body: wide belly narrowing to a waist
    body=[('M',40,40),('L',58,40),('C',58,48,70,54,70,68),('C',70,80,62,86,49,86),('C',36,86,28,80,28,68),('C',28,54,40,48,40,40),('Z',)]
    d.path(('l',[0xFFFFF0C2,G,GD],(30,40),(70,86)),body)
    d.rect(0xFF8A5A22,28,66,42,2.2)
    # neck and lid: a cone with a knob
    d.rect(('v',[G,GD],34,42),40,34,18,6)
    d.path(('v',[0xFFFFF0C2,GD],18,34),[('M',38,34),('L',60,34),('L',52,20),('L',46,20),('Z',)])
    d.circle(G,3.4,49,17)
    d.circle(0xFFFFF0C2,1.2,48,16)
    d.line(0x88FFFFFF,36,58,38,74,2.2)
    d.path(GD,body,1.4)

def hookah(d):
    """Narghile: a glass base, a brass stem, the bowl with its coal, the hose."""
    d.ground(0xFF3A1F3C,0xFF170A18)
    # hose
    d.path(0x00000000,[('M',50,58)],None) if False else None
    d.path(0xFF8E2727,[('M',56,62),('C',76,60,86,72,80,86)],3.4)
    d.path(G,[('M',56,62),('C',76,60,86,72,80,86)],1.0)
    d.circle(GD,3,80,87)
    # base: a round glass vase
    d.path(('v',[0x6635A8DE,0x992B4C9B],62,94),[('M',44,62),('L',56,62),('C',56,70,70,74,70,84),('C',70,92,62,95,50,95),('C',38,95,30,92,30,84),('C',30,74,44,70,44,62),('Z',)])
    d.path(('v',[0xAA1B4C7A,0xCC16355F],78,95),[('M',31,82),('L',69,82),('C',69,91,62,95,50,95),('C',38,95,31,91,31,82),('Z',)])
    d.path(0xAAE2B85C,[('M',44,62),('L',56,62),('C',56,70,70,74,70,84),('C',70,92,62,95,50,95),('C',38,95,30,92,30,84),('C',30,74,44,70,44,62),('Z',)],1.2)
    d.line(0x88FFFFFF,37,78,38,88,2)
    # stem with rings
    d.rect(('l',[GD,0xFFFFF0C2,GD],(46,0),(54,0)),46.5,26,7,36)
    for y in (32,42,52): d.rrect(('l',[GD,0xFFFFF0C2,GD],(42,0),(58,0)),42,y,16,4,2)
    # tray and bowl
    d.oval(('l',[GD,G,GD],(30,0),(70,0)),30,24,40,6)
    d.path(0xFF9C4A22,[('M',42,24),('L',58,24),('L',55,15),('L',45,15),('Z',)])
    d.oval(0xFF2E1C0C,43,12,14,5)
    d.circle(0xFFFF7A2A,2.6,47,13.5); d.circle(0xFFFFC23A,1.6,52,13)
    # a breath of smoke
    d.path(0x55FFFFFF,[('M',50,10),('C',44,6,56,2,50,-2)],2.4)

def lantern(d):
    """Ramadan lantern: a brass cage with glowing glass under a dome."""
    d.ground(0xFF16355F,0xFF07152A)
    star(d,22,22,4,1.7,G); star(d,80,30,3,1.3,0xCCE2B85C); star(d,18,70,2.6,1.1,0x99E2B85C)
    d.line(GD,50,4,50,12,1.6)
    d.circle(G,4,50,12,1.6)
    # dome
    d.path(('v',[0xFFFFF0C2,GD],14,32),[('M',34,32),('C',34,22,42,16,50,15),('C',58,16,66,22,66,32),('Z',)])
    d.rect(GD,30,32,40,4)
    # glass body: a hexagonal cage seen front on
    d.path(('r',[0xFFFFE9A8,0xFFE8A030,0xFF8E4A10],(50,56),26),[('M',33,36),('L',67,36),('L',72,50),('L',66,78),('L',34,78),('L',28,50),('Z',)])
    for x1,x2 in ((44,42),(56,58)): d.line(GD,x1,36,x2,78,2)
    d.path(GD,[('M',28,50),('L',72,50)],1.6)
    d.path(G,[('M',33,36),('L',67,36),('L',72,50),('L',66,78),('L',34,78),('L',28,50),('Z',)],2)
    # base and foot
    d.rect(('v',[G,GD],78,84),32,78,36,5)
    d.path(('v',[G,GD],83,92),[('M',38,83),('L',62,83),('L',57,92),('L',43,92),('Z',)])
    d.circle(0x66FFF0C2,10,50,58)

def samovar(d):
    """Samovar: the brass urn the café keeps hot, with its teapot on top and its tap."""
    d.ground(0xFF2E7F86,0xFF123D42)
    # teapot on top
    d.path(('v',[0xFFF4EFE6,0xFFD9CFBF],10,26),[('M',40,26),('C',38,16,44,12,50,12),('C',56,12,62,16,60,26),('Z',)])
    d.path(0xFFD9CFBF,[('M',60,20),('C',66,18,68,14,70,12)],2.4)
    d.circle(0xFF8E2727,2.2,50,10)
    d.rect(0xFF2B4C9B,41,20,18,2)
    # crown
    d.rrect(('l',[GD,0xFFFFF0C2,GD],(38,0),(62,0)),38,26,24,5,2)
    # urn body
    body=[('M',36,31),('L',64,31),('C',72,40,72,62,64,72),('L',36,72),('C',28,62,28,40,36,31),('Z',)]
    d.path(('l',[0xFFFFF0C2,G,GD,0xFF7A5420],(30,30),(72,72)),body)
    for y in (40,62): d.line(0xFF8A5A22,31,y,69,y,1.6)
    d.path(0xFF7A5420,body,1.2)
    # handles
    d.arc(GD,22,36,12,18,90,180,3)
    d.arc(GD,66,36,12,18,270,180,3)
    # tap
    d.rect(GD,64,54,10,3.4); d.rect(GD,72,54,3,7)
    # foot
    d.path(('v',[G,GD],72,90),[('M',40,72),('L',60,72),('L',56,82),('L',66,90),('L',34,90),('L',44,82),('Z',)])
    d.line(0x88FFFFFF,36,40,36,60,2.2)

def malwiya(d):
    """The spiral minaret of Samarra, ramps winding up a cone."""
    d.ground(0xFFF0C27A,0xFFC07A3A)
    d.circle(0x66FFF6D8,14,74,24)
    d.rect(0xFFA8662E,0,86,100,14)
    # the cone, tier by tier
    tiers=[(24,86,76,74),(28,74,72,62),(32,62,68,50),(35.5,50,64.5,39),(39,39,61,29),(42,29,58,21)]
    for x1,yb,x2,yt in tiers:
        k=(x2-x1)
        d.path(('l',[0xFFB9783A,0xFF8C5A2B],(x1,0),(x2,0)),[('M',x1,yb),('L',x2,yb),('L',x2-2,yt),('L',x1+2,yt),('Z',)])
        # the ramp: a band running up across the tier
        d.path(0xFF6B421E,[('M',x1+1,yb-2),('L',x2-1,yt+2.5)],1.8)
        d.path(0x55FFE2A0,[('M',x1+1,yb-4),('L',x2-1,yt+0.5)],1.0)
    # the little room at the top
    d.rect(0xFF8C5A2B,44,13,12,8)
    d.path(0xFF8C5A2B,[('M',43,13),('L',57,13),('L',50,8),('Z',)])
    d.rect(0xFF3B2412,48.5,15,3,6)

def mashoof(d):
    """Mashoof: the marsh boat, long and curved, among the reeds at dusk."""
    d.ground(0xFFE59A4E,0xFF8E3B12)
    d.circle(0x99FFE2A0,13,64,40)
    d.rect(('v',[0xFF2E7F86,0xFF134247],62,100),0,62,100,38)
    for x in (10,16,22,82,88,94):
        h=24+ (x%7)*2
        d.line(0xFF3B2412,x,62,x+2,62-h,1.6)
        d.oval(0xFF5A3B1C,x+0.5,62-h-6,3,8)
    # the boat: a long crescent, high at both ends
    hull=[('M',12,58),('C',26,70,74,70,90,54),('L',92,52),('C',80,74,22,78,10,56),('Z',)]
    d.path(('v',[0xFF3A2616,0xFF1E1309],56,76),hull)
    d.path(0xFFC99A45,[('M',14,60),('C',28,69,72,69,88,56)],1.2)
    # the boatman with his pole
    d.line(0xFF1E1309,58,22,70,72,1.8)
    d.circle(0xFF1E1309,3.6,52,44)
    d.path(0xFF1E1309,[('M',48,48),('L',56,48),('L',58,64),('L',46,64),('Z',)])
    d.path(0x66FFFFFF,[('M',18,80),('L',40,80)],1.2); d.path(0x55FFFFFF,[('M',56,84),('L',82,84)],1.2)

def lyre(d):
    """The golden lyre of Ur: the bull's head, a lapis beard, the strings."""
    d.ground(0xFF16355F,0xFF07152A)
    # soundbox and the uprights
    d.rect(('v',[0xFF6B4423,0xFF3A2616],70,90),24,70,58,16)
    d.rect(0xFFC99A45,24,70,58,2.4)
    d.path(0xFF4A2E17,[('M',78,70),('L',84,18),('L',88,18),('L',82,70),('Z',)])
    d.path(0xFF4A2E17,[('M',56,70),('L',58,22),('L',62,22),('L',60,70),('Z',)])
    d.rect(0xFF6B4423,54,16,38,5)
    for i in range(5):
        x=63+i*3.8
        d.line(0xCCFBF6EC,x,20,x-0.6,70,0.8)
    # the bull's head, gold, on the front
    head=[('M',20,40),('C',20,30,28,26,34,26),('C',40,26,48,30,48,40),('C',48,50,42,58,34,60),('C',26,58,20,50,20,40),('Z',)]
    d.path(('l',[0xFFFFF0C2,G,GD],(20,26),(48,60)),head)
    d.path(G,[('M',22,32),('C',14,26,12,18,16,12)],3)
    d.path(G,[('M',46,32),('C',54,26,56,18,52,12)],3)
    d.circle(0xFF16355F,2.2,28,38); d.circle(0xFF16355F,2.2,40,38)
    # the lapis beard
    d.path(('v',[0xFF2B5DA8,0xFF0B1830],56,80),[('M',26,56),('L',42,56),('L',40,80),('L',28,80),('Z',)])
    for y in (62,68,74): d.line(0xFF6FA8FF,28,y,40,y,1)
    d.path(GD,head,1.2)

def ishtar(d):
    """The Ishtar gate: glazed lapis bricks, gold rosettes, the arch."""
    d.ground(0xFFF1D9A6,0xFFE0B878)
    wall=[('M',10,96),('L',10,28),('L',90,28),('L',90,96),('Z',)]
    d.path(('v',[0xFF2B5DA8,0xFF16355F],28,96),wall)
    # crenellations
    for x in range(10,90,10):
        d.path(('v',[0xFF2B5DA8,0xFF16355F],18,28),[('M',x+1,28),('L',x+1,22),('L',x+4,19),('L',x+6,19),('L',x+9,22),('L',x+9,28),('Z',)])
    # brick lines
    for y in range(34,96,6): d.line(0x5507152A,10,y,90,y,0.8)
    # a row of gold rosettes
    for x in (20,38,62,80):
        for i in range(8):
            d.rotate(i*45,x,40)
            d.oval(G,x-1.6,40-5.4,3.2,5.4)
            d.restore()
        d.circle(0xFFFFF0C2,1.6,x,40)
    # the arch, a dark doorway with a gold edge
    arch=[('M',34,96),('L',34,64),('C',34,52,42,48,50,48),('C',58,48,66,52,66,64),('L',66,96),('Z',)]
    d.path(('v',[0xFF0B1830,0xFF050A14],48,96),arch)
    d.path(G,[('M',34,96),('L',34,64),('C',34,52,42,48,50,48),('C',58,48,66,52,66,64),('L',66,96)],2.2)
    # a golden aurochs walking on the wall, small, left and right
    for x0 in (14,70):
        d.rrect(G,x0+1,74,14,7,3); d.rect(G,x0+2,80,1.6,5); d.rect(G,x0+12,80,1.6,5); d.circle(G,2.6,x0+15.5,73)
NEW=[dallah,hookah,lantern,samovar,malwiya,mashoof,lyre,ishtar]
if __name__=='__main__':
    render(NEW,'/home/user/av/new.png')
