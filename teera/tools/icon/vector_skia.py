"""
Draws an Android vector drawable (the launcher icon's own XML) with Skia, the engine
Compose and Android draw with, so the iPhone, web and Windows icons are the very same art.

    from vector_skia import draw_vector
    draw_vector(canvas, xml_text, size_px)
"""
import re
import xml.etree.ElementTree as ET

import skia

A = "{http://schemas.android.com/apk/res/android}"


def _colour(s):
    s = s.lstrip("#")
    if len(s) == 6:
        s = "FF" + s
    return skia.Color4f.FromColor(int(s, 16))


def _num(el, name, default=0.0):
    v = el.get(A + name)
    return float(v) if v is not None else default


def _gradient(g, alpha):
    stops = g.findall("item")
    colours = []
    for it in stops:
        c = _colour(it.get(A + "color"))
        colours.append(skia.Color4f(c.fR, c.fG, c.fB, c.fA * alpha).toColor())
    pos = [float(it.get(A + "offset")) for it in stops]
    kind = g.get(A + "type", "linear")
    if kind == "radial":
        return skia.GradientShader.MakeRadial(
            (_num(g, "centerX"), _num(g, "centerY")), _num(g, "gradientRadius"), colours, pos)
    return skia.GradientShader.MakeLinear(
        [(_num(g, "startX"), _num(g, "startY")), (_num(g, "endX"), _num(g, "endY"))], colours, pos)


def _parse(d):
    """SVG path data as the icon uses it: M m L l H h V v A a Z z."""
    tokens = re.findall(r"[MmLlHhVvAaZz]|-?\d*\.?\d+(?:e-?\d+)?", d)
    path, i, cmd = skia.Path(), 0, None
    x = y = sx = sy = 0.0

    def nums(n):
        nonlocal i
        out = [float(t) for t in tokens[i:i + n]]
        i += n
        return out

    while i < len(tokens):
        if tokens[i].isalpha():
            cmd = tokens[i]
            i += 1
            if cmd in "Zz":
                path.close()
                x, y = sx, sy
                continue
        rel = cmd.islower()
        c = cmd.upper()
        if c == "M":
            px, py = nums(2)
            x, y = (x + px, y + py) if rel else (px, py)
            path.moveTo(x, y)
            sx, sy = x, y
            cmd = "l" if rel else "L"
        elif c == "L":
            px, py = nums(2)
            x, y = (x + px, y + py) if rel else (px, py)
            path.lineTo(x, y)
        elif c == "H":
            (px,) = nums(1)
            x = x + px if rel else px
            path.lineTo(x, y)
        elif c == "V":
            (py,) = nums(1)
            y = y + py if rel else py
            path.lineTo(x, y)
        elif c == "A":
            rx, ry, rot, large, sweep, px, py = nums(7)
            x, y = (x + px, y + py) if rel else (px, py)
            path.arcTo(rx, ry, rot,
                       skia.Path.ArcSize.kLarge_ArcSize if large else skia.Path.ArcSize.kSmall_ArcSize,
                       skia.PathDirection.kCW if sweep else skia.PathDirection.kCCW, x, y)
        else:
            raise ValueError("path command " + cmd)
    return path


def _path(canvas, el):
    path = _parse(el.get(A + "pathData"))
    if el.get(A + "fillType") == "evenOdd":
        path.setFillType(skia.PathFillType.kEvenOdd)
    alpha = _num(el, "fillAlpha", 1.0)
    grad = None
    for attr in el:
        if attr.tag == "{http://schemas.android.com/aapt}attr" and attr.get("name") == "android:fillColor":
            grad = attr.find("gradient")
    fill = el.get(A + "fillColor")
    if grad is not None or fill is not None:
        p = skia.Paint(AntiAlias=True)
        if grad is not None:
            p.setShader(_gradient(grad, alpha))
        else:
            c = _colour(fill)
            p.setColor4f(skia.Color4f(c.fR, c.fG, c.fB, c.fA * alpha))
        canvas.drawPath(path, p)
    stroke = el.get(A + "strokeColor")
    if stroke is not None:
        p = skia.Paint(AntiAlias=True, Style=skia.Paint.kStroke_Style, StrokeWidth=_num(el, "strokeWidth", 1))
        p.setColor4f(_colour(stroke))
        canvas.drawPath(path, p)


def _children(canvas, node):
    for el in node:
        if el.tag == "path":
            _path(canvas, el)
        elif el.tag == "group":
            canvas.save()
            px, py = _num(el, "pivotX"), _num(el, "pivotY")
            canvas.translate(_num(el, "translateX") + px, _num(el, "translateY") + py)
            canvas.rotate(_num(el, "rotation"))
            canvas.scale(_num(el, "scaleX", 1), _num(el, "scaleY", 1))
            canvas.translate(-px, -py)
            _children(canvas, el)
            canvas.restore()


def draw_vector(canvas, xml_text):
    """Draws in the vector's own viewport units (108 for the launcher layers)."""
    xml_text = re.sub(r"<\?xml[^>]*\?>", "", xml_text)
    root = ET.fromstring(xml_text)
    _children(canvas, root)
