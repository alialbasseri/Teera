"""Add the Kurdish letters ڕ ڵ ێ ۆ ە to El Messiri, built from El Messiri's own glyphs.

ە = heh (isolated / final forms). ڕ ڵ ێ ۆ = the base letter's own forms plus a small v
mark drawn to the weight of the font's Arabic dots. Usage: patch_kurdish.py in.ttf out.ttf
"""
import sys
from fontTools.ttLib import TTFont
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib.tables._g_l_y_f import GlyphComponent, Glyph
from fontTools.ttLib.tables import otTables

src, out = sys.argv[1], sys.argv[2]
f = TTFont(src)
glyf, hmtx, cmap = f['glyf'], f['hmtx'], f['cmap']
bold = 'bold' in src.lower()
order = f.getGlyphOrder()

# --- the v mark, sized from the font's own dot ---------------------------------
dot = glyf['dotabovear']
dw = dot.xMax - dot.xMin                    # dot width (124 medium, 146 bold)
W = round(dw * 1.30); H = round(dw * 1.0); t = round(dw * (0.36 if bold else 0.32))
pen = TTGlyphPen(None)
# a chevron, outer contour clockwise (TrueType), centred on x = 0, bottom at y = 0
pen.moveTo((-W // 2, H)); pen.lineTo((-W // 2 + t, H)); pen.lineTo((0, round(t * 1.45)))
pen.lineTo((W // 2 - t, H)); pen.lineTo((W // 2, H)); pen.lineTo((t // 2 + 6, 0))
pen.lineTo((-t // 2 - 6, 0)); pen.closePath()
vg = pen.glyph()

def add_glyph(name, g, adv, lsb=None):
    glyf[name] = g
    g.recalcBounds(glyf)
    hmtx[name] = (adv, g.xMin if hasattr(g, 'xMin') else 0)
    if name not in order:
        order.append(name)

add_glyph('vmark.ku', vg, 0)

def comp(name, x, y):
    c = GlyphComponent(); c.glyphName = name; c.x = x; c.y = y; c.flags = 0
    return c

def top_x(gname):
    """x of the glyph's highest points (the lam's stem, the waw's head)."""
    g = glyf[gname]; coords, _, _ = g.getCoordinates(glyf)
    ymax = max(y for _, y in coords)
    xs = [x for x, y in coords if y > ymax - 45]
    return round(sum(xs) / len(xs)), ymax

def make(name, base, place):
    """Composite: base glyph + v mark at place(base) -> (x, y of the mark's bottom)."""
    x, y = place(base)
    g = Glyph(); g.numberOfContours = -1; g.components = [comp(base, 0, 0), comp('vmark.ku', x, y)]
    add_glyph(name, g, hmtx[base][0])
    return name

gap = round(dw * 0.45)

def above_lamalef(base):
    g = glyf[base]; coords, _, _ = g.getCoordinates(glyf)
    ymax = max(y for _, y in coords)
    xs = sorted(x for x, y in coords if y > ymax - 45)
    right = [x for x in xs if x > (xs[0] + xs[-1]) / 2]
    return round(sum(right) / len(right)), ymax + gap

def above(base):
    x, ymax = top_x(base)
    return x, ymax + gap

def below_reh(base):
    g = glyf[base]
    # under the start of the stroke (the right side), just below the baseline
    return round(g.xMin + (g.xMax - g.xMin) * 0.55), -H - round(gap * 0.5)

def below_dots(dots_x, dots_y):
    # where the font puts ی's two dots, the v goes instead
    return lambda base: (dots_x, dots_y - H + round(dw * 0.25))

def below_bowl(base):
    # isolated / final ێ: under the bowl of ی, like the dots of ي
    g = glyf['uni064A'] if 'uni064A' in glyf.keys() else None
    if g is not None and g.isComposite():
        for c in g.components:
            if 'dots' in c.glyphName:
                return c.x, c.y - H + round(dw * 0.25)
    gb = glyf[base]
    return round(gb.xMin + (gb.xMax - gb.xMin) * 0.45), gb.yMin - H - round(gap * 0.3)

def below_bowl_fina(base):
    g = glyf['uniFEF2'] if 'uniFEF2' in glyf.keys() else None
    if g is not None and g.isComposite():
        for c in g.components:
            if 'dots' in c.glyphName:
                return c.x, c.y - H + round(dw * 0.25)
    gb = glyf[base]
    return round(gb.xMin + (gb.xMax - gb.xMin) * 0.45), gb.yMin - H - round(gap * 0.3)

gsub = f['GSUB'].table.LookupList.Lookup
init, medi, fina = gsub[8].SubTable[0].mapping, gsub[9].SubTable[0].mapping, gsub[10].SubTable[0].mapping
rlig = gsub[11].SubTable[0].ligatures

def dots_of(gname):
    for c in glyf[gname].components:
        if 'dots' in c.glyphName:
            return c.x, c.y

new = {}
# ڕ reh with small v below: isolated + final
new[0x0695] = make('uni0695', 'uni0631', below_reh)
fina['uni0695'] = make('uni0695.fina', 'uniFEAE', below_reh)
# ۆ oe: waw + v above
new[0x06C6] = make('uni06C6', 'uni0648', above)
fina['uni06C6'] = make('uni06C6.fina', 'uniFEEE', above)
# ڵ lam with small v: all four forms + the lam-alef ligatures
new[0x06B5] = make('uni06B5', 'uni0644', above)
init['uni06B5'] = make('uni06B5.init', 'uniFEDF', above)
medi['uni06B5'] = make('uni06B5.medi', 'uniFEE0', above)
fina['uni06B5'] = make('uni06B5.fina', 'uniFEDE', above)
for form, liglist in (('uniFEDF', 'uni06B5.init'), ('uniFEE0', 'uni06B5.medi')):
    adds = []
    for lig in rlig[form]:
        if lig.Component == ['uniFE8E']:
            L = otTables.Ligature(); L.Component = ['uniFE8E']
            L.LigGlyph = make(lig.LigGlyph + '.ku', lig.LigGlyph, above_lamalef)
            adds.append(L)
    rlig[liglist] = adds

# ێ yeh with small v: the v takes the dots' place in init/medi, under the bowl otherwise
dx, dy = dots_of('uniFBFE'); init['uni06CE'] = make('uni06CE.init', 'uni066E.init', below_dots(dx, dy))
dx, dy = dots_of('uniFBFF'); medi['uni06CE'] = make('uni06CE.medi', 'uni066E.medi', below_dots(dx, dy))
new[0x06CE] = make('uni06CE', 'uni0649', above)
fina['uni06CE'] = make('uni06CE.fina', 'uniFEF0', above)
# ە ae: heh's isolated and final forms (it joins only to the letter before it)
new[0x06D5] = 'uni0647'

f.setGlyphOrder(order)
for t in cmap.tables:
    if t.isUnicode():
        for cp, g in new.items():
            t.cmap[cp] = g
# keep GDEF classes: new letters are bases, the mark is a mark
gdef = f['GDEF'].table
if gdef.GlyphClassDef:
    cd = gdef.GlyphClassDef.classDefs
    for g in ['uni0695', 'uni0695.fina', 'uni06C6', 'uni06C6.fina', 'uni06B5', 'uni06B5.init', 'uni06B5.medi',
              'uni06B5.fina', 'uni06CE', 'uni06CE.init', 'uni06CE.medi', 'uni06CE.fina', 'uniFEFB.ku', 'uniFEFC.ku']:
        if g in glyf.keys():
            cd[g] = 1
    cd['vmark.ku'] = 3
f['maxp'].numGlyphs = len(order)
f['post'].formatType = 3.0 if f['post'].formatType == 3.0 else f['post'].formatType
f.save(out)
print('saved', out, 'v', W, H, t)
