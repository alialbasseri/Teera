import sys
sys.path.insert(0,'/home/user/av')
import new
def f(v):
    s=('%.2f'%v).rstrip('0').rstrip('.')
    if s=='-0': s='0'
    return s+'f'
def c(v): return 'Color(0x%08X)'%(v & 0xFFFFFFFF)
class K:
    def __init__(s): s.out=[]; s.ind=1
    def w(s,line): s.out.append('    '*s.ind+line)
    def paint(s,p):
        if isinstance(p,int): return c(p)
        kind,cols,a,b=p
        cl='listOf('+', '.join(c(x) for x in cols)+')'
        if kind=='v': return 'Brush.verticalGradient(%s, startY = %s, endY = %s)'%(cl,f(a),f(b))
        if kind=='l': return 'Brush.linearGradient(%s, Offset(%s, %s), Offset(%s, %s))'%(cl,f(a[0]),f(a[1]),f(b[0]),f(b[1]))
        if kind=='r': return 'Brush.radialGradient(%s, Offset(%s, %s), %s)'%(cl,f(a[0]),f(a[1]),f(b))
    def st(s,stroke): return '' if not stroke else ', style = Stroke(%s, cap = StrokeCap.Round, join = StrokeJoin.Round)'%f(stroke)
    def rect(s,p,x,y,w,h,stroke=None): s.w('drawRect(%s, Offset(%s, %s), Size(%s, %s)%s)'%(s.paint(p),f(x),f(y),f(w),f(h),s.st(stroke)))
    def rrect(s,p,x,y,w,h,r,stroke=None): s.w('drawRoundRect(%s, Offset(%s, %s), Size(%s, %s), CornerRadius(%s)%s)'%(s.paint(p),f(x),f(y),f(w),f(h),f(r),s.st(stroke)))
    def circle(s,p,r,cx,cy,stroke=None): s.w('drawCircle(%s, %s, Offset(%s, %s)%s)'%(s.paint(p),f(r),f(cx),f(cy),s.st(stroke)))
    def oval(s,p,x,y,w,h,stroke=None): s.w('drawOval(%s, Offset(%s, %s), Size(%s, %s)%s)'%(s.paint(p),f(x),f(y),f(w),f(h),s.st(stroke)))
    def line(s,p,x1,y1,x2,y2,wd): s.w('drawLine(%s, Offset(%s, %s), Offset(%s, %s), %s, cap = StrokeCap.Round)'%(s.paint(p),f(x1),f(y1),f(x2),f(y2),f(wd)))
    def path(s,p,cmds,stroke=None):
        parts=[]
        for cmd in cmds:
            op=cmd[0]; a=cmd[1:]
            if op=='M': parts.append('moveTo(%s, %s)'%(f(a[0]),f(a[1])))
            elif op=='L': parts.append('lineTo(%s, %s)'%(f(a[0]),f(a[1])))
            elif op=='C': parts.append('cubicTo(%s)'%', '.join(f(x) for x in a))
            elif op=='Q': parts.append('quadraticBezierTo(%s)'%', '.join(f(x) for x in a))
            elif op=='Z': parts.append('close()')
        s.w('drawPath(Path().apply { %s }, %s%s)'%('; '.join(parts),s.paint(p),s.st(stroke)))
    def arc(s,p,x,y,w,h,start,sweep,stroke): s.w('drawArc(%s, %s, %s, false, Offset(%s, %s), Size(%s, %s)%s)'%(s.paint(p),f(start),f(sweep),f(x),f(y),f(w),f(h),s.st(stroke)))
    def rotate(s,deg,cx,cy): s.w('rotate(%s, Offset(%s, %s)) {'%(f(deg),f(cx),f(cy))); s.ind+=1
    def restore(s): s.ind-=1; s.w('}')
    def ground(s,top,bottom): s.w('ground(%s, %s)'%(c(top),c(bottom)))
out=[]
for fn in new.NEW:
    k=K(); fn(k)
    out.append('/** %s */'%fn.__doc__.strip())
    out.append('private fun DrawScope.%s() {'%fn.__name__)
    out+=k.out
    out.append('}')
    out.append('')
print('\n'.join(out))
