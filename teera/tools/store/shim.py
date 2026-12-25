import cairo, math
def col(c):
    a=((c>>24)&255)/255; r=((c>>16)&255)/255; g=((c>>8)&255)/255; b=(c&255)/255
    return (r,g,b,a)
class D:
    def __init__(s,ctx): s.c=ctx
    def _src(s,paint,bounds=None):
        c=s.c
        if isinstance(paint,int): c.set_source_rgba(*col(paint))
        else:
            kind,cols,a,b=paint
            if kind=='v': g=cairo.LinearGradient(0,a,0,b)
            elif kind=='l': g=cairo.LinearGradient(a[0],a[1],b[0],b[1])
            elif kind=='r': g=cairo.RadialGradient(a[0],a[1],0,a[0],a[1],b)
            n=len(cols)
            for i,cc in enumerate(cols): g.add_color_stop_rgba(i/(n-1),*col(cc))
            c.set_source(g)
    def _do(s,paint,stroke):
        s._src(paint)
        if stroke: s.c.set_line_width(stroke); s.c.set_line_cap(cairo.LINE_CAP_ROUND); s.c.set_line_join(cairo.LINE_JOIN_ROUND); s.c.stroke()
        else: s.c.fill()
    def rect(s,paint,x,y,w,h,stroke=None): s.c.rectangle(x,y,w,h); s._do(paint,stroke)
    def rrect(s,paint,x,y,w,h,r,stroke=None):
        c=s.c; c.new_sub_path(); c.arc(x+w-r,y+r,r,-math.pi/2,0); c.arc(x+w-r,y+h-r,r,0,math.pi/2); c.arc(x+r,y+h-r,r,math.pi/2,math.pi); c.arc(x+r,y+r,r,math.pi,1.5*math.pi); c.close_path(); s._do(paint,stroke)
    def circle(s,paint,r,cx,cy,stroke=None): s.c.new_sub_path(); s.c.arc(cx,cy,r,0,2*math.pi); s._do(paint,stroke)
    def oval(s,paint,x,y,w,h,stroke=None):
        c=s.c; c.save(); c.translate(x+w/2,y+h/2); c.scale(w/2,h/2); c.new_sub_path(); c.arc(0,0,1,0,2*math.pi); c.restore(); s._do(paint,stroke)
    def line(s,paint,x1,y1,x2,y2,w): s.c.move_to(x1,y1); s.c.line_to(x2,y2); s._do(paint,w)
    def path(s,paint,cmds,stroke=None):
        c=s.c; c.new_path()
        for cmd in cmds:
            op=cmd[0]; a=cmd[1:]
            if op=='M': c.move_to(*a)
            elif op=='L': c.line_to(*a)
            elif op=='C': c.curve_to(*a)
            elif op=='Q':
                x0,y0=c.get_current_point(); x1,y1,x2,y2=a
                c.curve_to(x0+2/3*(x1-x0),y0+2/3*(y1-y0),x2+2/3*(x1-x2),y2+2/3*(y1-y2),x2,y2)
            elif op=='Z': c.close_path()
        s._do(paint,stroke)
    def arc(s,paint,x,y,w,h,start,sweep,stroke):
        c=s.c; c.save(); c.translate(x+w/2,y+h/2); c.scale(w/2,h/2); c.new_path()
        a0=math.radians(start); a1=math.radians(start+sweep)
        if sweep>=0: c.arc(0,0,1,a0,a1)
        else: c.arc_negative(0,0,1,a0,a1)
        c.restore(); s._do(paint,stroke)
    def rotate(s,deg,cx,cy): s.c.save(); s.c.translate(cx,cy); s.c.rotate(math.radians(deg)); s.c.translate(-cx,-cy)
    def restore(s): s.c.restore()
    def ground(s,top,bottom): s.rect(('v',[top,bottom],0,100),0,0,100,100)
def render(fns, out, cell=180, names=None):
    n=len(fns); cols=4; rows=(n+cols-1)//cols
    surf=cairo.ImageSurface(cairo.FORMAT_ARGB32, cols*(cell+20)+20, rows*(cell+20)+20)
    c=cairo.Context(surf); c.set_source_rgb(0.12,0.08,0.04); c.paint()
    for i,f in enumerate(fns):
        x=20+(i%cols)*(cell+20); y=20+(i//cols)*(cell+20)
        c.save(); c.translate(x,y)
        c.new_path(); c.arc(cell/2,cell/2,cell/2,0,2*math.pi); c.clip()
        c.scale(cell/100,cell/100); f(D(c)); c.restore()
    surf.write_to_png(out)
