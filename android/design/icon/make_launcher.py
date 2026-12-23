#!/usr/bin/env python3
"""Generates the launcher icon: "Heading", a fanned stack of note cards under a
bold # heading, on an amber-to-vermilion gradient.

One description of the shapes (below) becomes both the Android vector
drawables and an SVG preview, so the two can't drift apart. Run it from
anywhere after changing a shape or colour, and commit what it writes:

    python3 android/design/icon/make_launcher.py

Writes, under android/app/src/main/res/:
    drawable/ic_launcher_background.xml   the gradient
    drawable/ic_launcher_foreground.xml   the cards and the #
    drawable/ic_launcher_monochrome.xml   a one-colour version for themed icons
                                          (Android 13+), which the system tints
    mipmap-anydpi-v26/ic_launcher.xml     the adaptive icon, and _round.xml
and, next to this script, preview.svg (both colour layers, with the 66-unit
safe zone dashed) and preview-monochrome.svg.

Everything is drawn on the 108 x 108 adaptive-icon grid. Launchers show the
middle 72 units through a mask of their own shape, and every mask shows the
circle of diameter 66 in the middle in full, so everything that matters stays
inside it. Only shapes VectorDrawable supports are used: paths, rounded
rectangles turned into paths, rotated groups, solid fills with alpha, round-
capped strokes, and linear and radial gradients.
"""

from pathlib import Path
from xml.sax.saxutils import quoteattr

HERE = Path(__file__).resolve().parent
RES = HERE.parent.parent / "app" / "src" / "main" / "res"

# Palette, shared with the Amber themes in app/src/main/assets/themes/.
AMBER = "#FFB547"
VERMILION = "#E4572E"
CARD = "#FFFFFF"
CARD_BEHIND = "#FFF3E6"
SHADOW = "#6B1E0A"
TEXT_LINE = "#D9CFC6"


# --- Shapes --------------------------------------------------------------
# A shape is a dict: {"d": path data} plus "fill" (a colour or a gradient)
# and "alpha", or "stroke", "width" and "alpha" for a round-capped stroke.
# A group is {"rotate": degrees, "pivot": (x, y), "children": [...]}.

def rounded_rect(x, y, w, h, r):
    """Path data for a rectangle with corner radius r."""
    return (
        f"M{x + r:g},{y:g} H{x + w - r:g} A{r:g},{r:g} 0 0 1 {x + w:g},{y + r:g} "
        f"V{y + h - r:g} A{r:g},{r:g} 0 0 1 {x + w - r:g},{y + h:g} "
        f"H{x + r:g} A{r:g},{r:g} 0 0 1 {x:g},{y + h - r:g} "
        f"V{y + r:g} A{r:g},{r:g} 0 0 1 {x + r:g},{y:g} Z"
    )


FULL = "M0,0 H108 V108 H0 Z"
CARD_RECT = (34, 31, 40, 48, 6)  # x, y, w, h, corner radius
HASH = "M45.5,38 L42.9,55 M53.5,38 L50.9,55 M41.5,43.5 H55.5 M40.3,50 H54.3"

BACKGROUND = [
    {"d": FULL, "fill": {"type": "linear", "start": (0, 0), "end": (108, 108),
                         "stops": [(0, AMBER, 1), (1, VERMILION, 1)]}},
    # A soft highlight from the top left.
    {"d": FULL, "fill": {"type": "radial", "center": (32.4, 21.6), "radius": 75.6,
                         "stops": [(0, "#FFFFFF", 0.25), (1, "#FFFFFF", 0)]}},
]

FOREGROUND = [
    # The two cards fanned out behind.
    {"rotate": -12, "pivot": (54, 56), "children": [
        {"d": rounded_rect(*CARD_RECT), "fill": CARD_BEHIND, "alpha": 0.55}]},
    {"rotate": 7, "pivot": (54, 56), "children": [
        {"d": rounded_rect(*CARD_RECT), "fill": CARD_BEHIND, "alpha": 0.8}]},
    # The front card, its shadow, and what's written on it.
    {"d": rounded_rect(34, 34, 40, 48, 6), "fill": SHADOW, "alpha": 0.25},
    {"d": rounded_rect(*CARD_RECT), "fill": CARD},
    {"d": HASH, "stroke": VERMILION, "width": 3.4},
    {"d": rounded_rect(58, 44.5, 10, 4, 2), "fill": VERMILION, "alpha": 0.45},
    {"d": rounded_rect(40, 61, 28, 3.2, 1.6), "fill": TEXT_LINE},
    {"d": rounded_rect(40, 67.5, 21, 3.2, 1.6), "fill": TEXT_LINE},
]

# Themed icons: Android tints this layer with the wallpaper's colours and uses
# only its alpha, so it is drawn in white. The fanned cards can't be told apart
# in one colour, so it keeps the front card (as an outline), the # and the lines.
MONOCHROME = [
    # The outline sits a little outside the colour card, so the # has room.
    {"d": rounded_rect(34.1, 31.1, 39.8, 47.8, 5.6), "stroke": "#FFFFFF", "width": 3.2},
    {"d": HASH, "stroke": "#FFFFFF", "width": 3.4},
    {"d": rounded_rect(58, 44.5, 10, 4, 2), "fill": "#FFFFFF", "alpha": 0.6},
    {"d": rounded_rect(40, 61, 28, 3.2, 1.6), "fill": "#FFFFFF"},
    {"d": rounded_rect(40, 67.5, 21, 3.2, 1.6), "fill": "#FFFFFF"},
]


# --- VectorDrawable ------------------------------------------------------

def argb(colour, alpha=1.0):
    """"#RRGGBB" and an alpha as VectorDrawable's "#AARRGGBB"."""
    return f"#{round(alpha * 255):02X}{colour.lstrip('#').upper()}"


def vd_gradient(g, indent):
    pad = " " * indent
    if g["type"] == "linear":
        (sx, sy), (ex, ey) = g["start"], g["end"]
        attrs = (f'android:type="linear" android:startX="{sx:g}" android:startY="{sy:g}" '
                 f'android:endX="{ex:g}" android:endY="{ey:g}"')
    else:
        (cx, cy) = g["center"]
        attrs = (f'android:type="radial" android:centerX="{cx:g}" android:centerY="{cy:g}" '
                 f'android:gradientRadius="{g["radius"]:g}"')
    items = "\n".join(
        f'{pad}        <item android:offset="{o:g}" android:color="{argb(c, a)}" />'
        for o, c, a in g["stops"])
    return (f'{pad}<aapt:attr name="android:fillColor">\n'
            f'{pad}    <gradient {attrs}>\n{items}\n'
            f'{pad}    </gradient>\n'
            f'{pad}</aapt:attr>')


def vd_node(n, indent=4):
    pad = " " * indent
    if "children" in n:
        px, py = n["pivot"]
        inner = "\n".join(vd_node(c, indent + 4) for c in n["children"])
        return (f'{pad}<group android:rotation="{n["rotate"]:g}" '
                f'android:pivotX="{px:g}" android:pivotY="{py:g}">\n{inner}\n{pad}</group>')
    attrs = [f'android:pathData={quoteattr(n["d"])}']
    if "stroke" in n:
        attrs += [f'android:strokeColor="{argb(n["stroke"])}"',
                  f'android:strokeWidth="{n["width"]:g}"',
                  'android:strokeLineCap="round"', 'android:strokeLineJoin="round"',
                  'android:fillColor="#00000000"']
        if n.get("alpha", 1) != 1:
            attrs.append(f'android:strokeAlpha="{n["alpha"]:g}"')
    elif isinstance(n["fill"], dict):
        body = vd_gradient(n["fill"], indent + 4)
        return f'{pad}<path {" ".join(attrs)}>\n{body}\n{pad}</path>'
    else:
        attrs.append(f'android:fillColor="{argb(n["fill"])}"')
        if n.get("alpha", 1) != 1:
            attrs.append(f'android:fillAlpha="{n["alpha"]:g}"')
    sep = "\n" + pad + "    "
    return f"{pad}<path{sep}{sep.join(attrs)} />"


def vector_drawable(nodes, what):
    uses_gradient = any(isinstance(n.get("fill"), dict) for n in nodes)
    ns = '\n    xmlns:aapt="http://schemas.android.com/aapt"' if uses_gradient else ""
    body = "\n".join(vd_node(n) for n in nodes)
    return f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Launcher icon {what}. Generated by android/design/icon/make_launcher.py:
     edit that and run it again, rather than editing this file. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"{ns}
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
{body}
</vector>
'''


ADAPTIVE = '''<?xml version="1.0" encoding="utf-8"?>
<!-- Generated by android/design/icon/make_launcher.py. -->
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
'''


# --- SVG preview ---------------------------------------------------------

def svg_node(n, defs):
    if "children" in n:
        px, py = n["pivot"]
        inner = "".join(svg_node(c, defs) for c in n["children"])
        return f'<g transform="rotate({n["rotate"]:g} {px:g} {py:g})">{inner}</g>'
    if "stroke" in n:
        return (f'<path d="{n["d"]}" fill="none" stroke="{n["stroke"]}" '
                f'stroke-width="{n["width"]:g}" stroke-linecap="round" '
                f'stroke-linejoin="round" stroke-opacity="{n.get("alpha", 1):g}"/>')
    fill = n["fill"]
    if isinstance(fill, dict):
        gid = f"g{len(defs)}"
        stops = "".join(f'<stop offset="{o:g}" stop-color="{c}" stop-opacity="{a:g}"/>'
                        for o, c, a in fill["stops"])
        if fill["type"] == "linear":
            (sx, sy), (ex, ey) = fill["start"], fill["end"]
            defs.append(f'<linearGradient id="{gid}" gradientUnits="userSpaceOnUse" '
                        f'x1="{sx:g}" y1="{sy:g}" x2="{ex:g}" y2="{ey:g}">{stops}</linearGradient>')
        else:
            (cx, cy) = fill["center"]
            defs.append(f'<radialGradient id="{gid}" gradientUnits="userSpaceOnUse" '
                        f'cx="{cx:g}" cy="{cy:g}" r="{fill["radius"]:g}">{stops}</radialGradient>')
        fill = f"url(#{gid})"
    return f'<path d="{n["d"]}" fill="{fill}" fill-opacity="{n.get("alpha", 1):g}"/>'


def svg(layers, ground=None):
    defs = []
    body = "".join(svg_node(n, defs) for layer in layers for n in layer)
    under = f'<rect width="108" height="108" fill="{ground}"/>' if ground else ""
    guide = ('<circle cx="54" cy="54" r="33" fill="none" stroke="#FF2D55" '
             'stroke-width="0.6" stroke-dasharray="2 1.5"/>')
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="432" height="432" '
            f'viewBox="0 0 108 108"><defs>{"".join(defs)}</defs>{under}{body}{guide}</svg>\n')


def main():
    out = {
        RES / "drawable" / "ic_launcher_background.xml":
            vector_drawable(BACKGROUND, "background: the amber-to-vermilion gradient"),
        RES / "drawable" / "ic_launcher_foreground.xml":
            vector_drawable(FOREGROUND, "foreground: the fanned note cards and the # heading"),
        RES / "drawable" / "ic_launcher_monochrome.xml":
            vector_drawable(MONOCHROME, "monochrome layer, for themed icons (tinted by the system)"),
        RES / "mipmap-anydpi-v26" / "ic_launcher.xml": ADAPTIVE,
        RES / "mipmap-anydpi-v26" / "ic_launcher_round.xml": ADAPTIVE,
        HERE / "preview.svg": svg([BACKGROUND, FOREGROUND]),
        HERE / "preview-monochrome.svg": svg([MONOCHROME], ground="#3B4A63"),
    }
    for path, text in out.items():
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text)
        print("wrote", path.relative_to(HERE.parent.parent.parent))


if __name__ == "__main__":
    main()
