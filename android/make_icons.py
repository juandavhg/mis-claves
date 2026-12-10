"""Genera los íconos de Android (adaptativo + clásico) en res/."""
import os
from PIL import Image, ImageDraw
HERE = os.path.dirname(os.path.abspath(__file__))
TEAL, WHITE = (15, 93, 94, 255), (255, 255, 255, 255)

def lock(d, s, ox, oy, c):  # candado dibujado en un cuadro de 1024 escalado por s
    R = lambda x0, y0, x1, y1: (ox + x0 * s, oy + y0 * s, ox + x1 * s, oy + y1 * s)
    d.rounded_rectangle(R(330, 200, 694, 600), radius=182 * s, outline=WHITE, width=int(78 * s))
    d.rounded_rectangle(R(250, 460, 774, 860), radius=70 * s, fill=WHITE)
    d.ellipse(R(462, 560, 562, 660), fill=c)
    d.rounded_rectangle(R(490, 620, 534, 760), radius=20 * s, fill=c)

dens = {'mdpi': 1, 'hdpi': 1.5, 'xhdpi': 2, 'xxhdpi': 3, 'xxxhdpi': 4}
for name, k in dens.items():
    folder = os.path.join(HERE, 'res', 'mipmap-' + name); os.makedirs(folder, exist_ok=True)
    # Ícono clásico (Android < 8): cuadrado redondeado
    S = 1024; im = Image.new('RGBA', (S, S), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rounded_rectangle((40, 40, 984, 984), radius=200, fill=TEAL); lock(d, 0.8, 102, 90, TEAL)
    im.resize((int(48 * k),) * 2, Image.LANCZOS).save(os.path.join(folder, 'ic_launcher.png'))
    # Primer plano del ícono adaptativo (108 dp, contenido en los 66 dp centrales)
    S = 1080; im = Image.new('RGBA', (S, S), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    s = 0.62; lock(d, s, (S - 1024 * s) / 2, (S - 1024 * s) / 2 - 10, TEAL)
    im.resize((int(108 * k),) * 2, Image.LANCZOS).save(os.path.join(folder, 'ic_launcher_foreground.png'))

os.makedirs(os.path.join(HERE, 'res', 'mipmap-anydpi-v26'), exist_ok=True)
open(os.path.join(HERE, 'res', 'mipmap-anydpi-v26', 'ic_launcher.xml'), 'w').write(
    '<?xml version="1.0" encoding="utf-8"?>\n'
    '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
    '    <background android:drawable="@color/icon_bg"/>\n'
    '    <foreground android:drawable="@mipmap/ic_launcher_foreground"/>\n'
    '</adaptive-icon>\n')
os.makedirs(os.path.join(HERE, 'res', 'values'), exist_ok=True)
open(os.path.join(HERE, 'res', 'values', 'colors.xml'), 'w').write(
    '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="icon_bg">#0F5D5E</color>\n</resources>\n')
print('íconos listos')
