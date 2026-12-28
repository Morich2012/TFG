"""Dibuja los 20 árboles del monedero del hijo (dibujo propio) y los guarda como vectores de Android.

El árbol crece con las bellotas del monedero, de 10 en 10 (0-9, 10-19… 190 o más): cada etapa tiene
más bellotas y añade un detalle que se queda (hierba, flores, pájaro, nido, casita…). Lo construido
no cambia de sitio; las flores, las setas y el nido cambian de vez en cuando y los pájaros y las
mariposas en cada etapa, para que se note que el árbol está vivo.

Uso (desde la raíz del repo):
    python herramientas/arboles.py                 # escribe android/app/src/main/res/drawable/arbol_NN.xml
    python herramientas/arboles.py --vista DIR     # además, DIR/arboles.html para verlos en el navegador

Solo usa M, L, Q, C, A y Z en los trazados, que es lo que entiende un VectorDrawable.
"""
import argparse, math, os, random, re
UMBRALES = [i*10 for i in range(20)]
NOMBRES = ["Arbolito","Primera bellota","Hierba nueva","Flores","Visita de un pájaro","Árbol joven","Nido",
           "Casa de ardilla","Setas","Mariposas","Columpio","Bellotas en el suelo","Farolillo","Casita",
           "Cartel con nombre","Más pájaros","Escalera de cuerda","Banderines","Arcoíris","Roble dorado"]
VERDE, VERDE_OSC, VERDE_CLA = "#3FA34D", "#2B7A37", "#7CCB6B"
TRONCO, TRONCO_OSC = "#8A4B1E", "#5E3212"
TIERRA, TIERRA_OSC = "#A9713B", "#7A4E26"

def circ(cx, cy, r, color, extra=""):
    return f'<path fill="{color}"{extra} d="M{cx-r:.1f},{cy:.1f}a{r:.1f},{r:.1f} 0 1,0 {2*r:.1f},0a{r:.1f},{r:.1f} 0 1,0 {-2*r:.1f},0Z"/>'
def elip(cx, cy, rx, ry, color, extra=""):
    return f'<path fill="{color}"{extra} d="M{cx-rx:.1f},{cy:.1f}a{rx:.1f},{ry:.1f} 0 1,0 {2*rx:.1f},0a{rx:.1f},{ry:.1f} 0 1,0 {-2*rx:.1f},0Z"/>'
def bellota(x, y, s):
    # la bellota de la app (rejilla 22x33 centrada), escalada s
    def p(px, py): return f"{x+px*s:.1f},{y+py*s:.1f}"
    return (f'<path fill="#E39A45" d="M{p(-9,-2)}Q{p(-9,12)} {p(0,17)}Q{p(9,12)} {p(9,-2)}Z"/>'
            f'<path fill="#8A4B1E" d="M{p(-11,-1)}Q{p(-11,-11)} {p(0,-11)}Q{p(11,-11)} {p(11,-1)}Z"/>'
            f'<path fill="none" stroke="#8A4B1E" stroke-width="{max(1,3*s):.1f}" stroke-linecap="round" d="M{p(0,-11)}L{p(0,-15)}"/>'
            f'<path fill="none" stroke="#F8C98B" stroke-width="{max(0.8,2*s):.1f}" stroke-linecap="round" d="M{p(-6,0)}Q{p(-6,8)} {p(-2,12)}"/>')
def hoja(x, y, ang, largo, color=VERDE):
    a = math.radians(ang); dx, dy = math.cos(a)*largo, math.sin(a)*largo
    nx, ny = -math.sin(a)*largo*0.38, math.cos(a)*largo*0.38
    return (f'<path fill="{color}" d="M{x:.1f},{y:.1f}Q{x+dx/2+nx:.1f},{y+dy/2+ny:.1f} {x+dx:.1f},{y+dy:.1f}'
            f'Q{x+dx/2-nx:.1f},{y+dy/2-ny:.1f} {x:.1f},{y:.1f}Z"/>')
def suelo(ancho=44):
    return elip(60, 108, ancho, 6, "#12284B", ' fill-opacity="0.12"') + \
           f'<path fill="{TIERRA}" d="M{60-ancho*0.8:.1f},106Q60,{92:.1f} {60+ancho*0.8:.1f},106Z"/>' + \
           f'<path fill="{TIERRA_OSC}" d="M{60-ancho*0.8:.1f},106Q60,{100:.1f} {60+ancho*0.8:.1f},106Z"/>'
def tronco(h, w):
    top = 100 - h
    s = (f'<path fill="{TRONCO}" d="M{60-w:.1f},102C{60-w*0.6:.1f},{100-h*0.4:.1f} {60-w*0.45:.1f},{top+8:.1f} {60-w*0.35:.1f},{top:.1f}'
         f'L{60+w*0.35:.1f},{top:.1f}C{60+w*0.45:.1f},{top+8:.1f} {60+w*0.6:.1f},{100-h*0.4:.1f} {60+w:.1f},102Z"/>')
    s += f'<path fill="none" stroke="{TRONCO_OSC}" stroke-width="1.4" stroke-linecap="round" d="M{60+w*0.25:.1f},98Q{60+w*0.1:.1f},{100-h*0.45:.1f} {60+w*0.2:.1f},{top+10:.1f}"/>'
    return s
def rama(x1, y1, x2, y2, g=3):
    return f'<path fill="none" stroke="{TRONCO}" stroke-width="{g}" stroke-linecap="round" d="M{x1},{y1}Q{(x1+x2)/2},{y2+4} {x2},{y2}"/>'
def copa(cx, cy, r):
    # nube de círculos: sombra, cuerpo y brillos
    bolas = [(0,0,1),(-0.62,0.18,0.7),(0.62,0.18,0.7),(-0.35,-0.45,0.68),(0.38,-0.42,0.66),(0,-0.62,0.6)]
    s = "".join(circ(cx+dx*r, cy+dy*r+r*0.12, k*r, VERDE_OSC) for dx,dy,k in bolas)
    s += "".join(circ(cx+dx*r, cy+dy*r, k*r*0.94, VERDE) for dx,dy,k in bolas)
    s += circ(cx-r*0.38, cy-r*0.5, r*0.26, VERDE_CLA, ' fill-opacity="0.8"') + circ(cx+r*0.15, cy-r*0.72, r*0.16, VERDE_CLA, ' fill-opacity="0.7"')
    return s
_ORDEN = list(range(40)); random.Random(7).shuffle(_ORDEN)
def puntos_copa(cx, cy, r, n):
    """Los primeros n de 40 sitios fijos: las bellotas que ya había no se mueven."""
    pts = []
    for j in _ORDEN[:n]:
        t = (j + 0.5) / 40
        rr = r * 0.8 * math.sqrt(t)
        a = j * 2.39996
        pts.append((cx + rr*math.cos(a)*1.15, cy + rr*math.sin(a)*0.85 - r*0.1))
    return pts
def destellos(cx, cy, r):
    s = ""
    for i,(dx,dy,k) in enumerate([(-1.15,-0.6,1),(1.2,-0.3,0.8),(0.9,-1.05,0.9),(-0.8,-1.1,0.7),(1.3,0.5,0.6)]):
        x, y, t = cx+dx*r, cy+dy*r, 4.5*k
        s += f'<path fill="#FFC83D" d="M{x:.1f},{y-t:.1f}Q{x:.1f},{y:.1f} {x+t:.1f},{y:.1f}Q{x:.1f},{y:.1f} {x:.1f},{y+t:.1f}Q{x:.1f},{y:.1f} {x-t:.1f},{y:.1f}Q{x:.1f},{y:.1f} {x:.1f},{y-t:.1f}Z"/>'
    return s

def flores(xs):
    out = ""
    for j, x in enumerate(xs):
        c = ["#F06BA8", "#FFC83D", "#B57BEE"][j % 3]
        out += f'<path fill="none" stroke="#4E9A3E" stroke-width="1.3" d="M{x},104L{x},98"/>'
        for a in range(5):
            ang = math.radians(a*72)
            out += circ(x + 2.2*math.cos(ang), 96.5 + 2.2*math.sin(ang), 1.6, c)
        out += circ(x, 96.5, 1.2, "#FFF3C4")
    return out
def pajaro(x, y, color="#2F8FE8", mira=1):
    return (elip(x, y, 4.5, 3.4, color) + circ(x + 3.6*mira, y - 2.6, 2.4, color) +
            circ(x + 4.3*mira, y - 3, 0.7, "#12284B") +
            f'<path fill="#F7922B" d="M{x+6*mira},{y-3}L{x+8.5*mira},{y-2.2}L{x+6*mira},{y-1.6}Z"/>' +
            f'<path fill="{VERDE_OSC if color!="#2F8FE8" else "#1A66CC"}" d="M{x-1},{y-1}Q{x-4*mira},{y-5} {x-6*mira},{y-1}Z"/>')
def seta(x, s=1):
    return (f'<path fill="#FFF3E0" d="M{x-1.6*s},104L{x-1.2*s},{104-5*s}L{x+1.2*s},{104-5*s}L{x+1.6*s},104Z"/>' +
            f'<path fill="#E0452B" d="M{x-5*s},{104-4.5*s}Q{x},{104-12*s} {x+5*s},{104-4.5*s}Z"/>' +
            circ(x-1.8*s, 104-7*s, 0.9*s, "#FFFFFF") + circ(x+1.6*s, 104-6.2*s, 0.8*s, "#FFFFFF"))
def mariposa(x, y, c="#B57BEE"):
    return (elip(x-2.6, y-1.5, 2.6, 2, c) + elip(x+2.6, y-1.5, 2.6, 2, c) + elip(x-2, y+1.6, 1.9, 1.5, c) +
            elip(x+2, y+1.6, 1.9, 1.5, c) + elip(x, y, 0.7, 2.6, "#12284B"))
def columpio(x, ytop, largo):
    yb = ytop + largo
    return (f'<path fill="none" stroke="#5E3212" stroke-width="1" d="M{x-4},{ytop}L{x-4},{yb}M{x+4},{ytop}L{x+4},{yb}"/>' +
            f'<path fill="#C65A0E" d="M{x-6},{yb}L{x+6},{yb}L{x+6},{yb+2}L{x-6},{yb+2}Z"/>')
def farol(x, y):
    return (f'<path fill="none" stroke="#5E3212" stroke-width="1" d="M{x},{y-7}L{x},{y-4}"/>' +
            circ(x, y, 3.6, "#FFE08A", ' fill-opacity="0.55"') + elip(x, y, 2.2, 3, "#FFC83D") +
            f'<path fill="#5E3212" d="M{x-2.6},{y-3.6}L{x+2.6},{y-3.6}L{x+1.6},{y-5}L{x-1.6},{y-5}Z"/>')
def casita(hx, hy):
    return (f'<path fill="none" stroke="#5E3212" stroke-width="1.2" d="M{hx:.1f},{hy-12:.1f}L{hx:.1f},{hy-6:.1f}"/>' +
            f'<path fill="#C65A0E" d="M{hx-7:.1f},{hy-5:.1f}L{hx:.1f},{hy-11:.1f}L{hx+7:.1f},{hy-5:.1f}Z"/>' +
            f'<path fill="#E39A45" d="M{hx-5.5:.1f},{hy-5:.1f}L{hx+5.5:.1f},{hy-5:.1f}L{hx+5.5:.1f},{hy+4:.1f}L{hx-5.5:.1f},{hy+4:.1f}Z"/>' +
            circ(hx, hy-0.5, 2, "#3A1D0B"))
def cartel(x):
    return (f'<path fill="#8A4B1E" d="M{x-0.8},104L{x-0.8},94L{x+0.8},94L{x+0.8},104Z"/>' +
            f'<path fill="#E39A45" d="M{x-7},{88}L{x+7},{88}L{x+7},{95}L{x-7},{95}Z"/>' +
            f'<path fill="none" stroke="#8A4B1E" stroke-width="0.9" stroke-linecap="round" d="M{x-4.5},90.5L{x+4.5},90.5M{x-4.5},92.8L{x+2},92.8"/>')
def escalera(x, ytop, yb):
    out = f'<path fill="none" stroke="#C69C6D" stroke-width="1" d="M{x-3},{ytop}L{x-3},{yb}M{x+3},{ytop}L{x+3},{yb}"/>'
    y = ytop + 3
    while y < yb:
        out += f'<path fill="none" stroke="#C69C6D" stroke-width="1.2" d="M{x-3},{y:.1f}L{x+3},{y:.1f}"/>'; y += 4
    return out
def banderines(x1, y1, x2, y2):
    out = f'<path fill="none" stroke="#5E3212" stroke-width="0.8" d="M{x1:.1f},{y1:.1f}Q{(x1+x2)/2:.1f},{(y1+y2)/2+5:.1f} {x2:.1f},{y2:.1f}"/>'
    cols = ["#F7922B", "#1A66CC", "#FFC83D", "#F06BA8", "#2E8B57"]
    for j in range(5):
        t = (j + 0.5) / 5
        x = (1-t)**2*x1 + 2*(1-t)*t*(x1+x2)/2 + t*t*x2
        y = (1-t)**2*y1 + 2*(1-t)*t*((y1+y2)/2+5) + t*t*y2
        out += f'<path fill="{cols[j]}" d="M{x-2.2:.1f},{y:.1f}L{x+2.2:.1f},{y:.1f}L{x:.1f},{y+4:.1f}Z"/>'
    return out
def arcoiris(cx, cy, r):
    out = ""
    for j, c in enumerate(["#F06BA8", "#F7922B", "#FFC83D", "#7CCB6B", "#2F8FE8"]):
        rr = r - j*2.2
        out += f'<path fill="none" stroke="{c}" stroke-width="2.2" stroke-opacity="0.75" d="M{cx-rr:.1f},{cy:.1f}A{rr:.1f},{rr:.1f} 0 0,1 {cx+rr:.1f},{cy:.1f}"/>'
    return out

def suelo_x(rnd, n, lejos=10):
    """n posiciones en el suelo, a los lados del tronco y separadas entre sí."""
    xs = []
    for _ in range(5000):
        if len(xs) >= n: break
        x = rnd.choice([rnd.uniform(24, 50), rnd.uniform(70, 96)])
        if all(abs(x - o) >= lejos for o in xs): xs.append(round(x, 1))
    return xs

def arbol(i):
    """i = 0..19. El árbol crece poco a poco y cada etapa añade un detalle que se queda;
    lo que se mueve (flores, pájaros, bichos) cambia de sitio en cada etapa."""
    rnd = random.Random(1000 + i*7919)              # pájaros y mariposas: cambian en cada árbol
    rnd3 = random.Random(50 + (i//3)*31)             # flores y setas: cada 3 árboles
    rnd4 = random.Random(90 + (i//4)*17)             # nido: cada 4 árboles
    k = i / 19
    h = 22 + k*24
    w = 3.5 + k*8
    r = 15 + k*15
    cy = 100 - h - r*0.45
    izq, der = (60 - r*1.05, cy + r*0.8), (60 + r*1.0, cy + r*0.75)     # puntas de las ramas
    alto = (60 + rnd.uniform(-0.4, 0.4)*r, cy - r*1.02)                  # encima de la copa
    s = ""
    if i >= 19: s += circ(60, 56, 54, "#FFE8A3", ' fill-opacity="0.6"')
    if i >= 18: s += arcoiris(60, 58, 52)
    s += suelo(30 + k*16)
    if i >= 2:
        for x in suelo_x(random.Random(3), 4 + i//4, 5):
            s += f'<path fill="#4E9A3E" d="M{x-2},104L{x},97L{x+1},104Z"/><path fill="#6CB44E" d="M{x+1},104L{x+3},98.5L{x+4},104Z"/>'
    if i >= 3: s += flores(suelo_x(rnd3, 2 if i < 9 else 4, 7))
    cartel_x = 98
    if i >= 14: s += cartel(cartel_x)
    if i >= 8:
        xs = suelo_x(rnd3, 2, 9)
        s += seta(xs[0]) + (seta(xs[1], 0.8) if i >= 12 else "")
    s += tronco(h, w)
    if i >= 5:
        g = 2.6 + k*2.6
        s += rama(60, 100-h*0.5, izq[0], izq[1], g) + rama(60, 100-h*0.58, der[0], der[1], g)
        s += hoja(izq[0], izq[1], 200, 7) + hoja(der[0], der[1], -20, 7)
    lado = 1                                # lo construido no cambia de lado
    if i >= 10: s += columpio(60 + lado*r*0.55, cy + r*0.78, 100 - (cy + r*0.78) - 12)
    if i >= 16: s += escalera(60 - lado*r*0.45, cy + r*0.75, 102)
    s += copa(60, cy, r)
    n = [0,1,2,4,6,8,10,12,14,16,18,20,22,24,26,28,30,33,36,40][i]
    for x, y in puntos_copa(60, cy, r, n):
        s += bellota(x, y, 0.28 + k*0.1)
    if i >= 6:
        nx, ny = rnd4.choice([(60 - r*0.75, cy + r*0.55), (60 - r*0.35, cy - r*0.45), (60 + r*0.2, cy + r*0.6)])
        s += elip(nx, ny, 7, 3.5, "#6B3E17") + elip(nx, ny-1.5, 5, 1.6, "#4A2410")
        s += circ(nx-2, ny-3, 1.8, "#BFE3FF") + circ(nx+1.8, ny-3.2, 1.8, "#BFE3FF")
    if i >= 7: s += elip(60, 100-h*0.45, w*0.32, w*0.45, "#3A1D0B")
    if i >= 17:  # banderines del tronco al cartel
        bx = 60 + (w*0.5 if cartel_x > 60 else -w*0.5)
        s += banderines(bx, 100-h*0.35, cartel_x, 88) if cartel_x > 60 else banderines(cartel_x, 88, bx, 100-h*0.35)
    if i >= 12:
        s += farol(izq[0], izq[1] + 6)
    if i >= 13: s += casita(60 + lado*r*0.72, cy + r*0.25)
    # pájaros: cada etapa en un sitio distinto
    sitios = [(der[0]-2, der[1]-4, 1), (izq[0]+2, izq[1]-4, -1), (alto[0], alto[1], rnd.choice([1, -1])),
              (60 + r*0.9, cy - r*0.55, -1), (60 - r*0.9, cy - r*0.55, 1)]
    rnd.shuffle(sitios)
    if i >= 4: x, y, m = sitios[0]; s += pajaro(x, y, "#2F8FE8", m)
    if i >= 15: x, y, m = sitios[1]; s += pajaro(x, y, "#F7922B", m)
    if i >= 9:
        cols = ["#B57BEE", "#FFC83D", "#F06BA8"]
        for j in range(1 if i < 13 else 2):
            x = rnd.choice([rnd.uniform(12, 26), rnd.uniform(94, 108)])
            s += mariposa(x, rnd.uniform(36, 84), cols[(i + j) % 3])
    if i >= 11:   # bellotas caídas: una más en cada árbol, y las de antes se quedan
        for x in suelo_x(random.Random(11), 10, 4)[:i - 9]:
            s += bellota(x, 103, 0.33)
    if i >= 19: s += destellos(60, cy, r)
    return s


ATRIBUTOS = {"fill": "fillColor", "fill-opacity": "fillAlpha", "stroke": "strokeColor",
             "stroke-width": "strokeWidth", "stroke-linecap": "strokeLineCap", "stroke-opacity": "strokeAlpha"}

def a_vector(cuerpo, n):
    """Pasa los <path> del SVG (viewBox 120 × 120) a un VectorDrawable."""
    lineas = []
    for m in re.finditer(r"<path ([^>]*)/>", cuerpo):
        attrs = dict(re.findall(r'([a-z-]+)="([^"]*)"', m.group(1)))
        partes = []
        for k, v in attrs.items():
            if k == "d": continue
            if k == "fill" and v == "none": continue
            partes.append(f'android:{ATRIBUTOS[k]}="{v}"')
        partes.append(f'android:pathData="{attrs["d"]}"')
        lineas.append("    <path " + " ".join(partes) + "/>")
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            f'<!-- Árbol del monedero, etapa {n} de 20 (dibujo propio). Generado con herramientas/arboles.py: no editar a mano. -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="120dp" android:height="120dp"\n'
            '    android:viewportWidth="120" android:viewportHeight="120">\n' + "\n".join(lineas) + "\n</vector>\n")

def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--vista", help="carpeta donde dejar arboles.html para verlos en el navegador")
    p.add_argument("--destino", default=os.path.join("android", "app", "src", "main", "res", "drawable"))
    args = p.parse_args()
    celdas = []
    for i in range(20):
        cuerpo = arbol(i)
        with open(os.path.join(args.destino, f"arbol_{i+1:02d}.xml"), "w", encoding="utf-8", newline="\n") as f:
            f.write(a_vector(cuerpo, i + 1))
        hasta = f"{UMBRALES[i]}–{UMBRALES[i+1]-1}" if i < 19 else f"{UMBRALES[i]} o más"
        celdas.append(f'<figure><div class="n">{i+1}</div><svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 120 120" '
                      f'width="150" height="150">{cuerpo}</svg><figcaption><b>{NOMBRES[i]}</b><span>{hasta} bellotas</span></figcaption></figure>')
    if args.vista:
        os.makedirs(args.vista, exist_ok=True)
        html = ('<!DOCTYPE html><html lang="es"><meta charset="utf-8"><title>Árboles del monedero</title><style>'
                'body{margin:0;background:#E6F1FF;font-family:"Segoe UI",system-ui,sans-serif;color:#12284B;padding:24px}'
                'h1{font-size:22px;margin:0 0 4px}p{margin:0 0 18px;color:#4A5B78}'
                '.g{display:grid;grid-template-columns:repeat(5,190px);gap:14px}'
                'figure{margin:0;background:#fff;border:1px solid #D5E2F3;border-radius:16px;padding:10px 8px;text-align:center;position:relative}'
                '.n{position:absolute;top:8px;left:10px;font-weight:700;color:#1A66CC}'
                'figcaption b{display:block;font-size:14px}figcaption span{font-size:12px;color:#4A5B78}</style>'
                '<h1>Árboles del monedero</h1><p>El árbol crece con las bellotas que hay en el monedero.</p>'
                '<div class="g">' + "".join(celdas) + '</div></html>')
        with open(os.path.join(args.vista, "arboles.html"), "w", encoding="utf-8") as f:
            f.write(html)
    print("20 árboles escritos en", args.destino)

if __name__ == "__main__":
    main()
