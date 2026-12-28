"""Dibuja los montones de bellotas del monedero del hijo (dibujo propio) y los guarda como vectores de Android.

El montón crece con las bellotas del monedero, con rangos cortos al principio para que cada bellota
se note (0, 1, 2, 3…) y un poco más largos después. Cada dibujo tiene tantas bellotas como el
principio de su rango y las que ya estaban no se mueven: solo se añaden encima y a los lados.

Uso (desde la raíz del repo):
    python herramientas/montones.py                 # escribe android/app/src/main/res/drawable/monton_NN.xml
    python herramientas/montones.py --vista DIR     # además, DIR/montones.html para verlos en el navegador

Solo usa M, L, Q y Z en los trazados, que es lo que entiende un VectorDrawable.
"""
import argparse, math, os, random, re

UMBRALES = [0, 1, 2, 3, 4, 5, 6, 8, 10, 12, 15, 18, 21, 25, 30, 35, 40, 45, 50, 60, 70, 80]
ETAPAS = len(UMBRALES)
NUEZ, NUEZ_CLARA, CAPUCHA, CAPUCHA_OSC = "#E39A45", "#F8C98B", "#8A4B1E", "#6B3714"

# Sitios del montón (bellota de 22 × 32 a escala 1): rejilla al tresbolillo, ordenada para que el
# montón crezca desde el centro del suelo. Cada sitio tiene debajo los dos que lo sujetan.
DX, DY = 19.0, 15.0
def _sitios():
    sitios = []
    for fila in range(12):
        for k in range(-14, 15):
            x = k * DX + (DX / 2 if fila % 2 else 0)
            peso = fila + 1.7 * abs(x) / DX
            sitios.append((peso, abs(x), x, fila))
    sitios.sort(key=lambda t: (round(t[0], 3), t[1], t[2]))
    rnd = random.Random(5)
    return [(x, -fila * DY, rnd.uniform(-22, 22)) for _, _, x, fila in sitios]
SITIOS = _sitios()

def elip(cx, cy, rx, ry, color, extra=""):
    return f'<path fill="{color}"{extra} d="M{cx-rx:.1f},{cy:.1f}a{rx:.1f},{ry:.1f} 0 1,0 {2*rx:.1f},0a{rx:.1f},{ry:.1f} 0 1,0 {-2*rx:.1f},0Z"/>'

def bellota(x, y, s, ang):
    """La bellota de la app (la de ic_bellota), girada ang grados sobre su centro."""
    c, si = math.cos(math.radians(ang)), math.sin(math.radians(ang))
    def p(px, py):
        return f"{x+(px*c-py*si)*s:.1f},{y+(px*si+py*c)*s:.1f}"
    return (f'<path fill="{NUEZ}" d="M{p(-9,-2)}Q{p(-9,12)} {p(0,17)}Q{p(9,12)} {p(9,-2)}Z"/>'
            f'<path fill="none" stroke="{NUEZ_CLARA}" stroke-width="{2*s:.1f}" stroke-linecap="round" d="M{p(-6,0)}Q{p(-6,8)} {p(-2,12)}"/>'
            f'<path fill="{CAPUCHA}" d="M{p(-11,-1)}Q{p(-11,-11)} {p(0,-11)}Q{p(11,-11)} {p(11,-1)}Z"/>'
            f'<path fill="none" stroke="{CAPUCHA_OSC}" stroke-width="{1.2*s:.1f}" stroke-linecap="round" d="M{p(-8,-4)}L{p(8,-4)}"/>'
            f'<path fill="none" stroke="{CAPUCHA}" stroke-width="{3*s:.1f}" stroke-linecap="round" d="M{p(0,-11)}L{p(0,-15)}"/>')

def hoja(x, y, ang, largo, color):
    a = math.radians(ang); dx, dy = math.cos(a)*largo, math.sin(a)*largo
    nx, ny = -math.sin(a)*largo*0.38, math.cos(a)*largo*0.38
    return (f'<path fill="{color}" d="M{x:.1f},{y:.1f}Q{x+dx/2+nx:.1f},{y+dy/2+ny:.1f} {x+dx:.1f},{y+dy:.1f}'
            f'Q{x+dx/2-nx:.1f},{y+dy/2-ny:.1f} {x:.1f},{y:.1f}Z"/>')

def monton(i):
    n = UMBRALES[i]
    pts = SITIOS[:n]
    if n == 0:   # monedero vacío: solo el sitio del montón, con una hoja
        return (elip(60, 98, 34, 7, "#12284B", ' fill-opacity="0.10"')
                + hoja(48, 96, -20, 26, "#7CCB6B") + hoja(62, 97, -150, 18, "#3FA34D"))
    xs = [x for x, _, _ in pts]; ys = [y for _, y, _ in pts]
    ancho = max(xs) - min(xs) + 24; alto = -min(ys) + 34
    # las bellotas se dibujan algo más pequeñas cuantas más hay (n^-1/4), así el montón (que crece
    # como la raíz de n) siempre se ve más grande que el anterior y el último cabe entero
    s = min(1.6 / n ** 0.25, 108 / ancho, 92 / alto)
    cx = (max(xs) + min(xs)) / 2
    base = 100
    out = elip(60, base + 2, min(54, ancho * s / 2 + 6), 5 + s, "#12284B", ' fill-opacity="0.12"')
    # se pintan de abajo arriba para que las de encima tapen a las de debajo
    for x, y, ang in sorted(pts, key=lambda t: (-t[1], t[0])):
        out += bellota(60 + (x - cx) * s, base - 8 * s + y * s, s, ang)
    return out

ATRIBUTOS = {"fill": "fillColor", "fill-opacity": "fillAlpha", "stroke": "strokeColor",
             "stroke-width": "strokeWidth", "stroke-linecap": "strokeLineCap"}

def a_vector(cuerpo, n):
    """Pasa los <path> del SVG (viewBox 120 × 120) a un VectorDrawable."""
    lineas = []
    for m in re.finditer(r"<path ([^>]*)/>", cuerpo):
        attrs = dict(re.findall(r'([a-z-]+)="([^"]*)"', m.group(1)))
        partes = [f'android:{ATRIBUTOS[k]}="{v}"' for k, v in attrs.items() if k != "d" and not (k == "fill" and v == "none")]
        partes.append(f'android:pathData="{attrs["d"]}"')
        lineas.append("    <path " + " ".join(partes) + "/>")
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            f'<!-- Montón de bellotas del monedero, dibujo {n} de {ETAPAS} (dibujo propio). Generado con herramientas/montones.py: no editar a mano. -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="120dp" android:height="120dp"\n'
            '    android:viewportWidth="120" android:viewportHeight="120">\n' + "\n".join(lineas) + "\n</vector>\n")

def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--vista", help="carpeta donde dejar montones.html para verlos en el navegador")
    p.add_argument("--destino", default=os.path.join("android", "app", "src", "main", "res", "drawable"))
    p.add_argument("--sin-vectores", action="store_true", help="solo la vista, sin escribir los vectores")
    args = p.parse_args()
    celdas = []
    for i in range(ETAPAS):
        cuerpo = monton(i)
        if not args.sin_vectores:
            with open(os.path.join(args.destino, f"monton_{i+1:02d}.xml"), "w", encoding="utf-8", newline="\n") as f:
                f.write(a_vector(cuerpo, i + 1))
        if i == ETAPAS - 1: rango = f"{UMBRALES[i]} o más"
        elif UMBRALES[i+1] - UMBRALES[i] == 1: rango = f"{UMBRALES[i]}"
        else: rango = f"{UMBRALES[i]}–{UMBRALES[i+1]-1}"
        celdas.append(f'<figure><div class="n">{i+1}</div><svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 120 120" '
                      f'width="150" height="150">{cuerpo}</svg><figcaption><b>{rango}</b> bellota{"" if rango=="1" else "s"}</figcaption></figure>')
    if args.vista:
        os.makedirs(args.vista, exist_ok=True)
        html = ('<!DOCTYPE html><html lang="es"><meta charset="utf-8"><title>Montones de bellotas</title><style>'
                'body{margin:0;background:#E6F1FF;font-family:"Segoe UI",system-ui,sans-serif;color:#12284B;padding:24px}'
                'h1{font-size:22px;margin:0 0 4px}p{margin:0 0 18px;color:#4A5B78}'
                '.g{display:grid;grid-template-columns:repeat(6,180px);gap:14px}'
                'figure{margin:0;background:#fff;border:1px solid #D5E2F3;border-radius:16px;padding:10px 8px;text-align:center;position:relative}'
                '.n{position:absolute;top:8px;left:10px;font-weight:700;color:#1A66CC}'
                'figcaption{font-size:13px;color:#4A5B78}figcaption b{font-size:15px;color:#12284B}</style>'
                f'<h1>Montones de bellotas del monedero</h1><p>{ETAPAS} dibujos: el montón crece con las bellotas que hay en el monedero.</p>'
                '<div class="g">' + "".join(celdas) + '</div></html>')
        with open(os.path.join(args.vista, "montones.html"), "w", encoding="utf-8") as f:
            f.write(html)
    print(ETAPAS, "montones")

if __name__ == "__main__":
    main()
