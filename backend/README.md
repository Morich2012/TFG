# Backend · API de la economía familiar

Spring Boot 4.1 (Java 21) + PostgreSQL 16. Implementa el contrato
[`docs/diseno/api/openapi.yaml`](../docs/diseno/api/openapi.yaml) por iteraciones.

**Iteración 1 (9-22 nov):** esqueleto, esquema núcleo con Flyway, CI, y familia, perfiles, inicio de sesión
y roles: 16 operaciones, todas las de *Acceso* y *Familia* salvo el resumen.

**Iteración 2 (23 nov-6 dic):** tareas y saldo. Crear, editar y archivar tareas, el ciclo de cada
asignación (el hijo la entrega, un adulto la aprueba y se paga, o la rechaza con un motivo), las cuentas
con su historial, los ajustes manuales, las correcciones, las categorías y el resumen de la familia.
Suma 15 operaciones: hay **31 de las 70** del contrato. Las transferencias entre hermanos (RF-13) quedan
para cuando estén las mecánicas por nivel.

**Iteración 3 (7-20 dic):** tienda, ahorro e intereses. Los adultos publican recompensas (desde plantillas
y con precio en monedas o en euros), los hijos las compran con su monedero y los adultos las entregan o las
cancelan; los hijos canjean monedas por euros y los adultos marcan lo que han pagado en mano. Los hijos
crean huchas con meta, aportan y retiran, y cada semana o cada mes cobran el interés que fijan los padres
(simple o compuesto). Suma 20 operaciones: hay **51 de las 70** del contrato.

**Iteración 4 (21 dic-3 ene), en curso.** Bloque 1: la migración `V6` con todas las tablas de la iteración
y las mecánicas por etapa y nivel. Cada hijo solo usa lo que tiene desbloqueado (`x-mecanica`), y los
padres pueden fijar su etapa o adelantar y desactivar mecánicas. Suma 4 operaciones (`obtenerProgreso`,
`listarMecanicas`, `ajustarMecanica`, `fijarEtapa`): hay **55 de las 70**. Bloque 2: experiencia, niveles
y logros, que se ganan solos con lo que hace cada hijo, los hitos de la familia y las estadísticas. Suma 3
operaciones (`historialExperiencia`, `hitosFamilia`, `estadisticasMiembro`): hay **58 de las 70**. Bloque 3:
el cuestionario de conocimientos y hábitos inicial y final, con sus preguntas en `V7`. Suma 3 operaciones
(`obtenerCuestionario`, `responderCuestionario`, `resultadosCuestionarios`): hay **61 de las 70**. Bloque 4:
la paga periódica de cada hijo, con una parte que puede ir sola a una hucha, y la inflación mensual de los
precios de la tienda. Suma 5 operaciones (`obtenerPaga`, `configurarPaga`, `quitarPaga`, `obtenerInflacion`,
`configurarInflacion`): hay **66 de las 70**. Bloque 5: el presupuesto semanal por categorías que hace
cada hijo, con lo gastado en cada partida, el cierre del domingo y su experiencia y logros. Suma 2
operaciones (`obtenerPresupuesto`, `definirPresupuesto`): hay **68 de las 70**. Bloque 6: los retos
semanales (RF-24), que no tenían API: el contrato gana 5 operaciones (`proponerReto`, `listarRetos`,
`obtenerReto`, `aceptarReto`, `retirarReto`) y quedan **73 de las 75**. Bloque 7: transferencias entre
hermanos (RF-13) y hucha bloqueada con premio por esperar (RF-20): `transferir` y `bloquearHucha`, y
el contrato queda **completo: 75 de 75**. Bloque 8 (interfaz): las felicitaciones de los adultos a un hijo,
que la app necesitaba para «Felicítale»: `felicitar`, `listarFelicitaciones` y `leerFelicitacion`, con lo que
el contrato tiene **78 de 78**. Bloque 9 (piloto): `borrarFamilia` (`DELETE /familias/{id}`, solo el
administrador) para que una familia pueda borrar todos sus datos (RGPD art. 17) con `borrar_familia`: **79 de 79**.
Mecánicas nuevas (25 dic): la **hucha solidaria** (`HUCHA_SOLIDARIA`, concepto «donación», nivel 3): una hucha
con `causa` ahorra para donar; `donarHucha` lleva las monedas de la hucha al banco (movimiento `DONACION`,
solo desde una hucha con causa, lo comprueba el disparador) y deja una donación pendiente; `entregarDonacion`
la cierra cuando el adulto ha llevado los euros y apunta lo que pone la familia (de 0 a lo mismo que el
hijo: «la familia duplica»); `listarDonaciones` las enseña. Logro «Corazón solidario». Tabla `donacion` en
`V12`: **82 de 82**. La **lista de deseos con espera** (`LISTA_DESEOS`, concepto «compra impulsiva»): `apuntarDeseo`
bloquea la compra de esa recompensa durante `familia.diasEsperaDeseos` días (por defecto 2, de 1 a 7, lo cambia
un adulto con `editarFamilia`); `comprarRecompensa` responde 409 con la fecha mientras espera y, pasada, marca el
deseo COMPRADO; `descartarDeseo` lo deja DESCARTADO y, si ya había esperado, da el logro «Me lo he pensado»
(quitarlo enseguida no cuenta). Lo que no está en la lista se sigue comprando igual. Tabla `deseo` en `V13`:
**85 de 85**. El **adelanto de paga** (`ADELANTO_PAGA`, concepto «deuda»): `pedirAdelanto` (como mucho la mitad
de la paga activa y uno abierto a la vez), `resolverAdelanto` (el adulto lo aprueba, movimiento `ADELANTO_PAGA`
del banco al monedero, o lo rechaza) y `listarAdelantos`. La siguiente paga entra rebajada en lo adelantado más
un 10 % de comisión redondeado hacia arriba (primero de la parte del monedero, luego de la de la hucha) y su
concepto lo dice («menos 11 del adelanto»). Sin logro: pedir prestado no se premia. Tabla `adelanto_paga` en
`V14`: **88 de 88**. Las **suscripciones** (`SUSCRIPCIONES`, «gasto recurrente», `V15`): el adulto marca una
recompensa como suscripción (`suscripcion: true`, precio semanal); `suscribirse` cobra la primera semana y el
liquidador horario cobra cada lunes al precio del momento (`ServicioSuscripciones.cobrarFamilia`). Cada cobro es
una compra normal (con `compra.suscripcion_id`) que el adulto entrega. Sin saldo o sin existencias pasa a
`PAUSADA` (no se crean deudas) y el hijo la reactiva pagando la semana; `cambiarEstadoSuscripcion` da de baja
(logro «Sin ataduras» si ya había pagado alguna semana). Retirar la recompensa cancela sus suscripciones. La
respuesta trae `alMes` (×52/12) y `alAnio` (×52): **91 de 91**. **Mis servicios** (`SERVICIOS`, «emprendimiento»,
`V16`, paquete `servicios`): el hijo publica lo que ofrece y su precio (`ofrecerServicio`, de 1 a 1000;
`retirarServicio`); un adulto lo contrata al precio publicado (`contratarServicio`); el hijo lo marca `HECHO` y el
adulto lo paga (`PAGADO`, movimiento `SERVICIO` del banco al monedero) o lo cancela (`cambiarEstadoContrato`).
Primer cobro: logro «Mi primer negocio»: **97 de 97**. **Oferta y demanda** (`OFERTA_DEMANDA`, «precio y escasez»,
`V17`, sin cambios de esquema): si una recompensa tiene existencias limitadas y quedan 2 o menos, `listarRecompensas`
y `comprar` aplican un 20 % más (hacia arriba, clase `Escasez`) a los hijos con la mecánica; la respuesta trae
`precioBase` y `escasez`. El precio guardado no cambia, así que reponer existencias lo devuelve a su valor.
**Comparar precios** (`COMPARAR_PRECIOS`, «precio unitario», `V18`): una recompensa puede tener un pack
(`packUnidades` por `packPrecio`, no en suscripciones); solo lo ven y compran (`"pack": true` en la compra) los
hijos con la mecánica, la compra guarda sus `unidades`, descuenta esas existencias y las repone si se cancela. Además,
`obtenerComparacion` da cada día una comparación «¿cuál sale más barata por unidad?» que genera el servidor (sin
empates; a veces el pack grande es el más caro) y `responderComparacion` la corrige una sola vez: acertar da 10 puntos
y cinco aciertos, el logro «Ojo de comprador»: **99 de 99**. **El Estado familiar** (`ESTADO_FAMILIAR`, «impuestos y
bienes comunes», `V19`, paquete `bote`): un adulto crea el bote común con `configurarBote` (para qué es, porcentaje de
0 a 50 y meta opcional); desde entonces, al aprobar una tarea de un hijo con la mecánica se retiene ese porcentaje (hacia
abajo) con un movimiento `IMPUESTO` del monedero a una cuenta nueva de tipo `BOTE` (de la familia, sin titular), en la
misma transacción que el pago. `obtenerBote` enseña a toda la familia el saldo y lo que ha aportado cada hijo;
`gastarBote` (adulto, con `Idempotency-Key`) lo pasa al banco (`GASTO_COMUN`) y da el logro «Lo que es de todos» a
quienes aportaron: **102 de 102**. **Préstamos entre hermanos** (`PRESTAMOS`, «crédito y negociación», `V20`, paquete
`prestamos`): un hijo pide prestado a un hermano (`pedirPrestamo`: cantidad, intereses en monedas hasta la mitad y fecha
de devolución entre mañana y 60 días). El hermano acepta, un adulto lo aprueba (`cambiarEstadoPrestamo` a `ACTIVO`,
movimiento `PRESTAMO` de monedero a monedero) y en la fecha `LiquidadorReglas` cobra lo prestado más los intereses
(`DEVOLUCION_PRESTAMO`); si no hay saldo queda `VENCIDO` y se reintenta cada hora, sin pagos a medias. Quien lo pidió puede
devolverlo antes; devolverlo a tiempo da el logro «Buen pagador»: **105 de 105**. Con esto están implementadas todas las
mecánicas del catálogo (`MecanicasTest` usa una de prueba para el caso «Próximamente»). **Avisos** (paquete `avisos`,
sin migración): `listarAvisos?desde=` calcula, con lo que ya guarda cada módulo, lo que ha pasado desde esa fecha para
quien pregunta (al hijo, el dinero que le llega de otros, compras entregadas, tareas que repetir, préstamos que le piden
y servicios que le contratan; al adulto, lo que espera su respuesta). La app lo consulta cada 15 minutos y lo enseña
como notificación local, sin Firebase ni identificadores del móvil en el servidor: **106 de 106**.

## Cómo ejecutarlo

Necesitas **Java 21** y **Docker** (Docker Desktop en Windows/macOS). No hace falta instalar Maven ni
PostgreSQL: el *wrapper* `mvnw` descarga Maven y Docker pone la base de datos.

```bash
cd backend
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```

Spring Boot arranca solo el PostgreSQL de [`compose.yaml`](compose.yaml), Flyway crea las tablas y la API
queda en `http://localhost:8080/api/v1`.

- Documentación interactiva: <http://localhost:8080/swagger-ui.html> (botón *Authorize* para pegar el
  `tokenAcceso`).
- Salud: <http://localhost:8080/actuator/health>
- Datos: `docker compose exec postgres psql -U tfg tfg` (los datos se guardan en el volumen `tfg-datos`;
  `docker compose down -v` los borra).

Prueba rápida con `curl`:

```bash
# 1. Registrar la familia (crea la familia y su adulto administrador, y abre sesión)
curl -i -X POST localhost:8080/api/v1/familias -H 'Content-Type: application/json' \
  -d '{"nombreFamilia":"Familia Morales","nombre":"Miguel","email":"miguel@example.org",
       "contrasena":"contrasena-segura","aceptaPrivacidad":true}'
# 201 Created, cabecera Location: /api/v1/familias/1, y en el cuerpo tokenAcceso y familiaId

# 2. Más tarde, iniciar sesión es crear una sesión
curl -X POST localhost:8080/api/v1/sesiones -H 'Content-Type: application/json' \
  -d '{"tipo":"CONTRASENA","email":"miguel@example.org","contrasena":"contrasena-segura"}'

# 3. Usar la API con el token
curl localhost:8080/api/v1/familias/1/miembros -H "Authorization: Bearer <tokenAcceso>"
```

Si el puerto 5432 ya lo usa un PostgreSQL instalado en el equipo, arranca con otro puerto:
`BD_PUERTO=5433 ./mvnw spring-boot:run` (en PowerShell: `$env:BD_PUERTO=5433; .\mvnw.cmd spring-boot:run`).

Desde IntelliJ: abre la carpeta `backend` como proyecto Maven y ejecuta `TfgApplication` (con Docker
abierto).

### En producción

[`Dockerfile`](Dockerfile) construye la imagen (JRE 21, usuario sin privilegios) y arranca con el perfil
`prod` ([`application-prod.yaml`](src/main/resources/application-prod.yaml)): la base de datos y la clave
de los JWT llegan por variables de entorno (`BD_URL`, `BD_USUARIO`, `BD_CONTRASENA`, `JWT_SECRETO`) y no
tienen valor por defecto, así que sin ellas no arranca; Swagger está apagado y Actuator solo expone
`health`. El servidor completo (PostgreSQL + backend + Caddy con HTTPS) está en
[`../despliegue`](../despliegue) y la guía paso a paso en [`docs/despliegue.md`](../docs/despliegue.md).
La CI construye también la imagen y valida el compose de producción.

## Pruebas

```bash
./mvnw verify
```

Las pruebas arrancan un PostgreSQL 16 real en un contenedor (Testcontainers), aplican las migraciones y
prueban la API de punta a punta con MockMvc. GitHub Actions las pasa en cada push y pull request que toque
`backend/` o `docs/diseno/` ([`.github/workflows/backend.yml`](../.github/workflows/backend.yml)).

| Prueba | Qué comprueba |
|---|---|
| `AccesoTest` | Registro, login, rotación del token de refresco, cierre de sesión, vinculación con QR de un solo uso, invitación del segundo adulto, límite de intentos de PIN y de contraseña (10 fallos seguidos por correo → 15 min), permisos por rol |
| `FamiliaTest` | Editar familia, alta de hijo (monedero, solo año de nacimiento, consentimiento), aislamiento entre familias (404), reglas de edición, baja con anonimización, revocar dispositivo |
| `ServicioEtapasTest` | Etapa según edad y nivel, etapa fijada por los padres |
| `LibroContableTest` | Reglas del dinero en la base de datos: saldos por disparador, sin saldo negativo, libro de solo inserción, saldo protegido, sentido de cada tipo, correcciones completas, titular de la misma familia, borrado de una familia entera y solo de la marcada |
| `CuentasTest` | Quién ve qué cuentas, ajustes que ingresan o retiran sin dejar saldo negativo, `Idempotency-Key`, historial paginado con saldo tras cada movimiento, correcciones una sola vez, categorías |
| `TareasTest` | Plantillas, asignaciones creadas al consultar el día (diarias, semanales, únicas), entrega, aprobación que paga una sola vez, rechazo con motivo, caducidad, edición sin cambiar lo pactado, archivado, permisos, resumen, borrar una familia con tareas pagadas |
| `TiendaTest` | Plantillas, precio en euros convertido y exacto, catálogo, compra que cobra con la categoría y resta existencias, coste de oportunidad, sin saldo, agotada, precio cambiado, historial de precios, archivar, `Idempotency-Key`, entregar y cancelar (devuelve monedas y existencia), canje por euros con céntimos exactos, compras en dinero real y su pago, borrar una familia con compras |
| `HuchasTest` | Crear con meta y fecha, aportar hasta la meta, retirar, cerrar (devuelve el saldo), hucha bloqueada (solo con la mecánica y con saldo, de 1 a 26 semanas, el premio se fija al bloquear con el premio semanal que pone el adulto, repetir el `PUT` no cambia nada, se cobra una sola vez al llegar la fecha con experiencia y «Paciencia de oro», renunciar al sacar, quien la cierra el mismo día de la fecha cobra), hermanos aislados, edición, máximo de huchas abiertas, `Idempotency-Key` |
| `InteresesTest` | Redondeo hacia abajo, quién configura y quién ve la regla, próxima liquidación, ningún pago por un periodo en que la regla no existía, simple (los intereses no generan interés) y compuesto, una sola vez por periodo, base = saldo mínimo del periodo, regla inactiva |
| `ContratoApiTest` | Cada operación implementada existe en `openapi.yaml` con la misma ruta, método y `operationId`, y pide en `@RequiereMecanica` la misma mecánica que su `x-mecanica` |
| `MecanicasTest` | Mecánicas según etapa y nivel con su texto de desbloqueo, 403 `MECANICA_BLOQUEADA`, ajustes de los padres (adelantar, desactivar, automática), etapa fijada, permisos (un hijo solo ve lo suyo), progreso, interés solo con su mecánica |
| `CurvaNivelesTest` | Experiencia de cada nivel (50·n·(n−1)) y nivel de una experiencia |
| `ExperienciaTest` | Experiencia por tareas (poca, tres al día), por ahorrar (una vez por semana) y por interés; logros al primer comportamiento, «Ahorrador constante» tras 10 semanas, meta solo si la hucha lleva una semana, subida de nivel, historial con su explicación, editar al hijo no pisa su experiencia, hitos sin puntos, permisos |
| `EstadisticasTest` / `CalculoEstadisticasTest` | Serie de saldo por periodo, ingresos por tipo, gastos por categoría (las devoluciones restan, las correcciones anulan el original), tasa de ahorro, intervalos y permisos |
| `CuestionariosTest` | Preguntas sin la respuesta correcta, corrección por área PISA, puntuación de hábitos aparte, una vez por momento (409 `YA_RESPONDIDO`), el final una semana después del inicial, respuestas incompletas, repetidas, fuera de rango o de otro cuestionario, cada uno responde el suyo, un hijo solo ve sus resultados |
| `PagaTest` | Paga semanal con una parte a la hucha, una vez por día de paga, el hijo la ve pero no la cambia, quitarla deja de pagar; pagas atrasadas (como mucho 52) y mensual el día 28; cambiar la cantidad mantiene el calendario y cambiar el día lo reinicia; sin la mecánica `PAGA` no se paga; validaciones (día, porcentaje sin hucha, hucha de otro hijo, adulto) |
| `InflacionTest` | 1 % al mes sobre 10 monedas: sigue en 10 cuatro meses y pasa a 11 el quinto (precio exacto 10,5101); las de dinero real no suben; historial de precios con motivo `INFLACION`; un precio cambiado a mano reinicia el exacto; regla inactiva |
| `PresupuestoTest` | Solo el hijo con la mecánica lo hace y el adulto lo ve; gasto por partida con su porcentaje; empezada la semana solo se bajan límites, la siguiente se rehace libremente; gastar sin partida incumple; hecho después de gastar no da experiencia; cierre una sola vez con «Cuentas claras» y, tras cuatro semanas seguidas, «Planificador»; semana cerrada (409 `SEMANA_CERRADA`), fecha que no es lunes, demasiado lejos, partidas repetidas, vacías o de categorías que no existen |
| `TransferenciasTest` | Un hijo envía monedas a un hermano con concepto, solo con la mecánica, sin cobrar dos veces con la misma `Idempotency-Key`, sin saldo no, sin experiencia; solo a hermanos activos de su familia (ni a sí mismo, ni a un adulto, ni a otra familia, ni a un hermano dado de baja); los adultos no transfieren |
| `RetosTest` | Proponer (solo adultos, con la mecánica que el tipo necesita, uno por semana), cada hijo ve y acepta solo los suyos, un reto aceptado no se retira, progreso en vivo, cierre una sola vez con su pago `RECOMPENSA_RETO`, experiencia y «Reto superado»; fallado, caducado y retirado; comprobación de no gastar en una categoría, tasa de ahorro, saldo mínimo y gastar menos; validaciones de objetivo, categoría, semana, hijo y premio |
| `FelicitacionesTest` | El adulto felicita (texto recortado, de 1 a 140 caracteres, solo a hijos, `Location`), el hijo ve las suyas y las marca como leídas una sola vez (`sinLeer`); un hijo no felicita ni ve ni lee las de su hermano, y otra familia tampoco; se borran con la baja del hijo y al cumplir un año |
| `EsquemaIteracion4Test` | Reglas de V6 en la base de datos: experiencia de solo inserción y sin duplicados, sentido de `RECOMPENSA_RETO`, objetivo y categoría de cada tipo de reto, borrado de una familia con experiencia y retos |

## Dónde está cada cosa

```
backend/
├── pom.xml                       dependencias (Spring Boot 4.1.2, springdoc, Testcontainers)
├── compose.yaml                  PostgreSQL 16 para desarrollo
├── src/main/resources/
│   ├── application.yaml          configuración (base de datos, JWT, duraciones)
│   └── db/migration/             V1 núcleo, V2 revisión del modelo, V3 tareas, V4 tienda e interés, V5 plantillas con categoría, V6 iteración 4, V7 preguntas, V8 presupuesto, V9 retos, V10 hucha bloqueada, V11 felicitaciones, V12 hucha solidaria, V13 lista de deseos, V14 adelanto de paga, V15 suscripciones, V16 servicios, V17 oferta y demanda, V18 comparar precios, V19 bote común, V20 préstamos
└── src/main/java/es/upm/tfg/     un paquete por módulo (package-by-feature)
    ├── comun/                    errores RFC 9457 con «codigo», hashes, reloj, springdoc
    ├── seguridad/                Spring Security, emisión y validación del JWT, UsuarioActual
    ├── familia/                  familia, miembros, etapas  (ControladorFamilia)
    ├── acceso/                   registro, sesiones (contraseña, refresco, QR, invitación), dispositivos
    ├── cuentas/                  cuentas, libro (ServicioLibro), historial, ajustes, correcciones, huchas
    ├── tareas/                   tareas, plantillas, asignaciones, entregas y revisiones
    ├── tienda/                   recompensas, compras, canjes por euros y pagos pendientes
    ├── reglas/                   interés, paga e inflación, y su liquidación periódica (LiquidadorReglas)
    ├── progreso/                 mecánicas por etapa y nivel (x-mecanica), experiencia, niveles, logros e hitos
    ├── estadisticas/             datos de las gráficas de un hijo
    ├── presupuesto/              presupuesto semanal por categorías y su cierre
    ├── retos/                    retos semanales: proponer, aceptar, comprobar y pagar
    ├── felicitaciones/           mensajes cortos de los adultos a un hijo, y su borrado al año
    └── cuestionarios/            cuestionario de conocimientos inicial y final
```

Las migraciones crecen con las iteraciones: `V2__correcciones_modelo.sql` aplica la revisión del modelo de
datos a las tablas de V1, `V3__tareas.sql` crea las de tareas y limita `borrar_familia` a la familia marcada,
y `V4__tienda_ahorro_interes.sql` crea las de la tienda, la regla de interés y las liquidaciones. `V5__plantillas_con_categoria.sql` da a cada plantilla de recompensa su categoría (y su importe en euros a las de dinero real, que en monedas depende del cambio de cada familia) y a las categorías comunes un `codigo` estable, para no buscarlas por su nombre. Una migración ya aplicada no se edita; los cambios van en una nueva.

## Diseño de las rutas

La API se organiza en recursos con sustantivos en plural, anidados como máximo colección/elemento/colección,
siguiendo las guías de [Microsoft](https://learn.microsoft.com/en-us/azure/architecture/best-practices/api-design),
[Zalando](https://opensource.zalando.com/restful-api-guidelines/) y [Google](https://google.aip.dev/122):

| Recurso | Rutas |
|---|---|
| Familia (raíz) | `POST /familias` (registro), `GET/PATCH /familias/{familiaId}` |
| Miembros | `GET/POST /familias/{familiaId}/miembros`, `GET/PATCH/DELETE /familias/{familiaId}/miembros/{miembroId}` |
| Sesiones | `POST /sesiones` (login, refresco, QR o invitación según `tipo`), `GET/PATCH/DELETE /sesiones/actual` |
| Datos de un miembro | `/familias/{familiaId}/miembros/{miembroId}/progreso`, `/paga`, `/presupuestos/{semana}`... |

- **Sin verbos en la URL.** Una acción que se repite es un recurso nuevo en una subcolección
  (`POST .../huchas/{huchaId}/aportaciones`, `POST .../asignaciones/{asignacionId}/revisiones`); un cambio
  de estado que ocurre una vez es un subrecurso único que se fija con `PUT` (`PUT .../compras/{compraId}/entrega`).
- **Iniciar sesión es crear una sesión.** Las cuatro formas de entrar comparten `POST /sesiones` y se
  distinguen por `tipo`, igual que los *grant types* de OAuth 2.0 (RFC 6749) en un único endpoint de token.
- **La familia va en la ruta y se comprueba contra el token.** Si `{familiaId}` no es la familia del token,
  la respuesta es 404. Lo hace un único interceptor, `seguridad/ComprobadorFamilia`, antes de cualquier
  controlador, así que ninguna ruta nueva puede olvidarlo.
- **`POST` que crea responde 201 con cabecera `Location`.**

La justificación completa, con la regla concreta de cada guía y la tabla de rutas antes y ahora, está en
[`docs/diseno/api/diseno-rest.md`](../docs/diseno/api/diseno-rest.md).

## Decisiones de la iteración 1

- **Autenticación.** El adulto entra con correo y contraseña (BCrypt). El hijo no tiene correo: su móvil
  canjea un código QR de un solo uso que caduca a los 10 minutos. Cada sesión es una fila de `dispositivo`
  con un **token de refresco** opaco (solo se guarda su SHA-256) que se rota en cada uso, y un **token de
  acceso JWT** de 15 minutos firmado con HMAC-SHA256. Spring Security valida el JWT como servidor de recursos
  OAuth2; no hay sesión en el servidor.
- **Roles.** El JWT lleva el miembro, su familia y su rol (`ADULTO_ADMIN`, `ADULTO`, `HIJO`). Las rutas se
  protegen con `@PreAuthorize` según la columna `x-roles` del contrato. Un adulto edita a los hijos y a sí
  mismo; solo el administrador edita a otros adultos, invita y da de baja.
- **Aislamiento entre familias (RNF-03).** Toda consulta filtra por la familia del token. Un id de otra
  familia responde 404, no 403, para no revelar que existe.
- **Datos del menor (RNF-05, RNF-06).** Del hijo solo se guardan nombre o apodo, avatar, año de nacimiento
  y hash del PIN. La baja borra esos datos pero conserva la fila, porque los movimientos del libro apuntan a
  ella y el libro es de solo inserción.
- **PIN.** Se comprueba al refrescar la sesión si el hijo entra con PIN en vez de huella. Tras 5 fallos el
  dispositivo queda bloqueado 15 minutos. El contador está en memoria (suficiente con un servidor).
- **Saldos.** Los mantiene el disparador de la base de datos; la entidad `Cuenta` no puede escribir el saldo.

**Limitaciones conocidas** (para iteraciones siguientes o el capítulo de trabajo futuro): un JWT ya emitido
sigue valiendo hasta 15 minutos después de revocar su dispositivo; los tokens de refresco no caducan por
inactividad; la clave JWT de `application.yaml` es solo de desarrollo (en producción, variable
`JWT_SECRETO`).

## Decisiones de la iteración 2

- **Un único punto mueve dinero.** `cuentas/ServicioLibro` inserta los movimientos; ningún módulo toca
  saldos. Comprueba antes el saldo para dar un mensaje claro ("Faltan 5 monedas"), y si dos operaciones
  llegan a la vez, la restricción `saldo_no_negativo` de la base de datos rechaza la segunda y la API
  responde igualmente `409 SALDO_INSUFICIENTE`.
- **Escrituras con JPA, lecturas con SQL.** Las entidades cambian estado; los listados (historial con saldo
  acumulado, resumen) son consultas SQL con `JdbcClient`, porque usan ventanas y sumas.
- **Asignaciones bajo demanda.** Las de las tareas diarias y semanales se crean al consultar el día de hoy,
  con `INSERT ... ON CONFLICT DO NOTHING` para que dos consultas a la vez no las dupliquen; no hay proceso
  nocturno. La de una tarea única se crea al crearla y sigue abierta hasta su fecha límite. Una pendiente
  caduca al acabar su día. "Hoy" se calcula con la zona horaria de la familia.
- **Lo pactado se respeta.** La asignación guarda la recompensa del día en que se creó; editar la tarea
  solo afecta a las siguientes. La periodicidad no se cambia: para eso se crea otra tarea. `PATCH` cambia
  solo los campos que vienen.
- **Revisión.** La fila de la asignación se bloquea (`SELECT ... FOR UPDATE`): si dos adultos aprueban a
  la vez, el segundo recibe 409 y solo se paga una vez. Rechazar exige un comentario y devuelve la tarea a
  PENDIENTE; cada revisión queda en `revision_tarea`. Aprobar publica el evento `TareaAprobada`, que en la
  iteración 4 escucharán la experiencia y los logros.
- **Idempotencia.** Ajustes y aprobaciones aceptan la cabecera `Idempotency-Key`: si la app repite la
  petición, devuelve el resultado ya hecho sin cobrar dos veces.
- **El banco no se lista por defecto.** Su saldo negativo (las monedas en circulación) confunde; un adulto
  lo ve con `?tipo=BANCO`.
- **`borrar_familia` solo borra la familia marcada.** Antes bastaba un `SET tfg.borrando_familia = 'si'`
  para borrar movimientos de cualquier familia. Ahora la marca es el id de la familia. Las FK de autoría de
  las tablas nuevas son diferibles, porque si no la cascada fallaba con tareas ya revisadas.

**Limitaciones de la iteración 2:** corregir el pago de una tarea no la desaprueba (queda APROBADA con su
corrección en el historial); la aplicación usa un único usuario de base de datos, dueño de las tablas, que podría
desactivar los disparadores (cerrarlo pide un segundo usuario sin ese permiso).

## Decisiones de la iteración 3

- **Comprar es una transacción.** Se bloquea la fila de la recompensa (`SELECT ... FOR UPDATE`) para que
  dos hermanos no se lleven la última unidad, se cobra con un movimiento `COMPRA` monedero → banco que
  lleva la categoría de la recompensa (base del presupuesto de la iteración 4), se resta una existencia y
  se crea la compra. Si la recompensa es de dinero real, también el pago pendiente. El id de la compra se
  pide a la secuencia antes del cobro, para que el movimiento apunte a la compra y la compra al movimiento.
- **El hijo no paga más de lo que vio.** La compra puede llevar `precioEsperado`; si el precio ha cambiado,
  la API responde `409 PRECIO_CAMBIADO` con el precio nuevo. Cada precio queda en `precio_recompensa`.
- **Coste de oportunidad.** La respuesta de la compra trae `mensajeCosteOportunidad`, el mensaje educativo
  de CU-16: lo que habría avanzado la hucha más cercana a su meta ("Si hubieras ahorrado estas 20 monedas,
  te faltarían 30 en vez de 50 para tu hucha «Bici nueva»") o, si no tiene huchas, cuántas de sus tareas
  vale esa compra.
- **Cancelar no borra el cobro.** Se devuelve el dinero con un movimiento `DEVOLUCION_COMPRA` (el libro
  sigue siendo de solo inserción), se repone la existencia y se borra el pago pendiente aún no pagado. En
  dinero real, entregar la compra y marcar el pago son lo mismo: cualquiera de los dos cierra el otro.
- **Euros exactos.** El precio en euros se convierte con `monedasPorEuro` y se rechaza si no sale un número
  entero de monedas; un canje o una recompensa en dinero real tiene que dar céntimos exactos, y si no, el
  error propone la cantidad válida más cercana (con 3 monedas por euro, 9 en vez de 10).
- **Una hucha es una cuenta.** Aportar y retirar son movimientos `AHORRO` y `RETIRADA_HUCHA` entre dos
  cuentas del mismo titular (el disparador lo exige). Cerrarla devuelve el saldo al monedero. Como mucho
  5 abiertas por hijo, para que cada una sea una meta clara. Al llegar a la meta se publica `MetaCumplida`.
- **Interés sobre el saldo mínimo del periodo.** Solo gana interés el dinero que ha estado en la hucha todo
  el periodo, como en muchas cuentas de ahorro reales; así no sirve meter monedas el domingo y sacarlas el
  lunes, y el hijo aprende que el interés premia el tiempo. En simple, los intereses ya cobrados no generan
  más interés; en compuesto, sí. Se redondea hacia abajo y el concepto del movimiento explica la cuenta
  ("Interés simple 2 % sobre 150 monedas (semana del 7/12)").
- **Liquidación periódica e idempotente.** `reglas/LiquidadorReglas` (antes `LiquidadorIntereses`) se ejecuta al arrancar y cada hora
  (`app.liquidaciones.cron`), porque cada familia tiene su zona horaria. Cada hucha y periodo tienen su fila en
  `liquidacion` con clave única, así que repetir la ejecución no paga dos veces. Cada hucha va en su propia
  transacción. La regla guarda desde cuándo está activa (`activa_desde`, columna nueva respecto al diseño):
  solo se pagan los periodos que empiezan después, para no pagar una semana en la que no existía.
- **Las mecánicas aún no se comprueban.** El contrato marca tienda, huchas e interés con su mecánica
  (`x-mecanica`), que se desbloquea por etapa y nivel; como la experiencia y los niveles llegan en la
  iteración 4, de momento todo está abierto para todos los hijos, igual que las tareas en la iteración 2.

**Periodos atrasados:** si el servidor estuvo apagado varios periodos, la siguiente liquidación los paga
todos, en orden y como mucho 52, desde que se activó la regla. El interés de un periodo atrasado cuenta
para el siguiente como si se hubiera pagado a su hora (el compuesto calcula sobre él y el simple lo
descuenta), aunque el movimiento lleve la fecha del día en que se paga.

**Limitaciones de la iteración 3:** `PATCH` no puede quitar la fecha objetivo de una hucha ni volver a poner existencias ilimitadas;
el bloqueo de huchas con bonificación (RF-20), la paga periódica (RF-11) y la inflación (RF-17) quedan para
la iteración 4.

### Probar el interés en local

El interés se paga al empezar cada periodo por el periodo anterior completo, así que en una prueba manual
hay que esperar dos lunes. Para verlo antes, sin tocar el código, se puede adelantar la fecha de activación
de la regla y la de la hucha en la base de datos de desarrollo y reiniciar el backend:

```sql
-- docker compose exec postgres psql -U tfg tfg
UPDATE regla_interes SET activa_desde = now() - interval '15 days';
-- y para que haya saldo "de toda la semana pasada", una aportación con fecha antigua:
INSERT INTO movimiento (familia_id, cuenta_origen_id, cuenta_destino_id, cantidad, tipo, concepto, creado_en)
VALUES (1, <monedero>, <hucha>, 100, 'AHORRO', 'Ahorro de prueba', now() - interval '10 days');
UPDATE cuenta SET creada_en = now() - interval '15 days' WHERE id = <hucha>;
```

Al arrancar, el backend liquida la semana pasada y la hucha recibe su interés. Las pruebas automáticas
(`InteresesTest`) lo comprueban sin tocar fechas, llamando a la liquidación con un "hoy" futuro.

## Decisiones de la iteración 4

- **Una sola migración, V6, al principio.** Crea todas las tablas de la iteración (paga, inflación,
  presupuesto, experiencia, logros, retos y cuestionarios), copiadas de `esquema.sql`, que ya estaba
  revisado. Las preguntas de los cuestionarios irán en otra migración cuando estén revisadas. Lo que cambia
  respecto al diseño está en el apartado 4.1 de `docs/diseno/modelo-datos.md`.
- **Retos semanales (RF-24, sin diseño hasta ahora).** Tabla `reto` con 8 tipos cerrados, todos
  comprobables con el libro contable al cerrar la semana: ahorrar una cantidad, completar tareas, cumplir
  el presupuesto, no gastar en una categoría, tasa de ahorro, no tocar las huchas, saldo mínimo y gastar
  menos que la semana anterior. Superarlo da experiencia, un logro y las monedas que fija el adulto, con un
  movimiento nuevo `RECOMPENSA_RETO` (banco → monedero, comprobado por el disparador).
- **`x-mecanica` en un solo sitio.** `@RequiereMecanica("TIENDA")` en el método del controlador y
  `progreso/ComprobadorMecanicas` lo aplica antes de llegar a él, como `ComprobadorFamilia` con la familia.
  Un hijo sin la mecánica recibe `403 MECANICA_BLOQUEADA` con un texto para niños ("Hucha con meta: Se
  desbloquea en el nivel 2"). A los adultos no les afecta. `ContratoApiTest` comprueba que la anotación y
  la etiqueta del contrato coinciden, para que no se olvide en las operaciones siguientes.
- **Qué está desbloqueado.** Lo de las etapas anteriores a la del hijo, y lo de su etapa cuando llega al
  nivel mínimo. Con la etapa automática equivale a exigir etapa y nivel a la vez; si los padres fijan la
  etapa, al adelantarla se abre todo lo anterior y al retrasarla se cierra lo siguiente. Un ajuste de los
  padres en una mecánica (`ACTIVADA` o `DESACTIVADA`) manda sobre todo.
- **El interés también depende de la mecánica.** Solo cobra el hijo con `INTERES_SIMPLE` o
  `INTERES_COMPUESTO` (según la modalidad de la familia). Si no la tiene, el periodo se cierra sin pago y
  no se recupera al desbloquearla.
- **No quitar nada al actualizar.** Con las reglas nuevas, un hijo de nivel 1 no puede crear huchas (nivel
  2) ni cobrar interés (nivel 5). La V6 deja activadas a mano las mecánicas que cada hijo ya usaba.
- **Niveles.** Para llegar al nivel n hacen falta 50·n·(n−1) puntos de experiencia (`CurvaNiveles`): 100
  para el 2, 1.000 para el 5 y 4.500 para el 10.
- **La experiencia, como el dinero.** `ServicioExperiencia` es el único que la da: un apunte en
  `evento_experiencia` (de solo inserción, con clave única por motivo y origen, así que repetir un evento
  no da puntos dos veces), el disparador suma y el servicio sube el nivel. JPA no escribe nunca
  `experiencia` ni `nivel` (`insertable`/`updatable = false`), para que editar a un hijo no pise lo ganado.
- **Un motor que escucha.** `MotorExperiencia` escucha los eventos que ya publicaban tareas, tienda,
  huchas e interés (y dos nuevos: `HuchaCreada` y `AhorroRealizado`) en la misma transacción, así que esos
  módulos no saben nada de la experiencia. Si un pago se deshace, sus puntos también.
- **Pocos puntos por tareas, muchos por decisiones financieras** (regla de CU-26). Tarea aprobada: 5, y
  solo las tres primeras del día. Ahorrar algo en la semana: 40, una vez por semana. Llenar una hucha: 100,
  solo si lleva una semana abierta (si no, bastaría con una meta de 1 moneda). Cada interés cobrado: 20.
  Cada logro suma sus puntos del catálogo. Con una semana normal se llega al nivel 2 en unos días y al 5 en
  unas cuatro, contando el presupuesto y los retos de los bloques siguientes. Los valores están juntos en
  `MotorExperiencia` para ajustarlos tras las pruebas con familias.
- **Hitos sin ranking.** `hitosFamilia` dice quién tiene cada logro y a quién le falta, sin puntos ni
  orden, para que la familia celebre los logros sin comparar a los hermanos (RF-43).
- **Estadísticas desde el libro.** Se calculan con los movimientos del hijo en la zona horaria de la
  familia (`CalculoEstadisticas`, probado sin base de datos). Meter o sacar de una hucha no es ingreso ni
  gasto; una devolución resta del gasto de su categoría, y una corrección anula el ingreso o gasto
  original. La tasa de ahorro es (ingresos − gastos) / ingresos, entre 0 y 1: la parte de lo ganado que no
  se ha gastado. Como mucho 366 periodos por consulta.
- **Cuestionario de conocimientos y hábitos (RF-44).** Mide si la app enseña algo: cada miembro responde
  el de su rol al empezar (`INICIAL`) y al final (`FINAL`). Hay preguntas de conocimiento, con una
  respuesta correcta y aciertos por área de PISA, y de hábito (comportamientos y actitudes), sin respuesta
  correcta: sus opciones van de la peor costumbre a la mejor y cada una vale su posición, de modo que
  suman una puntuación de hábitos aparte. Adultos: las 7 de conocimiento de la encuesta OCDE/INFE
  (inflación, interés simple y compuesto, riesgo y rentabilidad, diversificación), traducidas y en euros,
  sus preguntas de comportamiento y actitud (las de actitud puntúan más cuanto más en desacuerdo, como en
  la OCDE) y una propia: cuánto hablan de dinero con sus hijos. Hijos: 16 propias y sencillas, cuatro por
  cada área de PISA 2022, y 6 de hábitos como las del cuestionario de PISA 2022. `V7` añade a `pregunta`
  la columna `tipo` y deja `opcion_correcta` vacía en las de hábito. Fuentes: OECD/INFE *Toolkit for
  Measuring Financial Literacy and Financial Inclusion* (2022) y OECD *PISA 2022 Assessment and Analytical
  Framework* (2023).
- **Paga (RF-11).** Cada hijo puede tener una: cantidad, semanal (día 1-7, de lunes a domingo) o mensual
  (día 1-28, para que exista en todos los meses), y un porcentaje de ahorro que va solo a una de sus huchas
  abiertas, con dos movimientos `PAGA` (banco → monedero y banco → hucha). Así el hijo «se paga primero»
  sin tener que acordarse. La parte de ahorro se redondea hacia abajo. Se paga el día que toca, en la zona
  horaria de la familia, con su fila en `liquidacion`; si el servidor estuvo apagado, recupera como mucho
  52 pagas. Cambiar la cantidad o el porcentaje no toca el calendario, pero cambiar el día o la
  periodicidad (o reactivarla) la cuenta desde ese momento, para no pagar días que no existían. Si la hucha
  de destino se cierra, todo va al monedero. Sin la mecánica `PAGA`, ese día se cierra sin pago.
- **Inflación (RF-17).** Una regla por familia: el día 1 de cada mes los precios de la tienda suben su
  porcentaje (hasta un 20 % al mes). Para que una subida pequeña se note con el tiempo y no se pierda al
  redondear, cada recompensa guarda su precio exacto con 4 decimales (`precio_exacto`, columna de V6) y
  cobra su redondeo, como mínimo 1: al 1 %, un premio de 10 monedas pasa a 11 al quinto mes. No suben las
  recompensas en dinero real (su precio sale de euros reales) ni las archivadas. Cada subida queda en
  `precio_recompensa` con motivo `INFLACION`, y un precio cambiado a mano vuelve a ser el exacto. Junto con
  el interés de las huchas, enseña que el dinero guardado sin interés compra cada vez menos.
- **Inflación mensual también en la prueba con familias.** Es la periodicidad real (el IPC se publica
  cada mes), así que no se acelera para la evaluación: en dos semanas de prueba habrá como mucho una
  subida, y al 1-2 % apenas se nota. Es una limitación de la evaluación, no del diseño; para verla antes
  en local basta con adelantar `activa_desde` de `regla_inflacion` en la base de datos de desarrollo,
  como con el interés.
- **Presupuesto semanal (RF-21).** El hijo reparte lo que piensa gastar en la semana (de lunes a
  domingo, en la zona de la familia) entre categorías, para esta semana o hasta cuatro por delante. Lo
  gastado en cada partida sale del libro con las mismas reglas que las estadísticas
  (`ServicioEstadisticas.gastosPorCategoria`): las devoluciones restan y las correcciones anulan; lo que
  sale sin categoría (un ajuste de los padres) no cuenta. Gastar en una categoría sin partida es salirse
  del presupuesto (CU-24, 2a), y la respuesta la muestra como una partida de límite 0. No bloquea
  compras: la app avisa antes de comprar si la partida pasa del 80 % o del 100 %, que es cuando el aviso
  sirve para decidir; las columnas `aviso_80_en` y `aviso_100_en` quedan para las notificaciones (RF-28).
- **Un presupuesto sin trampas.** Empezada la semana, los límites solo se pueden bajar (o quitar una
  partida); subir uno da `409 ESTADO_INVALIDO`. Y la semana solo da experiencia si el presupuesto se hizo
  antes del primer gasto (`creado_en`, columna nueva de V8): si no, bastaría con hacerlo el domingo con
  lo ya gastado. Se ve igual, con `cuentaParaLogros` a falso para que la app lo explique.
- **Cierre del domingo.** La liquidación horaria cierra las semanas terminadas, en orden y una sola vez
  (fila `CIERRE_PRESUPUESTO` en `liquidacion`), y anota si se cumplió. Si se cumplió y contaba, publica
  `PresupuestoCumplido`: `MotorExperiencia` da 30 puntos, «Cuentas claras» la primera vez y
  «Planificador» tras cuatro semanas seguidas.
- **Retos semanales (RF-24).** No tenían API en el contrato (el análisis lo dejó como hueco para esta
  iteración); se añaden 5 operaciones con el mismo estilo que el resto: proponer es un `POST` a
  `/retos`, y aceptar y retirar son cambios de estado únicos (`PUT .../aceptacion` y `PUT .../retirada`),
  como entregar o cancelar una compra. Un adulto propone un reto a un hijo para esta semana o hasta cuatro
  por delante, con las monedas que gana si lo supera; la experiencia (50 puntos) la fija el sistema y se
  guarda en el reto al proponerlo, para que cambiar el valor después no cambie los retos ya propuestos.
- **Un reto con sentido.** Cada tipo pide la mecánica que usa: no se propone ahorrar en huchas a quien aún
  no tiene huchas, ni cumplir un presupuesto a quien no lo tiene desbloqueado, ni gastos a quien no tiene
  tienda (el error dice cómo adelantársela). Uno por hijo y semana (índice de V9), para que sea un
  objetivo claro.
- **Un trato es un trato.** El adulto solo puede retirar un reto que el hijo aún no ha aceptado. Lo que no
  se acepta antes de que acabe la semana caduca.
- **Comprobado con el libro.** Al cerrar la semana (después del presupuesto, porque un tipo de reto usa su
  resultado), la liquidación comprueba cada reto aceptado con las mismas cuentas que las estadísticas y el
  presupuesto, una sola vez (fila `RETO` en `liquidacion`). Si lo supera, cobra con un movimiento
  `RECOMPENSA_RETO` del banco al monedero y `MotorExperiencia` le da la experiencia y «Reto superado».
  Mientras la semana está abierta, la respuesta lleva el `progreso` con las mismas cuentas, para que el
  hijo vea cómo va.
- **Transferencias entre hermanos (RF-13).** Solo de hijo a hermano activo, con concepto obligatorio
  (decir para qué es un pago es lo primero que se aprende de una transferencia) e `Idempotency-Key`.
  No dan experiencia: si la dieran, dos hermanos la ganarían pasándose las mismas monedas una y otra
  vez. En las estadísticas y los retos cuentan como gasto de quien envía e ingreso de quien recibe.
- **Hucha bloqueada (RF-20): lo que ves es lo que cobras.** El premio se calcula al bloquear con el
  saldo de ese momento (`floor(saldo × pb semanal × semanas / 10000)`) y se guarda (V10); lo que se
  aporte después no lo cambia, porque si no bastaría con bloquear la hucha vacía y llenarla el último
  día. De 1 a 26 semanas y con saldo. El adulto elige el premio semanal con `editarFamilia`
  (`bloqueoPbSemanal`, de 0 a 10 %; por defecto 1 %) y solo afecta a los bloqueos nuevos. Al llegar la
  fecha, `ServicioDesbloqueos` paga `BONIFICACION_BLOQUEO`, quita el bloqueo y `MotorExperiencia` da
  50 puntos y «Paciencia de oro». Sacar antes exige renunciar al premio. Si el hijo saca o cierra la
  hucha el mismo día de la fecha, antes de que pase la liquidación horaria, se liquida en ese momento
  para que no pierda el premio por adelantarse.
- **Felicitaciones: elogiar en persona, sin guardar de más.** El adulto manda a un hijo una frase hecha
  de la app o un texto propio de hasta 140 caracteres (`POST .../miembros/{id}/felicitaciones`); el hijo
  la lee y la marca como leída (`PUT .../felicitaciones/{id}/lectura`, cambio de estado único que
  conserva la primera fecha). El hijo no responde, para no guardar texto libre del menor. Se guardan
  un año: `ServicioFelicitaciones` borra cada día las más antiguas (`app.felicitaciones.cron`) y la
  lista ya no las enseña aunque aún no se hayan borrado; con la baja del hijo se borran todas las suyas
  y con `borrar_familia()` caen en cascada. No dan experiencia: son un mensaje, no un premio.
- **Un solo liquidador.** `LiquidadorIntereses` pasa a ser `LiquidadorReglas`: cada hora paga las pagas,
  después los intereses (así la paga ahorrada cuenta en la hucha), los premios de las huchas bloqueadas
  que llegan a su fecha, después aplica la inflación, luego
  cierra las semanas de presupuesto y por último los retos de esas semanas. Se
  desactiva con `app.liquidaciones.activo=false`, como en las pruebas.
- **La respuesta correcta no sale del servidor.** `obtenerCuestionario` no la devuelve y el resultado solo
  dice cuántas se aciertan por área, para que el cuestionario final siga midiendo. Hay que responder todas
  las preguntas, una vez cada una; cada miembro responde solo el suyo (un adulto no puede contestar por su
  hijo); el final necesita el inicial hecho hace al menos 7 días (`ESPERA_FINAL`). No da experiencia, para
  que nadie lo haga por los puntos.
- **Un hijo ve sus propios resultados.** `resultadosCuestionarios` era solo para adultos; ahora un hijo
  también puede llamarlo y recibe solo los suyos, que la app necesita para saber si le toca el inicial o
  el final. El contrato está actualizado.

## Aprende: vídeos con pregunta

- **Un catálogo curado, no un buscador.** V21 crea la tabla `video` con 31 vídeos de YouTube en español
  para niños (`familia_id` NULL), cada uno de una mecánica y casi todos con una pregunta de tres respuestas
  sobre el concepto. Una familia puede añadir los suyos (`anadirVideo`, solo adultos: se guarda el id de 11
  caracteres sacado del enlace, nunca una URL libre) y ocultar los del catálogo (`ocultarVideo`); los del
  catálogo no se borran (409).
- **Qué ve el hijo.** `listarVideos` le da los de las mecánicas que tiene desbloqueadas, los que un adulto
  le recomienda (`recomendarVideo`) y los de sus tareas, nunca los ocultos, con los recomendados primero.
  El adulto los ve todos, con `oculto` y `propio`.
- **La respuesta correcta no sale del servidor.** Las respuestas van en orden alfabético y `verVideo` dice
  si se ha acertado. El primer acierto da 10 puntos (`VIDEO_ACERTADO`, una vez por vídeo) y con 5 se gana el
  logro `MENTE_CURIOSA`. Un vídeo sin pregunta cuenta como acertado al verlo.
- **Tareas que se entregan solas.** Una tarea puede llevar `videoId`; al acertar, `verVideo` entrega sus
  asignaciones pendientes y el adulto las aprueba como siempre. Entregarla a mano da 409, para que no se
  marque sin verlo.
- **Privacidad.** El servidor solo guarda ids de YouTube; la app los reproduce con `youtube-nocookie.com`.

## Bellotas (V23)

- **La moneda de la app es la bellota.** La ardilla es la protagonista y las huchas son tarros de bellotas,
  así que los textos que ve la familia dicen «bellotas» (mensajes de error, conceptos, retos, avisos). V23 cambia
  el valor por defecto de `familia.nombre_moneda` y los textos ya guardados (logros y preguntas de los
  cuestionarios) con `regexp_replace` y límites de palabra (`\m`, `\M`), para no tocar «monedero». Las columnas
  y la API siguen hablando de monedas (`monedasPorEuro`, precio en monedas): es la unidad de cuenta del diseño
  y cambiarla rompería el contrato sin ganar nada. Los vídeos del catálogo no cambian: allí las monedas y los
  billetes son el dinero de verdad.

## Felicitaciones con motivo y gastos por origen (V24)

- **Cada felicitación puede llevar su motivo** (`felicitacion.motivo`, opcional, 140 caracteres): la app del
  adulto lo rellena cuando felicita desde «Para celebrar» («Has llenado tu hucha «Bici»»), para que el hijo vea
  por qué le felicitan y no solo la frase. Lo escribe el adulto, no el menor, así que sigue sin guardarse texto
  libre del hijo. Desde la ficha del hijo se felicita sin motivo.
- **En las estadísticas ya no hay «sin categoría»:** lo que sale sin categoría (una transferencia a un hermano,
  una donación, un impuesto, un ajuste...) se agrupa por su origen, el tipo de movimiento
  (`gastosPorCategoria[].origen`), y la app le pone nombre e icono. Los totales y el presupuesto no cambian.

## El Clan: muro y megahucha (V25)

- **Muro de la familia** (`mensaje_muro`, `reaccion_muro`, paquete `clan`). Todos los miembros escriben mensajes de
  hasta 140 caracteres y reaccionan con uno de cuatro emojis fijos (`APLAUSO`, `CORAZON`, `RISA`, `FUERZA`; uno por
  persona, `PUT`/`DELETE /muro/{mensajeId}/reacciones/{miembroId}`, solo el propio: otro id es 404). Además hay avisos
  automáticos: `LOGRO` lo escribe un disparador al insertar en `logro_miembro`, y `APORTACION` y `MEGAHUCHA_LLENA`
  los escribe `ServicioMegahucha`. Se listan los de los últimos 90 días (máximo 100), ordenados por id: el
  disparador usa la hora de la transacción y la app la del reloj, y por hora el logro saldría detrás.
- **Privacidad del menor.** Es el único texto libre que escribe un hijo, y se decidió así a propósito: no sale de
  la familia (`ComprobadorFamilia`, 404 a otra familia), un adulto puede borrar cualquier mensaje y el autor solo
  los suyos (403 a un hermano), se borra solo a los 90 días (tarea a las 3:50) y con la baja del miembro desaparece
  todo lo que escribió (`ON DELETE CASCADE` y el oyente de la baja). No se guardan fotos ni enlaces.
- **Megahucha** (`megahucha`, una por familia, y una cuenta `MEGAHUCHA` sin titular que no sale en `/cuentas`).
  Un adulto la crea o la cambia (`PUT /megahucha`; la meta nueva tiene que superar lo que ya hay). Cada hijo aporta
  desde su monedero (`POST /megahucha/aportaciones`, movimiento `APORTACION_COMUN`, con `Idempotency-Key`; sin
  saldo, 409 `SALDO_INSUFICIENTE`). Al llegar a la meta se guarda `llena_en`, se avisa en el muro y todos los que
  aportaron ganan el logro `EN_EQUIPO`; llena ya no admite más (409). Un adulto la usa (`POST /megahucha/usos`,
  movimiento `USO_COMUN` al banco): se cierra y se puede empezar otra. Educa en el ahorro con un objetivo compartido:
  cada uno pone lo que puede y entre todos se llega antes.

## Repaso de los vídeos y más plantillas (V26)

- **Catálogo de Aprende revisado** tras probar la app con una familia: fuentes serias, en castellano de España y
  que expliquen bien el concepto. Se retiran 24 vídeos (canales latinoamericanos o poco fiables, entre ellos el del
  experimento de la golosina) y entran 23 de Finanzas para todos (Banco de España y CNMV), Happy Learning, Smile and
  Learn, Economipedia, Ecoduca, Finanzas para Mortales (Banco Santander), la OCU y RTVE, comprobados con el oEmbed de
  YouTube (públicos e incrustables). Ahora todas las mecánicas tienen al menos un vídeo.
- **Retirar no es borrar** (`video.retirado_en`): lo que ya se vio y acertó, la experiencia ganada y el logro
  «Mente curiosa» se conservan. `listarVideos` deja de enseñar los retirados, salvo los de una tarea de verlos que
  siga abierta en la familia, para que se pueda cumplir.
- **Más tareas y premios ya hechos:** 13 tareas nuevas (estudio, ropa, mascotas…) y 10 premios (planes en familia,
  un libro, «10 € en mano»…), que la app enseña por grupos al pulsar «Nueva tarea» o «Nuevo premio».

## Experiencia y logros a la vista (V27)

- **Las tareas dan 10 puntos de nivel** en vez de 5 (siguen contando solo 3 al día). La curva de niveles no cambia.
- **Las lecciones de Ardi dan 15 puntos** la primera vez: `PUT .../miembros/{id}/lecciones/{mecanica}`
  (`completarLeccion`, solo el propio hijo y solo de mecánicas abiertas). Va en `evento_experiencia` con el motivo
  `LECCION_<mecánica>`, cuya clave única impide darlos dos veces.
- **Premio por logro:** `familia.bellotas_por_logro` (0 = solo experiencia). Si los padres lo activan, cada logro
  paga esas bellotas desde el banco de la familia, como una tarea (movimiento `RECOMPENSA_LOGRO`, banco → monedero):
  el logro no crea bellotas de la nada.
- **Cada logro dice lo que da y por dónde va:** `LogroConseguido` trae `puntos`, `bellotas` y, en los que se
  consiguen poco a poco (10 semanas ahorrando, 4 en presupuesto, 10 de interés), `progreso` y `meta`. En los hitos
  de la familia no salen, para no comparar puntos entre hermanos.

## Mis plantillas, bellotas respaldadas y caja de impuestos (V28)

- **Mis plantillas.** `/familias/{id}/plantillas-tarea` y `/plantillas-recompensa` (etiqueta Plantillas, solo
  adultos) dan las plantillas del catálogo con lo que la familia les ha cambiado y, detrás, las suyas (`propia`).
  `POST` añade una propia; `PATCH .../{plantillaId}` cambia el nombre o el precio (en una del catálogo, el cambio
  va en `plantilla_ajuste` y solo lo ve esa familia) y `DELETE` la borra si es propia o la esconde si es del
  catálogo. Los premios de dinero real van en euros y sus bellotas salen del tipo de cambio. Las tareas y premios
  ya creados no cambian: copian los datos, no apuntan a la plantilla. Las rutas `/plantillas-tarea` y
  `/plantillas-recompensa` de antes siguen dando el catálogo sin cambios.
- **Bellotas respaldadas.** Un adulto también puede aportar a la megahucha: pone bellotas nuevas desde el banco
  de la familia (movimiento `APORTACION_RESPALDADA`, banco → megahucha), respaldadas por su dinero, que pagará
  cuando se use. En `aportaciones` sale con `respaldada: true`; el logro «En equipo» sigue siendo para los hijos.
- **Caja de impuestos.** El bote común (V19) se llama así en la app y en los mensajes; en el código y la BD
  sigue siendo `bote`, para no tocar las migraciones aplicadas.

## Personalización (RF-42)

- **Recompensas que no son dinero.** V22 crea `adorno` con 27 colores, marcos, títulos y emblemas. Cada uno
  se gana con un nivel (`nivel_minimo`) o con un logro (`logro_codigo`), nunca con las dos cosas. Así subir de
  nivel y conseguir logros tiene premio sin inflar el dinero de la familia.
- **Lo equipado va en el miembro** (`color`, `marco`, `titulo`, `emblema`, uno de cada tipo o ninguno) y sale en
  `Miembro.apariencia`, para que los adultos lo vean en la lista de hijos. JPA no escribe esas columnas: solo
  `ServicioPersonalizacion`, con SQL, como la experiencia.
- **API.** `listarAdornos` da el catálogo con `desbloqueado` y `equipado`; `cambiarApariencia` sustituye todo
  lo equipado (null = ninguno). Un código de otro tipo es 400 y uno aún bloqueado, 409 con lo que falta
  («se gana al llegar al nivel 4»). Lo ve y lo cambia el propio miembro o un adulto de su familia (un niño
  pequeño puede pedir ayuda); un hermano recibe 404.
