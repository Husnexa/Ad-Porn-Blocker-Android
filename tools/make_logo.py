"""Draws the app's logo once and writes it as Android icons and as design/logo.svg."""
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
SCALE = 0.95  # room, also inside round icons
BLUE, NAVY, WHITE = "#0A5FE8", "#0C1626", "#FFFFFF"
def ring(x, y, r): return f"M{x-r},{y}a{r},{r} 0,1 0,{2*r},0a{r},{r} 0,1 0,{-2*r},0z"
SHIELD = "M54,24.5L76,31.5V52C76,66.5 67,76.5 54,82C41,76.5 32,66.5 32,52V31.5z"
AD = "M41,48.5l5.5,-14l5.5,14 M43,44.2h7 M57.2,34.5v14h1.8a7,7 0,0 0,0 -14z"
LINE = "M37.5,54h33"
AGE = f"M40.2,61l3,-2v11.2 {ring(50, 61.3, 2.4)} {ring(50, 67, 3.2)} M56,64.2h5.4 M58.7,61.5v5.4"
X = "M67.9,70.9l5.2,5.2 M73.1,70.9l-5.2,5.2"
# (path, fill, stroke, width), on a 108 grid whose middle 72 is always visible
MARK = [(SHIELD, WHITE, WHITE, 3), (AD, None, NAVY, 4), (LINE, None, BLUE, 2), (AGE, None, BLUE, 3),
        (ring(70.5, 73.5, 9), WHITE, None, 0), (ring(70.5, 73.5, 7.4), BLUE, None, 0), (X, None, WHITE, 2.4)]
MONO = [(SHIELD, None, WHITE, 3.4), (AD, None, WHITE, 3.8), (AGE, None, WHITE, 3)]
SQUARE = "M18,2h36a16,16 0,0 1,16 16v36a16,16 0,0 1,-16 16h-36a16,16 0,0 1,-16 -16v-36a16,16 0,0 1,16 -16z"

def paths(shapes):
    out = f'    <group android:pivotX="54" android:pivotY="54" android:scaleX="{SCALE}" android:scaleY="{SCALE}">\n'
    for d, fill, stroke, w in shapes:
        paint = " ".join([f'android:fillColor="{fill}"'] * bool(fill) + [f'android:strokeColor="{stroke}" android:strokeWidth="{w}" android:strokeLineCap="round" android:strokeLineJoin="round"'] * bool(stroke))
        out += f'    <path {paint} android:pathData="{d}" />\n'
    return out + "    </group>\n"
def back(d, a, b):
    return f'''    <path android:pathData="{d}">
        <aapt:attr name="android:fillColor">
            <gradient android:type="linear" android:startX="{a}" android:startY="{a}" android:endX="{b}" android:endY="{b}" android:startColor="#2FA4FF" android:endColor="#0A4FD6" />
        </aapt:attr>
    </path>
'''
def write(path, size, body):
    (RES / path).write_text(f'''<!-- Written by tools/make_logo.py -->
<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt" android:width="{size}dp" android:height="{size}dp" android:viewportWidth="{size}" android:viewportHeight="{size}">
{body}</vector>
''', encoding="utf-8", newline="\n")
write("drawable/icon_front.xml", 108, paths(MARK))
write("drawable/icon_mono.xml", 108, paths(MONO))
write("drawable/icon_back.xml", 108, back("M0,0h108v108h-108z", 18, 90))
whole = back(SQUARE, 2, 70) + '    <group android:translateX="-18" android:translateY="-18">\n' + paths(MARK) + "    </group>\n"
write("drawable/logo.xml", 72, whole)
write("mipmap-anydpi/icon.xml", 72, whole)
svg = "".join(f'<path d="{d}" fill="{f or "none"}" stroke="{s or "none"}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round"/>' for d, f, s, w in MARK)
(ROOT / "design/logo.svg").write_text(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 72 72" width="1024" height="1024"><defs><linearGradient id="g" gradientUnits="userSpaceOnUse" x1="2" y1="2" x2="70" y2="70"><stop stop-color="#2FA4FF"/><stop offset="1" stop-color="#0A4FD6"/></linearGradient></defs><path d="{SQUARE}" fill="url(#g)"/><g transform="translate(-18 -18) translate(54 54) scale({SCALE}) translate(-54 -54)">{svg}</g></svg>\n', encoding="utf-8", newline="\n")
