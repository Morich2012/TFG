# Material para la memoria final (entrega: 11 ene 2027)

Ayudas para escribir la memoria a partir de lo que hay en el repositorio. Nada de esto es texto de la
memoria: son datos, tablas y figuras para que Miguel redacte.

| Archivo | Qué es | Cómo se actualiza |
|---|---|---|
| [`cifras.py`](cifras.py) | Tabla con el tamaño del proyecto: operaciones, tablas, líneas, pruebas, pantallas... | `python docs/memoria/cifras.py` (justo antes de entregar) |
| [`tabla_operaciones.py`](tabla_operaciones.py) → [`operaciones.md`](operaciones.md) | Todas las operaciones de la API por grupo, con roles y mecánica (anexo de la API) | `python docs/memoria/tabla_operaciones.py > docs/memoria/operaciones.md` |
| [`borrador-pruebas.md`](borrador-pruebas.md) | Borrador del capítulo de pruebas: estrategia, tabla de pruebas por clase, fallos encontrados en el móvil, CI | Reescribirlo y actualizar las cifras |
| [`borrador-impacto.md`](borrador-impacto.md) | Borrador del análisis de impacto (social, ético, privacidad, ambiental), limitaciones y trabajo futuro | Reescribirlo y comprobar las citas ⚠ |
| [`trazabilidad-pruebas.md`](trazabilidad-pruebas.md) | La columna «pruebas» de la matriz de requisitos: cada RF y RNF con las pruebas que lo comprueban, y los huecos | Al añadir pruebas |
| [`diagramas.md`](diagramas.md) | Arquitectura, capas del backend, despliegue, libro de movimientos, vinculación del móvil y modelo de datos (Mermaid) | Editar y exportar a SVG/PNG |

## Dónde está el material de cada parte de la memoria

| Parte (normas de la ETSIINF) | Material en el repo | Falta |
|---|---|---|
| Resumen ES/EN (máx. 2 págs.) | `README.md` de la raíz, `docs/analisis/requisitos.md` | Redactarlo al final, con los resultados SUS |
| Introducción y objetivos | Plan de Trabajo y Memoria de Seguimiento (fuera del repo); decisión del tutor del 6 oct | — |
| Estado del arte / fundamentos | Fuentes citadas en `docs/diseno/api/diseno-rest.md`; marco PISA/OCDE-INFE del cuestionario (bloque 3) | Apps comparables (p. ej. de paga y tareas) y educación financiera infantil |
| Análisis: requisitos y casos de uso | `docs/analisis/requisitos.md` (matriz RF→CU→API→tablas), `casos-de-uso.md`, `casos-de-uso.puml` | Actualizar los RF que cambió la iteración 4 |
| Diseño: arquitectura | `diagramas.md` (1-3), `backend/README.md`, `android/README.md` | — |
| Diseño: datos | `docs/diseno/modelo-datos.md`, `esquema.sql`, `diagramas.md` (4 y 6) | — |
| **Diseño: API (cap. 4.3, pendiente)** | `docs/diseno/api/diseno-rest.md` (reglas con fuentes), `openapi.yaml`, `operaciones.md` | Pasar la tabla de reglas y un resumen de `operaciones.md` al capítulo |
| Diseño: interfaz | Decisiones del bloque 8 en `android/README.md` (ardilla, colores, tarros, sobres...) | Capturas del móvil (hacerlas con los datos de demostración) |
| Implementación | Decisiones por iteración en `backend/README.md` y `android/README.md`; historial de PR en GitHub | — |
| Pruebas | `borrador-pruebas.md`, `cifras.py` (número de pruebas), `backend/README.md` § Pruebas, CI en `.github/workflows/` | — |
| Despliegue | `docs/despliegue.md`, `despliegue/`, `diagramas.md` (3) | Datos reales del despliegue (región, coste) |
| Evaluación y resultados | `docs/evaluacion/` (protocolo, SUS, análisis) | Resultados del piloto y de las familias |
| Capítulo exploratorio blockchain (T9) | `poc/`, `docs/*poc*`, `docs/alternativas-sin-metamask.md` | — |
| Impacto (social, ambiental, ético) | `borrador-impacto.md`; privacidad del menor (`docs/evaluacion/consentimiento.md`, política en la app), RGPD (`borrar_familia`) | Redactarlo |
| Conclusiones y trabajo futuro | `borrador-impacto.md` (§5-6); mecánicas no implementadas (`implementada = FALSE` en la tabla `mecanica`), limitaciones de los README | Redactarlo |
