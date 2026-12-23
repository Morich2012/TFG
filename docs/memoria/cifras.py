"""Cifras del proyecto para la memoria (tamaño, pruebas, API, base de datos).

Uso (desde la raíz del repo):  python docs/memoria/cifras.py
Cuenta líneas no vacías. Conviene volver a ejecutarlo justo antes de entregar la memoria.
"""
import re
import subprocess
import sys
from pathlib import Path

RAIZ = Path(__file__).resolve().parents[2]


def lineas(carpeta, patron):
    archivos = list((RAIZ / carpeta).rglob(patron))
    total = sum(sum(1 for l in a.read_text(encoding="utf-8").splitlines() if l.strip()) for a in archivos)
    return len(archivos), total


def cuenta(carpeta, patron, regex):
    return sum(len(re.findall(regex, a.read_text(encoding="utf-8"))) for a in (RAIZ / carpeta).rglob(patron))


def git(*args):
    try:
        return subprocess.run(["git", *args], cwd=RAIZ, capture_output=True, text=True, check=True).stdout.strip()
    except (OSError, subprocess.CalledProcessError):
        return "?"


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    contrato = (RAIZ / "docs/diseno/api/openapi.yaml").read_text(encoding="utf-8")
    migraciones = RAIZ / "backend/src/main/resources/db/migration"
    filas = [
        ("Operaciones de la API (contrato)", len(re.findall(r"operationId:", contrato))),
        ("Tablas de la base de datos", cuenta("backend/src/main/resources/db/migration", "*.sql", r"CREATE TABLE")),
        ("Migraciones Flyway", len(list(migraciones.glob("V*.sql")))),
        ("Backend: clases Java / líneas", "%d / %d" % lineas("backend/src/main/java", "*.java")),
        ("Backend: pruebas (@Test) / clases de prueba",
         "%d / %d" % (cuenta("backend/src/test/java", "*.java", r"@Test\b"),
                      lineas("backend/src/test/java", "*.java")[0])),
        ("App: clases Java / líneas", "%d / %d" % lineas("android/app/src/main/java", "*.java")),
        ("App: pruebas (@Test) / clases de prueba",
         "%d / %d" % (cuenta("android/app/src/test/java", "*.java", r"@Test\b"),
                      lineas("android/app/src/test/java", "*.java")[0])),
        ("App: pantallas (Activity)", len(list((RAIZ / "android/app/src/main/java").rglob("*Activity.java")))),
        ("App: diseños XML / textos", "%d / %d" % (
            len(list((RAIZ / "android/app/src/main/res/layout").glob("*.xml"))),
            cuenta("android/app/src/main/res/values", "strings.xml", r"<(?:string|plurals) "))),
        ("SQL de migraciones (líneas)", lineas("backend/src/main/resources/db/migration", "*.sql")[1]),
        ("Commits en main", git("rev-list", "--count", "HEAD")),
        ("Fecha del recuento", git("log", "-1", "--format=%cs")),
    ]
    print("| Medida | Valor |\n|---|---|")
    for nombre, valor in filas:
        print(f"| {nombre} | {valor} |")


if __name__ == "__main__":
    main()
