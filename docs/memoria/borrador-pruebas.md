# Borrador: capítulo de pruebas

> **Borrador para que Miguel lo reescriba.** Las cifras son de `main` a 21 dic 2026 (antes de los PR
> #31, #35, #37 y #38, que añaden pruebas); hay que actualizarlas con `python docs/memoria/cifras.py`.

## Estrategia

Las pruebas siguen la idea de la pirámide de pruebas: muchas pruebas automáticas y rápidas de la
lógica, pruebas de integración del backend contra una base de datos real, una prueba de extremo a
extremo del flujo completo y, encima, pruebas manuales en un móvil y la evaluación con usuarios. Todo lo
automático se ejecuta en cada *pull request* con GitHub Actions, y no se fusiona nada con la CI en rojo.

| Nivel | Qué se prueba | Herramientas | Cuándo |
|---|---|---|---|
| Unitarias (app) | Cálculos que se enseñan al niño y lógica de la interfaz | JUnit 4 | Cada PR (`android.yml`) |
| Cliente HTTP (app) | Login, renovación del token, errores, idempotencia, sin conexión | JUnit 4 + MockWebServer | Cada PR |
| Integración (backend) | Cada operación de la API con la aplicación completa y PostgreSQL 16 real | JUnit 5, Spring MockMvc, Testcontainers | Cada PR (`backend.yml`) |
| Contrato | Que el código implementa exactamente `openapi.yaml` (rutas, métodos, `operationId`, `x-mecanica`) | `ContratoApiTest` | Cada PR |
| Base de datos | Disparadores de saldos, libro de solo inserción, restricciones | `LibroContableTest`, `EsquemaIteracion4Test` | Cada PR |
| Extremo a extremo | Crear una familia completa por la API contra el backend empaquetado | `herramientas/datos_demo.py --estricto` (`demo.yml`) | Cada PR que toca el backend |
| Rendimiento | Tiempo de respuesta de las 8 lecturas principales (RNF-12: < 1 s; medido: P95 ≤ 13 ms) | `herramientas/medir_tiempos.py` (`demo.yml`) | Cada PR que toca el backend |
| Manual | Cada bloque de la interfaz en un móvil real (OnePlus, Android 13, letra grande) | adb, capturas | Antes de fusionar los PR de la app |
| Usuarios | Usabilidad percibida | SUS con 3-5 familias (`docs/evaluacion/`) | 27 dic-4 ene |

## Backend: pruebas de integración

Cada prueba arranca la aplicación entera (seguridad, controladores, servicios y Flyway) contra un
PostgreSQL 16 en un contenedor (Testcontainers), igual que en producción; no hay *mocks* de la base de
datos, porque buena parte de las reglas de dinero están en ella (disparadores y restricciones). Se
prueba siempre por la API, con peticiones HTTP simuladas (MockMvc) y tokens reales.

| Clase | Pruebas | Qué cubre |
|---|---|---|
| `AccesoTest` | 14 | Registro, login, token de refresco rotado, vinculación con QR, invitación, PIN con límite, roles |
| `TareasTest` | 12 | Tareas únicas, diarias y semanales, entrega, aprobación con pago, devolución |
| `FamiliaTest` | 10 | Miembros, alta de hijos sin correo, baja con anonimización, revocar un móvil |
| `LibroContableTest` | 9 | El libro de movimientos: saldos por disparador, sin negativos, sin borrar ni editar |
| `InteresesTest` | 9 | Interés simple y compuesto sobre el saldo mínimo, periodos atrasados |
| `TiendaTest` | 9 | Recompensas, compra con aviso de coste, entrega, canje a euros |
| `CuentasTest` | 8 | Monedero, historial, ajustes y correcciones |
| `ExperienciaTest` | 8 | Experiencia por cada acción, niveles y logros |
| `HuchasTest` | 7 | Huchas con meta, aportar, retirar, bloqueo con premio |
| `MecanicasTest` | 7 | Desbloqueo por etapa y nivel, ajustes de los padres, control `x-mecanica` |
| … | … | (resto: paga, inflación, presupuesto, retos, cuestionarios, felicitaciones, estadísticas) |
| **Total** | **134** | 25 clases |

`ContratoApiTest` compara el contrato OpenAPI con el que genera la propia aplicación (springdoc): si
un controlador tiene una ruta o un `operationId` que no está en el contrato, o al revés, falla. Así el
diseño *contract-first* no se queda en papel.

## App: pruebas unitarias

77 pruebas en 19 clases. Se prueba la lógica pura, que es la que más se puede equivocar sin que se
note: los cálculos financieros que se enseñan al niño (`FinanzasTest`, con la misma fórmula que el
servidor), el coste de una compra en tareas (`CosteCompraTest`), el reparto del presupuesto y los
consejos de la ardilla (`PresupuestosTest`, `ConsejosTest`), los retos, los desbloqueos y los
cuestionarios. `ClienteApiTest` prueba el cliente HTTP contra un servidor simulado.

**Limitación:** no hay pruebas automáticas de la interfaz (Espresso). Se compensó probando cada bloque
de la interfaz en un móvil real antes de fusionarlo; dos fallos encontrados así (ver abajo) llevaron a
pruebas nuevas de la lógica que los causaba.

## Fallos encontrados por las pruebas manuales (ejemplos para la memoria)

- **Botón con datos caducados (PR #29):** el reparto del presupuesto salía sin sobres. La lista no
  repintaba una tarjeta cuyo texto no cambiaba y el botón seguía usando los datos vacíos de la primera
  carga. Afectaba a todas las listas; se arregló en el adaptador común y se añadió `TarjetaTest`.
- **Letra grande (PR #29 y #30):** con el tamaño de letra del sistema aumentado, los nombres se
  partían por la mitad y una cifra larga aplastaba el título. Se rehízo la fila del sobre y se creó
  `FilaTitulo` (con `FilaTituloTest`).
- **Diálogo sin botones (PR #42):** al cambiar una tarea, el aviso y el formulario juntos hacían el
  diálogo tan largo que Guardar y Cancelar quedaban fuera de la pantalla (Android no los fija cuando
  hay mensaje y vista propia a la vez). El aviso pasó a ir dentro del formulario.
- **Mensaje pensado para otro (PR #41):** al quitar a un hijo más monedas de las que tenía, el adulto
  leía «Faltan 80 monedas», el texto que el servidor escribe para el niño. Se añadió un punto común
  para que cada pantalla explique el error a quien lo lee.
- **Textos cortados (PR #39):** en los chips del diálogo de reto, «Guardar parte de lo que gane» se
  cortaba a media palabra; se ajustó la letra y los textos.

## Integración continua

- `backend.yml`: `./mvnw verify` (compila y pasa las pruebas de integración) y construye la imagen de
  producción.
- `android.yml`: `assembleDebug testDebugUnitTest lintDebug` y guarda el APK de depuración.
- `demo.yml`: prueba de extremo a extremo con el backend empaquetado y PostgreSQL, y medición de
  tiempos de respuesta.
- `apk.yml` (manual): APK firmado para las familias.
