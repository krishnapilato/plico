"""Plico's icon, drawn once and written as an Android vector, a monochrome vector and an SVG for the site.

python site/scripts/icon.py . preview.svg   (from the root of the repository; then make site/public/icon-180.png)
"""
import re
import sys

def tidy(d):
    return re.sub(r"-?\d+\.\d+", lambda m: f"{float(m.group()):.2f}".rstrip("0").rstrip("."), d)

def rect(x, y, w, h, r=0):
    if not r:
        return f"M{x},{y}h{w}v{h}h{-w}z"
    return (f"M{x+r},{y}h{w-2*r}a{r},{r} 0,0 1,{r},{r}v{h-2*r}a{r},{r} 0,0 1,{-r},{r}"
            f"h{-(w-2*r)}a{r},{r} 0,0 1,{-r},{-r}v{-(h-2*r)}a{r},{r} 0,0 1,{r},{-r}z")

def ring(cx, cy, r):
    return f"M{cx-r},{cy}a{r},{r} 0,1 0,{2*r},0a{r},{r} 0,1 0,{-2*r},0z"

W, H = 34, 44  # a sheet
SCALE = 0.88

FOLD = 7.5

def dogeared(x, y, w, h, r=1.6):
    """A sheet whose bottom right corner is turned up: the corner is cut away and lies folded over the page."""
    return (f"M{x+r},{y}h{w-2*r}a{r},{r} 0,0 1,{r},{r}v{h-FOLD-r}l{-FOLD},{FOLD}"
            f"h{-(w-FOLD-r)}a{r},{r} 0,0 1,{-r},{-r}v{-(h-2*r)}a{r},{r} 0,0 1,{r},{-r}z")

def sheet(cx, cy, angle, paper, edge, marks, turned=False):
    x, y = cx - W / 2, cy - H / 2
    shape = (lambda dx, dy, grow=0: dogeared(x + dx - grow, y + dy - grow, W + 2 * grow, H + 2 * grow)) if turned else \
        (lambda dx, dy, grow=0: rect(x + dx - grow, y + dy - grow, W + 2 * grow, H + 2 * grow, 1.6 + grow))
    shapes = [
        (shape(0, 1.4, 0.7), "#000000", 0.07, None),  # the soft shadow of a sheet just off the table
        (shape(0.3, 1.0), "#000000", 0.16, None),  # and where it touches the one below
        (shape(0, 0), paper, 1, None),
        (shape(0, 0), None, 1, (edge, 0.5)),
    ]
    shapes += [(d, c, a, s) for d, c, a, s in marks(x, y)]
    return {"cx": cx, "cy": cy, "angle": angle, "shapes": shapes, "outline": shape(0, 0)}

def book(x, y):  # an old book page: foxed, its text set close
    out = [(rect(x, y, W, H, 1.6), "#B08A50", 0.10, None)]
    for i in range(9):
        out.append((rect(x + 5, y + 6 + i * 3.4, W - 10 - (6 if i == 8 else 0), 1.3), "#6E5B3E", 0.75, None))
    out += [(ring(x + 26, y + 38, 1.4), "#9A6A2E", 0.22, None), (ring(x + 8, y + 40, 0.9), "#9A6A2E", 0.18, None)]
    return out

def magazine(x, y):  # a magazine page: a photograph and a headline
    return [
        (rect(x + 4, y + 4, W - 8, 17, 0.8), "#4C8DFF", 1, None),
        (f"M{x+4},{y+21}l8,-7l5,4l5,-4l8,7z", "#1E5BC6", 1, None),
        (ring(x + 25, y + 9.5, 2.6), "#FBBC04", 1, None),
        (rect(x + 4, y + 25, W - 12, 2.4), "#1F1F24", 0.9, None),
        (rect(x + 4, y + 30, W - 8, 1.2), "#5F6368", 0.6, None),
        (rect(x + 4, y + 33.4, W - 8, 1.2), "#5F6368", 0.6, None),
        (rect(x + 4, y + 36.8, W - 14, 1.2), "#5F6368", 0.6, None),
    ]

def notebook(x, y):  # the sheet on top: ruled, written, a coffee ring, its corner turned
    rows = [9 + i * 4.6 for i in range(8)]
    # A ruled line stops where the corner was turned away.
    out = [(rect(x, y + t, W - max(0, FOLD - (H - t)), 0.5), "#7FA6E0", 0.7, None) for t in rows]
    out.append((rect(x + 6, y, 0.5, H), "#E35D6A", 0.7, None))
    for i, w in enumerate([20, 23, 15, 21, 12]):
        out.append((rect(x + 8.5, y + 11.3 + i * 4.6, w, 1.1, 0.5), "#1A3F8F", 0.85, None))
    out.append((ring(x + 25, y + 33, 6.2), None, 1, ("#8B5A2B", 0.9)))  # coffee ring
    out[-1] = (out[-1][0], None, 0.28, ("#8B5A2B", 0.9))
    corner = (x + W - FOLD, y + H)
    # The flap: the back of the corner, lying on the page, with the shadow it casts.
    out.append((f"M{corner[0]},{corner[1]}l{FOLD},{-FOLD}l{-FOLD-1.2},{-0.6}z", "#0B1830", 0.12, None))
    out.append((f"M{corner[0]},{corner[1]}l{FOLD},{-FOLD}h{-FOLD+0.8}a0.8,0.8 0,0 0,-0.8,0.8z", "#EDE5D3", 1, None))
    return out

SHEETS = [
    sheet(45.5, 53, -16, "#E9D9B4", "#B59A62", book),
    sheet(62.5, 49.5, 12, "#FBFAF6", "#C9C6BE", magazine),
    sheet(53, 59, -3, "#FFFDF7", "#CFC8B8", notebook, turned=True),
]

def hexa(color, alpha):
    a = round(alpha * 255)
    return f"#{a:02X}{color[1:]}" if a < 255 else color

GAP = 2.2  # between the sheets of the one-colour mark

def corners(s, grow):
    """The corners of a sheet as it lies, grown by [grow], the other way round from a rectangle: a hole when cut out."""
    import math
    a = math.radians(s["angle"])
    w, h = W / 2 + grow, H / 2 + grow
    points = [(-w, -h), (-w, h), (w, h), (w, -h)]
    xy = [(s["cx"] + x * math.cos(a) - y * math.sin(a), s["cy"] + x * math.sin(a) + y * math.cos(a)) for x, y in points]
    return "M" + "L".join(f"{x:.2f},{y:.2f}" for x, y in xy) + "Z"

OUTSIDE = "M-60,-60H168V168H-60Z"

def mark(size, scale):
    """The mark in one colour, for themed icons and small places: three sheets, each cut out of the one below."""
    book_, magazine_, front = SHEETS
    x, y = front["cx"] - W / 2, front["cy"] - H / 2
    lines = "".join(rect(x + 8.5, y + 10.8 + i * 5, w, 2, 1) for i, w in enumerate([20, 23, 15, 21, 12]))
    rotated = lambda s, d, extra="": (f'<group android:pivotX="{s["cx"]}" android:pivotY="{s["cy"]}" '
                                       f'android:rotation="{s["angle"]}"><path android:fillColor="#FFFFFFFF"{extra} '
                                       f'android:pathData="{tidy(d)}" /></group>')
    return "\n".join([
        '<?xml version="1.0" encoding="utf-8"?>',
        '<!-- Plico in one colour: the sheets of the icon, each cut out of the one below. Drawn by site/scripts/icon.py. -->',
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
        f'    android:width="{size}dp" android:height="{size}dp" android:viewportWidth="108" android:viewportHeight="108">',
        f'    <group android:pivotX="54" android:pivotY="55" android:scaleX="{scale}" android:scaleY="{scale}">',
        '        <group>',
        f'            <clip-path android:pathData="{OUTSIDE}{corners(front, GAP)}" />',
        '            <group>',
        f'                <clip-path android:pathData="{OUTSIDE}{corners(magazine_, GAP)}" />',
        '                ' + rotated(book_, book_["outline"]),
        '            </group>',
        '            ' + rotated(magazine_, magazine_["outline"]),
        '        </group>',
        '        ' + rotated(front, front["outline"] + lines, ' android:fillType="evenOdd"'),
        '    </group>',
        '</vector>',
    ]) + "\n"

DROP = 80  # how far above its place each sheet starts: out of the circle the splash shows
FALL = 900  # ms each sheet takes to land
STAGGER = 650  # ms between one sheet and the next

def splash():
    """The splash icon: the sheets of the icon fall onto the white one after another, book first."""
    body = vector(drop=True).split("\n", 1)[1].replace(
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
        '<vector')
    fall = lambda i: (f'    <target android:name="sheet{i}"><aapt:attr name="android:animation">'
                      f'<objectAnimator android:propertyName="translateY" android:valueFrom="-{DROP}" android:valueTo="0" '
                      f'android:startOffset="{i * STAGGER}" android:duration="{FALL}" '
                      f'android:interpolator="@android:interpolator/fast_out_slow_in" /></aapt:attr></target>')
    return "\n".join([
        '<?xml version="1.0" encoding="utf-8"?>',
        '<!-- The splash: the sheets of the icon land one on another while the table loads. Drawn by site/scripts/icon.py. -->',
        '<animated-vector xmlns:android="http://schemas.android.com/apk/res/android"',
        '    xmlns:aapt="http://schemas.android.com/aapt">',
        '    <aapt:attr name="android:drawable">',
        body.rstrip("\n"),
        '    </aapt:attr>',
        *[fall(i) for i in range(len(SHEETS))],
        '</animated-vector>',
    ]) + "\n"

def vector(mono=False, drop=False):
    if mono:
        return mark(108, SCALE)
    out = ['<?xml version="1.0" encoding="utf-8"?>',
           '<!-- Plico: a book page, a magazine page and a notebook sheet, lying one on another. Drawn by a script. -->',
           '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
           '    android:width="108dp"', '    android:height="108dp"',
           '    android:viewportWidth="108"', '    android:viewportHeight="108">',
           # Within the circle a launcher may cut it to, corners included.
           f'    <group android:pivotX="54" android:pivotY="54" android:scaleX="{SCALE}" android:scaleY="{SCALE}">']
    for i, s in enumerate(SHEETS):
        if drop:
            out.append(f'    <group android:name="sheet{i}" android:translateY="-{DROP}">')
        out.append(f'    <group android:pivotX="{s["cx"]}" android:pivotY="{s["cy"]}" android:rotation="{s["angle"]}">')
        if True:
            for d, fill, alpha, stroke in s["shapes"]:
                attrs = f'android:pathData="{tidy(d)}"'
                if fill:
                    attrs = f'android:fillColor="{hexa(fill, alpha)}" ' + attrs
                if stroke:
                    attrs = f'android:strokeColor="{hexa(stroke[0], alpha)}" android:strokeWidth="{stroke[1]}" ' + attrs
                out.append(f'        <path {attrs} />')
        out.append('    </group>')
        if drop:
            out.append('    </group>')
    out.append('    </group>')
    out.append('</vector>')
    return "\n".join(out) + "\n"

def svg(view="16 16 76 76", background=True):
    out = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{view}">']
    if background:
        out.append(f'<rect x="{view.split()[0]}" y="{view.split()[1]}" width="{view.split()[2]}" height="{view.split()[3]}" rx="18" fill="#fff"/>')
    out.append(f'<g transform="translate(54 54) scale({SCALE}) translate(-54 -54)">')
    for s in SHEETS:
        out.append(f'<g transform="rotate({s["angle"]} {s["cx"]} {s["cy"]})">')
        for d, fill, alpha, stroke in s["shapes"]:
            a = f' fill="{fill}"' if fill else ' fill="none"'
            if stroke:
                a += f' stroke="{stroke[0]}" stroke-width="{stroke[1]}"'
            if alpha < 1:
                a += f' opacity="{alpha}"'
            out.append(f'<path d="{tidy(d)}"{a}/>')
        out.append('</g>')
    out.append('</g></svg>')
    return "".join(out)

if __name__ == "__main__":
    root = sys.argv[1]
    open(f"{root}/app/src/main/res/drawable/ic_launcher_foreground.xml", "w", newline="\n").write(vector())
    open(f"{root}/app/src/main/res/drawable/ic_launcher_monochrome.xml", "w", newline="\n").write(vector(mono=True))
    open(f"{root}/app/src/main/res/drawable/splash.xml", "w", newline="\n").write(splash())
    open(f"{root}/app/src/main/res/drawable/logo.xml", "w", newline="\n").write(mark(24, 1.5))
    open(f"{root}/site/public/plico-icon.svg", "w", newline="\n").write(svg() + "\n")
    open(f"{root}/docs/logo.svg", "w", newline="\n").write(svg() + "\n")
    open(sys.argv[2], "w", newline="\n").write(svg("0 0 108 108"))
