"""Análisis de los cuestionarios SUS de la evaluación con familias.

Uso:  python analisis_sus.py respuestas.csv
CSV:  familia,grupo,p1,...,p10   (grupo = adulto | hijo; cada pN de 1 a 5)

Puntuación SUS (Brooke, 1996): preguntas impares aportan (respuesta - 1), pares (5 - respuesta);
la suma (0-40) se multiplica por 2,5 para dar 0-100. Por grupo se da la media, la desviación típica
(muestral) y el intervalo de confianza del 95 % con la t de Student, que es lo adecuado con tan pocas
respuestas. El adjetivo es el de Bangor, Kortum y Miller (2009) cuya media queda más cerca.
Solo usa la biblioteca estándar de Python.
"""
import csv
import math
import statistics
import sys

PREGUNTAS = [f"p{i}" for i in range(1, 11)]

# t de Student de dos colas al 95 % por grados de libertad (1-30); más allá, 1,96.
T95 = [12.706, 4.303, 3.182, 2.776, 2.571, 2.447, 2.365, 2.306, 2.262, 2.228,
       2.201, 2.179, 2.160, 2.145, 2.131, 2.120, 2.110, 2.101, 2.093, 2.086,
       2.080, 2.074, 2.069, 2.064, 2.060, 2.056, 2.052, 2.048, 2.045, 2.042]

# Media SUS de cada adjetivo en Bangor et al. (2009).
ADJETIVOS = [(12.5, "la peor imaginable"), (20.3, "horrible"), (35.7, "mala"), (50.9, "aceptable (OK)"),
             (71.4, "buena"), (85.5, "excelente"), (90.9, "la mejor imaginable")]


def puntuacion(respuestas):
    """respuestas: lista de 10 enteros 1-5 en el orden del cuestionario."""
    if len(respuestas) != 10 or any(r not in (1, 2, 3, 4, 5) for r in respuestas):
        raise ValueError("hacen falta 10 respuestas de 1 a 5")
    suma = sum(r - 1 if i % 2 == 0 else 5 - r for i, r in enumerate(respuestas))
    return suma * 2.5


def intervalo95(valores):
    """(media, desviación, margen) del IC 95 %; con un solo valor no hay desviación ni margen."""
    media = statistics.mean(valores)
    if len(valores) < 2:
        return media, None, None
    sd = statistics.stdev(valores)
    gl = len(valores) - 1
    t = T95[gl - 1] if gl <= len(T95) else 1.96
    return media, sd, t * sd / math.sqrt(len(valores))


def adjetivo(valor):
    return min(ADJETIVOS, key=lambda a: abs(a[0] - valor))[1]


def leer(ruta):
    filas = []
    with open(ruta, newline="", encoding="utf-8-sig") as f:
        for n, fila in enumerate(csv.DictReader(f), start=2):
            try:
                respuestas = [int(fila[p]) for p in PREGUNTAS]
                filas.append((fila["familia"].strip(), fila["grupo"].strip().lower(), puntuacion(respuestas)))
            except (KeyError, ValueError) as e:
                print(f"Línea {n} ignorada: {e}", file=sys.stderr)
    return filas


def informe(filas):
    lineas = []
    for familia, grupo, sus in filas:
        lineas.append(f"{familia:8} {grupo:7} {sus:6.1f}")
    for grupo in sorted({g for _, g, _ in filas}):
        valores = [s for _, g, s in filas if g == grupo]
        media, sd, margen = intervalo95(valores)
        texto = f"\n{grupo}: n={len(valores)}  media={media:.1f}"
        if sd is not None:
            bajo, alto = max(0.0, media - margen), min(100.0, media + margen)
            recortado = " (recortado a 0-100)" if (bajo, alto) != (media - margen, media + margen) else ""
            texto += f"  DT={sd:.1f}  IC95=[{bajo:.1f}, {alto:.1f}]{recortado}"
        texto += f"  -> {adjetivo(media)}; {'por encima' if media > 68 else 'por debajo'} de 68 (media de referencia)"
        lineas.append(texto)
    return "\n".join(lineas)


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("Uso: python analisis_sus.py respuestas.csv")
    print(informe(leer(sys.argv[1])))
