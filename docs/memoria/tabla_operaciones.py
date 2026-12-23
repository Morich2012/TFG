"""Genera la tabla de operaciones de la API para la memoria a partir del contrato.

Uso (desde la raíz del repo):  python docs/memoria/tabla_operaciones.py > docs/memoria/operaciones.md
Necesita PyYAML (pip install pyyaml). Agrupa por etiqueta (tag) en el orden del contrato.
"""
import sys
from pathlib import Path

import yaml

CONTRATO = Path(__file__).resolve().parents[1] / "diseno" / "api" / "openapi.yaml"
METODOS = ("get", "post", "put", "patch", "delete")
ROLES = {"ADULTO_ADMIN": "Adm", "ADULTO": "Ad", "HIJO": "H", "PUBLICO": "público"}


def operaciones(contrato):
    for ruta, item in contrato["paths"].items():
        for metodo in METODOS:
            op = item.get(metodo)
            if op:
                yield ruta, metodo.upper(), op


def main():
    contrato = yaml.safe_load(CONTRATO.read_text(encoding="utf-8"))
    grupos = {}
    for ruta, metodo, op in operaciones(contrato):
        grupos.setdefault((op.get("tags") or ["Otras"])[0], []).append((ruta, metodo, op))
    total = sum(len(v) for v in grupos.values())
    salida = [
        "# Operaciones de la API",
        "",
        f"Generado de `docs/diseno/api/openapi.yaml` con `tabla_operaciones.py`: **{total} operaciones**. "
        "Roles: Adm = adulto administrador, Ad = adulto, H = hijo; «público» = sin sesión. "
        "Mecánica = la que tiene que tener desbloqueada el hijo (`x-mecanica`).",
    ]
    for grupo, ops in grupos.items():
        salida += ["", f"## {grupo} ({len(ops)})", "",
                   "| Método | Ruta | operationId | Qué hace | Roles | Mecánica |",
                   "|---|---|---|---|---|---|"]
        for ruta, metodo, op in ops:
            roles = op.get("x-roles")
            roles = "público" if roles is None else ", ".join(ROLES.get(r, r) for r in roles)
            resumen = str(op.get("summary", "")).replace("|", "\\|")
            salida.append(f"| {metodo} | `{ruta.replace('/familias/{familiaId}', '/f/{f}')}` | "
                          f"`{op.get('operationId', '')}` | {resumen} | {roles} | {op.get('x-mecanica', '')} |")
    salida += ["", "Las rutas `/f/{f}` son `/api/v1/familias/{familiaId}`."]
    sys.stdout.reconfigure(encoding="utf-8")
    print("\n".join(salida))


if __name__ == "__main__":
    main()
