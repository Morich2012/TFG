# Herramientas

Scripts en Python (solo biblioteca estándar) que usan la API como lo haría la app. Sirven igual en
local (`http://localhost:8080`) que contra el servidor de producción.

| Script | Para qué |
|---|---|
| `datos_demo.py [SERVIDOR] [--correo C] [--estricto]` | Crea una familia de demostración completa (dos hijos, tareas, tienda, huchas, paga, presupuesto, reto, transferencia). Para capturas, para enseñar la app y para el piloto. Al final da el correo, la contraseña y un código para vincular el móvil de cada hijo. |
| `montones.py [--vista CARPETA]` | Dibuja los 22 montones de bellotas del monedero y los escribe como vectores de Android en `android/app/src/main/res/drawable/monton_NN.xml`; con `--vista`, también una página para verlos en el navegador. No usa la API. |
| `medir_tiempos.py SERVIDOR CORREO CONTRASENA` | Mide la mediana, el percentil 95 y el máximo de las lecturas más usadas (RNF-12: menos de 1 s). |

El workflow `.github/workflows/demo.yml` ejecuta los dos en cada PR que toca el backend: arranca el
backend empaquetado con PostgreSQL, crea la familia en modo estricto (cualquier error de la API lo hace
fallar) y deja la tabla de tiempos en el resumen de la ejecución.
