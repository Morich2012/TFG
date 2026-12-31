"""Genera los sonidos de la app (android/app/src/main/res/raw/*.wav), todos sintetizados aquí.

Estilo «madera»: notas de marimba (parciales ×1, ×4 y ×10 que se apagan rápido, más el golpe de la
baqueta), toques de madera para los botones y las bellotas, y aplausos hechos con cientos de
palmadas cortas de ruido filtrado. No usa grabaciones de terceros, así que no hay licencias que
cumplir. Mono, 22 050 Hz, 16 bits; todos duran menos de medio segundo salvo el logro, el aplauso corto de las tareas hechas
(aplausito.wav) y la fiesta de las felicitaciones (aplauso.wav).

    python herramientas/sonidos.py
"""
import os
import wave

import numpy as np
from scipy.signal import butter, sosfilt

FS = 22050
SALIDA = os.path.join(os.path.dirname(__file__), '..', 'android', 'app', 'src', 'main', 'res', 'raw')
rng = np.random.default_rng(2026)  # semilla fija: el mismo sonido cada vez que se genera


def t(seg):
    return np.arange(int(FS * seg)) / FS


def banda(x, bajo, alto, orden=2):
    return sosfilt(butter(orden, [bajo, alto], btype='band', fs=FS, output='sos'), x)


def marimba(f, seg=0.6, vol=1.0):
    """Una nota de marimba: la fundamental y sus parciales agudos, que se apagan antes."""
    x = t(seg)
    s = (np.sin(2 * np.pi * f * x) * np.exp(-x * 7)
         + 0.35 * np.sin(2 * np.pi * 3.9 * f * x) * np.exp(-x * 22)
         + 0.12 * np.sin(2 * np.pi * 9.8 * f * x) * np.exp(-x * 45))
    golpe = banda(rng.standard_normal(len(x)), 1500, 5000) * np.exp(-x * 300) * 0.25
    ataque = np.minimum(1, x / 0.002)
    return vol * ataque * (s + golpe)


def madera(f, seg=0.09, vol=1.0, caida=0.0):
    """Un toque seco de madera (bloque chino): tono corto que baja un poco y un chasquido."""
    x = t(seg)
    frec = f * (1 - caida * x / seg)
    fase = 2 * np.pi * np.cumsum(frec) / FS
    s = np.sin(fase) * np.exp(-x * 60) + 0.3 * np.sin(2.7 * fase) * np.exp(-x * 110)
    chasquido = banda(rng.standard_normal(len(x)), 2000, 7000) * np.exp(-x * 500) * 0.35
    return vol * np.minimum(1, x / 0.001) * (s + chasquido)


def mezclar(seg, *trozos):
    """Suma trozos (inicio en segundos, señal) en una pista de `seg` segundos."""
    pista = np.zeros(int(FS * seg))
    for inicio, s in trozos:
        i = int(FS * inicio)
        n = min(len(s), len(pista) - i)
        pista[i:i + n] += s[:n]
    return pista


def aplausos(seg=1.9, por_segundo=55):
    """Un grupo aplaudiendo: palmadas sueltas que crecen, se mantienen y se apagan."""
    pista = np.zeros(int(FS * seg))
    n = int(seg * por_segundo)
    for inicio in np.sort(rng.uniform(0, seg - 0.05, n)):
        largo = int(FS * rng.uniform(0.008, 0.02))
        x = np.arange(largo) / FS
        centro = rng.uniform(900, 2600)
        palmada = banda(rng.standard_normal(largo), centro * 0.6, min(centro * 1.8, 9000), 2)
        palmada *= np.exp(-x * rng.uniform(150, 300)) * rng.uniform(0.4, 1.0)
        i = int(FS * inicio)
        pista[i:i + largo] += palmada[:len(pista) - i]
    x = t(seg)
    envolvente = np.minimum(1, x / 0.25) * np.clip((seg - x) / 0.7, 0, 1)
    return pista * envolvente


def canon():
    """Cañón de confeti: un «pum» grave que baja y el soplido del papel al salir."""
    x = t(0.35)
    frec = 120 * np.exp(-x * 9) + 45
    pum = np.sin(2 * np.pi * np.cumsum(frec) / FS) * np.exp(-x * 14)
    soplido = banda(rng.standard_normal(len(x)), 400, 6000) * np.exp(-x * 28) * 0.9
    chasquido = banda(rng.standard_normal(len(x)), 2500, 9000) * np.exp(-x * 220) * 1.2
    return np.minimum(1, x / 0.001) * (pum * 1.3 + soplido + chasquido)


def papelitos(seg=2.0, por_segundo=160):
    """El confeti cayendo: cientos de crujidos de papel muy cortos y agudos, cada vez menos."""
    pista = np.zeros(int(FS * seg))
    for inicio in rng.uniform(0, seg - 0.01, int(seg * por_segundo)):
        largo = int(FS * rng.uniform(0.002, 0.006))
        x = np.arange(largo) / FS
        grano = banda(rng.standard_normal(largo), 3500, 10000, 2) * np.exp(-x * 900) * rng.uniform(0.2, 1)
        i = int(FS * inicio)
        pista[i:i + largo] += grano[:len(pista) - i]
    x = t(seg)
    return pista * np.exp(-x * 1.4) * np.minimum(1, x / 0.05)


def silbido(desde, hasta, seg, baja_al_final=False):
    """Un silbido de alegría («¡fiuuu!»): sube de tono con un poco de vibrato y aire."""
    x = t(seg)
    curva = np.minimum(1, x / (seg * (0.6 if baja_al_final else 1)))
    frec = desde + (hasta - desde) * curva ** 0.7
    if baja_al_final:
        frec = np.where(x > seg * 0.6, hasta - (hasta - desde) * 0.35 * (x - seg * 0.6) / (seg * 0.4), frec)
    frec = frec * (1 + 0.012 * np.sin(2 * np.pi * 6 * x))
    tono = np.sin(2 * np.pi * np.cumsum(frec) / FS)
    aire = banda(rng.standard_normal(len(x)), 1500, 4500) * 0.08
    envolvente = np.minimum(1, x / 0.03) * np.clip((seg - x) / 0.06, 0, 1)
    return (tono + aire) * envolvente


def guardar(nombre, s, pico=0.8):
    s = s / (np.max(np.abs(s)) + 1e-9) * pico
    # Fundido de 5 ms al final para que no chasquee al cortar.
    f = int(FS * 0.005)
    s[-f:] *= np.linspace(1, 0, f)
    datos = (s * 32767).astype('<i2').tobytes()
    ruta = os.path.join(SALIDA, nombre + '.wav')
    with wave.open(ruta, 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(FS)
        w.writeframes(datos)
    print(f'{nombre}.wav  {len(s) / FS:.2f} s  {os.path.getsize(ruta) // 1024} KB')


DO5, MI5, SOL5, DO6, MI6, SOL6 = 523.25, 659.25, 783.99, 1046.5, 1318.5, 1568.0

# Botones principales: un toque de madera suave.
guardar('toque', madera(1150, 0.08), 0.55)
# Chips, reacciones y tocar dibujos: una nota corta y aguda de marimba.
guardar('pop', marimba(SOL6, 0.16), 0.5)
# Una bellota que cae: golpe de madera grave que rebota una vez.
guardar('bellota', mezclar(0.2, (0, madera(700, 0.1, 1, 0.25)), (0.085, madera(760, 0.08, 0.45, 0.2))), 0.65)
# Logro, nivel o reto: arpegio de marimba hacia arriba.
guardar('logro', mezclar(0.95, (0, marimba(DO5)), (0.09, marimba(MI5)), (0.18, marimba(SOL5)), (0.3, marimba(DO6, 0.65))), 0.75)
# Felicitación y momentos grandes: una fiesta. Cañón de confeti al salir el confeti en pantalla, los
# papelitos cayendo, la fanfarria de marimba, aplausos fuertes y dos silbidos de alegría.
fanfarria = mezclar(2.8, (0.08, marimba(SOL5)), (0.17, marimba(DO6)), (0.26, marimba(MI6)), (0.36, marimba(SOL6, 0.9)),
                    (0.36, marimba(DO6, 0.9, 0.6)))
fiesta = (mezclar(2.8, (0, canon())) * 0.9
          + mezclar(2.8, (0.05, papelitos(2.3))) * 0.45
          + fanfarria * 0.7
          + mezclar(2.8, (0.12, aplausos(2.6, 95))) * 1.9
          + mezclar(2.8, (0.55, silbido(1400, 2900, 0.42)), (1.25, silbido(1600, 3100, 0.55, True))) * 0.32)
# Un poco de compresión suave (tanh): el «pum» no se come el volumen de los aplausos y los silbidos.
fiesta = np.tanh(2.2 * fiesta / np.max(np.abs(fiesta)))
guardar('aplauso', fiesta, 0.85)
# Tarea marcada como hecha: un aplauso corto de unos pocos (sin cañón ni silbidos, que son para
# las felicitaciones), con un «¡ding!» de marimba al empezar y unos papelitos del confeti pequeño.
hecha = (mezclar(1.5, (0.04, aplausos(1.4, 60))) * 1.6
         + mezclar(1.5, (0, marimba(DO6, 0.5)), (0.07, marimba(MI6, 0.6, 0.7))) * 0.45
         + mezclar(1.5, (0.02, papelitos(1.2, 90))) * 0.3)
hecha = np.tanh(1.8 * hecha / np.max(np.abs(hecha)))
guardar('aplausito', hecha, 0.75)


def mordisco(seg=0.07, vol=1.0):
    """Un mordisquito a una bellota: un racimo de crujidos secos (cáscara) con un golpe grave de los dientes."""
    pista = np.zeros(int(FS * seg))
    for inicio in np.sort(rng.uniform(0, seg * 0.6, 14)):
        largo = int(FS * rng.uniform(0.003, 0.009))
        x = np.arange(largo) / FS
        grano = banda(rng.standard_normal(largo), 1800, 6500, 2) * np.exp(-x * 600) * rng.uniform(0.3, 1)
        i = int(FS * inicio)
        pista[i:i + largo] += grano[:len(pista) - i]
    x = t(seg)
    dientes = np.sin(2 * np.pi * 380 * x) * np.exp(-x * 90) * 0.5
    return vol * np.minimum(1, x / 0.001) * (pista * np.exp(-x * 30) + dientes)


# Tocar a la ardilla: dos mordisquitos rápidos a una bellota («crunch-crunch»), suaves y cortos.
guardar('mordisco', mezclar(0.26, (0, mordisco(0.08)), (0.13, mordisco(0.09, 0.8))), 0.5)
