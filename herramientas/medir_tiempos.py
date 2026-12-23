"""Mide el tiempo de respuesta de las lecturas más usadas de la API (requisito RNF-12: < 1 s).

Uso (después de crear la familia de demostración con datos_demo.py):
    python herramientas/medir_tiempos.py SERVIDOR CORREO CONTRASENA [--repeticiones 50] [--limite-ms 1000]

Entra como el adulto, hace cada petición varias veces (la primera no cuenta: calienta el servidor) y
escribe una tabla en Markdown con la mediana, el percentil 95 y el máximo de cada operación. Termina con
error si algún percentil 95 pasa del límite, para que la CI lo note. Mide desde el cliente, así que el
tiempo incluye la red: en local o en la CI es casi solo el servidor; contra el servidor real, también
la conexión. Solo usa la biblioteca estándar de Python.
"""
import argparse
import json
import statistics
import sys
import time
import urllib.request


def pedir(base, metodo, ruta, cuerpo=None, token=None):
    datos = None if cuerpo is None else json.dumps(cuerpo).encode("utf-8")
    peticion = urllib.request.Request(base + ruta, data=datos, method=metodo)
    peticion.add_header("Content-Type", "application/json")
    if token:
        peticion.add_header("Authorization", "Bearer " + token)
    with urllib.request.urlopen(peticion, timeout=30) as respuesta:
        texto = respuesta.read()
        return json.loads(texto) if texto else None


def percentil(valores, p):
    ordenados = sorted(valores)
    return ordenados[min(len(ordenados) - 1, round(p / 100 * (len(ordenados) - 1)))]


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    argumentos = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    argumentos.add_argument("servidor")
    argumentos.add_argument("correo")
    argumentos.add_argument("contrasena")
    argumentos.add_argument("--repeticiones", type=int, default=50)
    argumentos.add_argument("--limite-ms", type=float, default=1000)
    a = argumentos.parse_args()
    base = a.servidor.rstrip("/") + "/api/v1"

    sesion = pedir(base, "POST", "/sesiones", {"tipo": "CONTRASENA", "email": a.correo, "contrasena": a.contrasena,
                                               "nombreDispositivo": "medición de tiempos"})
    token, f = sesion["tokenAcceso"], sesion["familiaId"]
    hijos = [m["id"] for m in pedir(base, "GET", f"/familias/{f}/miembros", token=token) if m["rol"] == "HIJO"]
    if not hijos:
        sys.exit("La familia no tiene hijos: crea antes los datos con datos_demo.py")
    h = hijos[0]
    monedero = next(c["id"] for c in pedir(base, "GET", f"/familias/{f}/cuentas", token=token)
                    if c["tipo"] == "MONEDERO")

    operaciones = [
        ("listarMiembros", f"/familias/{f}/miembros"),
        ("resumenFamilia", f"/familias/{f}/resumen"),
        ("listarCuentas", f"/familias/{f}/cuentas"),
        ("listarMovimientos", f"/familias/{f}/cuentas/{monedero}/movimientos"),
        ("listarAsignaciones", f"/familias/{f}/asignaciones?hijoId={h}"),
        ("listarRecompensas", f"/familias/{f}/recompensas"),
        ("obtenerProgreso", f"/familias/{f}/miembros/{h}/progreso"),
        ("estadisticasMiembro", f"/familias/{f}/miembros/{h}/estadisticas"),
    ]
    print(f"Tiempos de respuesta en ms ({a.repeticiones} peticiones por operación, sin contar la primera)\n")
    print("| Operación | Mediana | P95 | Máximo |\n|---|---:|---:|---:|")
    lentas = []
    for nombre, ruta in operaciones:
        pedir(base, "GET", ruta, token=token)
        tiempos = []
        for _ in range(a.repeticiones):
            inicio = time.perf_counter()
            pedir(base, "GET", ruta, token=token)
            tiempos.append((time.perf_counter() - inicio) * 1000)
        p95 = percentil(tiempos, 95)
        print(f"| `{nombre}` | {statistics.median(tiempos):.1f} | {p95:.1f} | {max(tiempos):.1f} |")
        if p95 > a.limite_ms:
            lentas.append(nombre)
    if lentas:
        sys.exit(f"\nPercentil 95 por encima de {a.limite_ms:.0f} ms en: {', '.join(lentas)}")
    print(f"\nTodas las operaciones por debajo de {a.limite_ms:.0f} ms en el percentil 95.")


if __name__ == "__main__":
    main()
