"""Crea una familia de demostración con datos realistas, usando solo la API (como lo haría la app).

Sirve para las capturas de la memoria, para enseñar la app al tutor y para que cada familia del
piloto vea un ejemplo. No toca la base de datos directamente, así que funciona igual en local que en
el servidor de producción.

Uso:
    python herramientas/datos_demo.py                         # backend local (http://localhost:8080)
    python herramientas/datos_demo.py https://SERVIDOR        # otro servidor
    python herramientas/datos_demo.py URL --correo demo2@example.org

Crea una familia nueva (con el correo indicado o uno aleatorio de example.org), dos hijos (Lucía, 11
años, y Pablo, 8) con mecánicas activadas, tareas, recompensas, huchas con aportaciones, la paga de
Lucía, su presupuesto de la semana, un reto y algunas compras. Al final escribe el correo y la
contraseña del adulto y un código para vincular el móvil de cada hijo (válido 10 minutos).
Solo usa la biblioteca estándar de Python.
"""
import argparse
import json
import secrets
import sys
import urllib.error
import urllib.request
import uuid

CONTRASENA = "demo-hucha-2026"


class Api:
    def __init__(self, base, estricto=False):
        self.base = base.rstrip("/") + "/api/v1"
        self.estricto = estricto

    def pedir(self, metodo, ruta, cuerpo=None, token=None, opcional=False):
        datos = None if cuerpo is None else json.dumps(cuerpo).encode("utf-8")
        peticion = urllib.request.Request(self.base + ruta, data=datos, method=metodo)
        peticion.add_header("Content-Type", "application/json; charset=utf-8")
        peticion.add_header("Idempotency-Key", str(uuid.uuid4()))
        if token:
            peticion.add_header("Authorization", "Bearer " + token)
        try:
            with urllib.request.urlopen(peticion, timeout=30) as respuesta:
                texto = respuesta.read()
                return json.loads(texto) if texto else None
        except urllib.error.HTTPError as e:
            detalle = e.read().decode("utf-8", "replace")[:300]
            if opcional and not self.estricto:
                print(f"  (se omite {metodo} {ruta}: {e.code} {detalle})")
                return None
            sys.exit(f"Error {e.code} en {metodo} {ruta}: {detalle}")


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    argumentos = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    argumentos.add_argument("servidor", nargs="?", default="http://localhost:8080")
    argumentos.add_argument("--correo", default=f"demo-{secrets.token_hex(3)}@example.org")
    argumentos.add_argument("--estricto", action="store_true",
                            help="cualquier error de la API para el script (lo usa la CI como prueba de extremo a extremo)")
    a = argumentos.parse_args()
    api = Api(a.servidor, a.estricto)

    print(f"Creando la familia de demostración en {a.servidor} ...")
    registro = api.pedir("POST", "/familias", {
        "nombreFamilia": "Familia Demo", "nombre": "Marta", "email": a.correo,
        "contrasena": CONTRASENA, "aceptaPrivacidad": True})
    ad, f = registro["tokenAcceso"], registro["familiaId"]
    fam = f"/familias/{f}"

    def hijo(nombre, anio, avatar):
        return api.pedir("POST", fam + "/miembros", {"nombre": nombre, "anioNacimiento": anio, "avatar": avatar,
                                                    "pin": "1234", "consentimiento": True}, ad)["id"]

    lucia, pablo = hijo("Lucía", 2015, "avatar-1"), hijo("Pablo", 2018, "avatar-4")
    for codigo in ("HUCHA_META", "PRESUPUESTO", "TRANSFERENCIAS", "INTERES_SIMPLE", "HUCHA_BLOQUEADA"):
        api.pedir("PUT", f"{fam}/miembros/{lucia}/mecanicas/{codigo}", {"ajuste": "ACTIVADA"}, ad, opcional=True)
    for codigo in ("HUCHA_META", "TRANSFERENCIAS"):
        api.pedir("PUT", f"{fam}/miembros/{pablo}/mecanicas/{codigo}", {"ajuste": "ACTIVADA"}, ad, opcional=True)

    # Dinero de partida (como si ya llevaran unas semanas) y una regla de interés para las huchas.
    for h, cantidad in ((lucia, 60), (pablo, 35)):
        api.pedir("POST", fam + "/ajustes", {"hijoId": h, "cantidad": cantidad,
                                             "concepto": "Lo que traía ahorrado"}, ad)
    api.pedir("PUT", fam + "/reglas/interes", {"tipoPb": 200, "modalidad": "SIMPLE", "periodicidad": "SEMANAL"},
              ad, opcional=True)

    tareas = [("Hacer la cama", 3, "DIARIA", [lucia, pablo]), ("Poner la mesa", 5, "DIARIA", [lucia, pablo]),
              ("Pasear al perro", 8, "DIARIA", [lucia]), ("Ordenar el cuarto", 10, "UNICA", [pablo])]
    for titulo, recompensa, periodicidad, hijos in tareas:
        api.pedir("POST", fam + "/tareas", {"titulo": titulo, "recompensa": recompensa,
                                            "periodicidad": periodicidad, "hijos": hijos}, ad)

    categorias = {c["icono"]: c["id"] for c in api.pedir("GET", fam + "/categorias", token=ad)}
    recompensas = {}
    for nombre, tipo, icono_cat, precio, icono in (
            ("Helado", "REGALO", "caramelo", 12, "helado"), ("Ir al cine", "ACTIVIDAD", "entrada", 40, "entrada"),
            ("Videojuego nuevo", "REGALO", "mando", 150, "mando"), ("Libro de aventuras", "REGALO", "categoria", 60,
                                                                    "libro")):
        r = api.pedir("POST", fam + "/recompensas", {"nombre": nombre, "tipo": tipo, "precio": precio,
                                                     "categoriaId": categorias.get(icono_cat),
                                                     "icono": icono}, ad, opcional=True)
        if r:
            recompensas[nombre] = r["id"]

    api.pedir("PUT", f"{fam}/miembros/{lucia}/paga", {"cantidad": 20, "periodicidad": "SEMANAL", "dia": 1}, ad)

    def sesion_hijo(h):
        codigo = api.pedir("POST", f"{fam}/miembros/{h}/codigos-vinculacion", {}, ad)["codigo"]
        return api.pedir("POST", "/sesiones", {"tipo": "CODIGO_VINCULACION", "codigo": codigo,
                                               "nombreDispositivo": "datos de demostración"})["tokenAcceso"]

    tl, tp = sesion_hijo(lucia), sesion_hijo(pablo)

    hucha = api.pedir("POST", fam + "/huchas", {"nombre": "Patines", "meta": 100, "icono": "deporte"}, tl,
                      opcional=True)
    if hucha:
        api.pedir("POST", f"{fam}/huchas/{hucha['id']}/aportaciones", {"cantidad": 35}, tl)
        api.pedir("PUT", f"{fam}/miembros/{lucia}/paga", {"cantidad": 20, "periodicidad": "SEMANAL", "dia": 1,
                                                          "porcentajeAhorro": 25, "huchaDestinoId": hucha["id"]}, ad)
    hucha_p = api.pedir("POST", fam + "/huchas", {"nombre": "Balón", "meta": 30, "icono": "pelota"}, tp,
                        opcional=True)
    if hucha_p:
        api.pedir("POST", f"{fam}/huchas/{hucha_p['id']}/aportaciones", {"cantidad": 18}, tp)

    # Presupuesto de Lucía para esta semana, antes de gastar (así cuenta para la experiencia).
    api.pedir("PUT", f"{fam}/miembros/{lucia}/presupuestos/actual", {"partidas": [
        {"categoriaId": categorias.get("caramelo"), "limite": 15},
        {"categoriaId": categorias.get("entrada"), "limite": 10}]}, tl, opcional=True)
    if "Helado" in recompensas:
        api.pedir("POST", fam + "/compras", {"recompensaId": recompensas["Helado"]}, tl, opcional=True)

    reto = api.pedir("POST", fam + "/retos", {"hijoId": lucia, "tipo": "AHORRAR_CANTIDAD", "objetivo": 30,
                                              "recompensa": 15}, ad, opcional=True)
    if reto:
        api.pedir("PUT", f"{fam}/retos/{reto['id']}/aceptacion", {}, tl, opcional=True)

    # Tareas de hoy: Lucía entrega dos (una se aprueba, otra queda pendiente); Pablo entrega una.
    for token, h, entregar, aprobar in ((tl, lucia, 2, 1), (tp, pablo, 1, 0)):
        pendientes = [x for x in api.pedir("GET", f"{fam}/asignaciones?hijoId={h}", token=token) or []
                      if x["estado"] == "PENDIENTE"]
        for i, asignacion in enumerate(pendientes[:entregar]):
            api.pedir("POST", f"{fam}/asignaciones/{asignacion['id']}/entregas", {}, token, opcional=True)
            if i < aprobar:
                api.pedir("POST", f"{fam}/asignaciones/{asignacion['id']}/revisiones", {"resultado": "APROBADA"},
                          ad, opcional=True)

    api.pedir("POST", fam + "/transferencias", {"destinatarioId": pablo, "cantidad": 5,
                                                "concepto": "Mi parte del regalo de mamá"}, tl, opcional=True)

    print("\nListo. Familia de demostración:")
    print(f"  Adulto:     {a.correo} / {CONTRASENA}")
    for nombre, h in (("Lucía", lucia), ("Pablo", pablo)):
        codigo = api.pedir("POST", f"{fam}/miembros/{h}/codigos-vinculacion", {}, ad)["codigo"]
        print(f"  {nombre:6}      código para vincular su móvil: {codigo} (10 min; PIN 1234)")


if __name__ == "__main__":
    main()
