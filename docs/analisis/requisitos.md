# Requisitos y trazabilidad

Borrador de la tarea T3 (capítulo 3.3 de la memoria). Los textos de los requisitos son los del
análisis; lo nuevo aquí es la **matriz de
trazabilidad**, que enlaza cada requisito con su caso de uso ([casos-de-uso.md](casos-de-uso.md)), sus
operaciones de la [API](../diseno/api/openapi.yaml) y sus tablas del
[modelo de datos](../diseno/modelo-datos.md). Al implementar se añadirá una columna con las pruebas.

Prioridad MoSCoW e iteración según las historias de usuario del análisis.

## Requisitos funcionales del MVP

| RF | Requisito | Prior. | CU | API | Tablas |
|---|---|---|---|---|---|
| RF-01 | Un adulto puede registrarse con correo y contraseña y crear una familia | Must | CU-01, CU-05 | `POST /familias`, `POST /sesiones` | familia, miembro, cuenta |
| RF-02 | El administrador puede invitar a un segundo adulto con un código | Could | CU-02 | `POST /familias/{familiaId}/invitaciones`, `POST /sesiones` | codigo_acceso |
| RF-03 | Un adulto puede dar de alta a un hijo con nombre, avatar y PIN, sin correo | Must | CU-03 | `POST /familias/{familiaId}/miembros` | miembro, cuenta |
| RF-04 | Un hijo puede entrar con su PIN o vinculando su móvil con un código QR que genera un adulto | Must | CU-04, CU-05 | `POST /familias/{familiaId}/miembros/{miembroId}/codigos-vinculacion`, `POST /sesiones` | codigo_acceso, dispositivo |
| RF-05 | Un adulto puede editar o dar de baja a un miembro de la familia | Must | CU-03 | `PATCH`, `DELETE /familias/{familiaId}/miembros/{miembroId}` | miembro, dispositivo |
| RF-06 | Un adulto puede crear tareas puntuales o periódicas con recompensa, asignadas a uno o varios hijos | Must | CU-07 | `POST /familias/{familiaId}/tareas` | tarea, tarea_hijo |
| RF-07 | Un hijo puede marcar una tarea como hecha | Must | CU-08 | `POST /familias/{familiaId}/asignaciones/{asignacionId}/entregas` | asignacion_tarea |
| RF-08 | Un adulto puede aprobar o rechazar una tarea hecha; al aprobarla se ingresa la recompensa | Must | CU-09 | `POST /familias/{familiaId}/asignaciones/{asignacionId}/revisiones` | asignacion_tarea, movimiento |
| RF-09 | Cada hijo tiene un monedero con su saldo, calculado a partir de sus movimientos | Must | CU-10 | `GET /familias/{familiaId}/cuentas` | cuenta, vista cuenta_cuadre |
| RF-10 | Toda operación genera un movimiento con fecha, tipo, cantidad, concepto y autor, que no se puede modificar ni borrar | Must | CU-10 | `GET /familias/{familiaId}/cuentas/{cuentaId}/movimientos` | movimiento (disparador de inmutabilidad) |
| RF-11 | Un adulto puede configurar una paga periódica por hijo y su reparto entre monedero y ahorro | Should | CU-12, CU-13 | `PUT /familias/{familiaId}/miembros/{miembroId}/paga` | regla_paga, liquidacion |
| RF-12 | Un adulto puede hacer ingresos o retiradas manuales justificadas | Should | CU-11 | `POST /familias/{familiaId}/ajustes`, `PUT /familias/{familiaId}/movimientos/{movimientoId}/correccion` | movimiento |
| RF-13 | Un hijo puede transferir dinero a un hermano | Could | CU-14 | `POST /familias/{familiaId}/transferencias` | movimiento |
| RF-14 | Un adulto puede publicar recompensas con nombre, precio y existencias | Must | CU-15 | `POST /familias/{familiaId}/recompensas` | recompensa, precio_recompensa |
| RF-15 | Un hijo puede comprar una recompensa si tiene saldo; el adulto confirma la entrega | Must | CU-16, CU-17 | `POST /familias/{familiaId}/compras`, `PUT /familias/{familiaId}/compras/{compraId}/entrega` | compra, movimiento |
| RF-16 | Cada gasto se clasifica en una categoría | Must | CU-10, CU-16 | `GET /familias/{familiaId}/categorias` | categoria, movimiento.categoria_id |
| RF-17 | Un adulto puede activar la inflación en la tienda con un porcentaje mensual | Should | CU-22, CU-23 | `PUT /familias/{familiaId}/reglas/inflacion`, `GET /familias/{familiaId}/recompensas/{recompensaId}/precios` | regla_inflacion, precio_recompensa |
| RF-18 | Un hijo puede crear huchas con nombre, meta y fecha opcional, y mover dinero entre el monedero y sus huchas | Must | CU-20 | `POST /familias/{familiaId}/huchas`, `POST /familias/{familiaId}/huchas/{huchaId}/aportaciones`, `POST /familias/{familiaId}/huchas/{huchaId}/retiradas` | cuenta (HUCHA), movimiento |
| RF-19 | Un adulto puede fijar un tipo de interés; el sistema lo liquida periódicamente sobre el saldo de las huchas | Must | CU-22, CU-23 | `PUT /familias/{familiaId}/reglas/interes` | regla_interes, liquidacion |
| RF-20 | Un hijo puede bloquear una hucha hasta su fecha a cambio de un extra | Could | CU-21 | `PUT /familias/{familiaId}/huchas/{huchaId}/bloqueo` | cuenta.bloqueada_hasta, cuenta.bonificacion_prometida, movimiento |
| RF-21 | Un hijo puede definir un presupuesto semanal por categorías; la app avisa al llegar al 80 % y al superarlo | Should | CU-24, CU-25 | `PUT /familias/{familiaId}/miembros/{miembroId}/presupuestos/{semana}` | presupuesto, partida_presupuesto |
| RF-22 | El sistema otorga experiencia por comportamientos financieros y calcula el nivel | Must | CU-26, CU-27 | `GET /familias/{familiaId}/miembros/{miembroId}/progreso`, `GET /familias/{familiaId}/miembros/{miembroId}/eventos-experiencia` | evento_experiencia, miembro |
| RF-23 | El sistema concede logros automáticamente al cumplirse sus condiciones | Must | CU-26, CU-27 | `GET /familias/{familiaId}/miembros/{miembroId}/progreso` | logro, logro_miembro |
| RF-24 | Un adulto puede proponer retos semanales y el hijo aceptarlos | Should | — | `POST /familias/{familiaId}/retos`, `GET /familias/{familiaId}/retos`, `PUT /familias/{familiaId}/retos/{retoId}/aceptacion`, `PUT /familias/{familiaId}/retos/{retoId}/retirada` | reto, movimiento, evento_experiencia |
| RF-25 | Las mecánicas avanzadas se desbloquean al alcanzar ciertos niveles | Must | CU-06, CU-26 | `GET /familias/{familiaId}/miembros/{miembroId}/mecanicas` | mecanica, mecanica_miembro |
| RF-26 | Cada miembro puede ver la evolución de su saldo, sus gastos por categoría y su ahorro en gráficas | Must | CU-28 | `GET /familias/{familiaId}/miembros/{miembroId}/estadisticas` | movimiento |
| RF-27 | Un adulto puede ver un resumen de cada hijo | Must | CU-28 | `GET /familias/{familiaId}/resumen` | cuenta, asignacion_tarea, compra, pago_pendiente |
| RF-28 | La app avisa de tareas pendientes de aprobar, objetivos cumplidos, logros y límites de presupuesto | Could | CU-08, CU-16, CU-25, CU-26 | `PATCH /sesiones/actual` | dispositivo.token_push |
| RF-34 | Las mecánicas se agrupan en etapas que se desbloquean por edad mínima y nivel; los padres pueden adelantarlas o retrasarlas | Must | CU-06 | `PUT /familias/{familiaId}/miembros/{miembroId}/etapa`, `PUT /familias/{familiaId}/miembros/{miembroId}/mecanicas/{codigo}` | etapa, miembro.etapa_fijada |
| RF-35 | Un adulto puede fijar el tipo de cambio entre monedas y euros, e introducir precios en euros que la app convierte | Must | CU-15 | `PATCH /familias/{familiaId}`, `POST /familias/{familiaId}/recompensas` (`precioEuros`) | familia.monedas_por_euro |
| RF-36 | Cuando un hijo canjea monedas por euros o compra una recompensa de dinero real, se crea para los padres un pago pendiente que marcan como pagado | Must | CU-16, CU-18, CU-19 | `POST /familias/{familiaId}/canjes`, `GET /familias/{familiaId}/pagos-pendientes`, `PUT /familias/{familiaId}/pagos-pendientes/{pagoId}/pago` | pago_pendiente |
| RF-37 | La app ofrece plantillas de tareas y de recompensas | Should | CU-07, CU-15 | `GET /plantillas-tarea`, `GET /plantillas-recompensa` | plantilla_tarea, plantilla_recompensa |
| RF-43 | La pestaña de hitos muestra los logros de cada miembro, los comunes y quién falta | Should | CU-27 | `GET /familias/{familiaId}/hitos` | logro_miembro |
| RF-44 | La app permite hacer un cuestionario de conocimientos al empezar y repetirlo después | Must | CU-29 | `GET /cuestionarios/{codigo}`, `POST /familias/{familiaId}/miembros/{miembroId}/intentos-cuestionario` | cuestionario, pregunta, intento_cuestionario |

**Fuera del MVP** (diseñados, se implementan si da tiempo antes del 3 de enero o quedan como trabajo
futuro): RF-29 a RF-33 y RF-45, RF-49 a RF-51 (Aprende), RF-38 y RF-52 (préstamos), RF-39 (oferta y
demanda), RF-40 y RF-53 (Estado familiar), RF-41 (servicios), RF-42 (personalización), RF-46 a RF-48
(clan).

**Hueco detectado:** RF-24 (retos semanales, Should) no tiene todavía ni tablas ni API. Propongo
dejarlo para la iteración 4 y diseñarlo entonces junto a la experiencia, porque un reto es un logro
temporal que el hijo acepta.

## Requisitos implementados después del MVP (diciembre de 2026)

Borrador. Del párrafo «Fuera del MVP», estos se han implementado al final de la iteración 4, junto con
otras mecánicas nuevas que no tenían requisito (marcadas con «—»). Todas dependen de su mecánica
(`x-mecanica` en la API) y tienen su prueba de integración en el backend.

| RF | Mecánica (concepto) | API | Tablas | Migración | Pruebas |
|---|---|---|---|---|---|
| — | Hucha solidaria (donación) | `POST /familias/{familiaId}/huchas/{huchaId}/donaciones`, `GET /familias/{familiaId}/donaciones`, `PUT /familias/{familiaId}/donaciones/{donacionId}/entrega` | cuenta (`causa`), donacion | V12 | `DonacionesTest` |
| — | Lista de deseos con espera (compra impulsiva) | `/familias/{familiaId}/deseos` | deseo | V13 | `DeseosTest` |
| — | Adelanto de paga (deuda) | `/familias/{familiaId}/adelantos` | adelanto_paga | V14 | `AdelantosTest` |
| — | Suscripciones (gasto recurrente) | `/familias/{familiaId}/suscripciones` | suscripcion, recompensa (`suscripcion`), compra (`suscripcion_id`) | V15 | `SuscripcionesTest` |
| RF-41 | Mis servicios (emprendimiento) | `/familias/{familiaId}/servicios`, `/familias/{familiaId}/contratos` | servicio, contrato_servicio | V16 | `ServiciosTest` |
| RF-39 | Oferta y demanda (precio y escasez) | `GET /familias/{familiaId}/recompensas` (`precioBase`, `escasez`) | recompensa (`existencias`) | V17 | `EscasezTest` |
| — | Comparar precios (precio unitario) | `POST /familias/{familiaId}/compras` (`pack`), `GET /familias/{familiaId}/comparaciones/hoy`, `PUT /familias/{familiaId}/comparaciones/{comparacionId}/respuesta` | recompensa (`pack_unidades`, `pack_precio`), compra (`unidades`), comparacion | V18 | `CompararPreciosTest` |
| RF-40, RF-53 | El Estado familiar (impuestos y bienes comunes) | `GET`, `PUT /familias/{familiaId}/bote`, `POST /familias/{familiaId}/bote/gastos` | bote_comun, cuenta (tipo `BOTE`) | V19 | `BoteComunTest` |
| RF-38, RF-52 | Préstamos entre hermanos (crédito y negociación) | `/familias/{familiaId}/prestamos`, `PUT /familias/{familiaId}/prestamos/{prestamoId}/estado` | prestamo | V20 | `PrestamosTest` |
| RF-46, RF-47, RF-48 | El Clan (ahorro con un objetivo común) | `/familias/{familiaId}/muro`, `PUT`/`DELETE /familias/{familiaId}/muro/{mensajeId}/reacciones/{miembroId}`, `GET`, `PUT /familias/{familiaId}/megahucha`, `POST /familias/{familiaId}/megahucha/aportaciones`, `POST /familias/{familiaId}/megahucha/usos` | megahucha, mensaje_muro, reaccion_muro, cuenta (tipo `MEGAHUCHA`) | V25 | `ClanTest` |
| RF-28 | Avisos (notificaciones locales, sin servicios de terceros) | `GET /familias/{familiaId}/avisos` | — (se calculan) | — | `AvisosTest` |

Diferencias con el diseño previsto en el [modelo de datos](../diseno/modelo-datos.md) (sección 5): el
Estado familiar no tiene votaciones (decide el adulto) y su cuenta se llama `BOTE`; los préstamos no
tienen cuotas ni contraofertas (una sola devolución en la fecha, aceptada por el hermano y aprobada
por un adulto); y RF-28 no usa `dispositivo.token_push` ni ningún servicio de notificaciones de
terceros: la app pregunta a `GET /avisos` cada 15 minutos (WorkManager) y enseña notificaciones
locales, así que el servidor no guarda identificadores del móvil.

## Requisitos no funcionales

| RNF | Tipo | Requisito | Cómo se cumple en el diseño |
|---|---|---|---|
| RNF-01 | Seguridad | Autenticación con JWT y contraseñas con hash robusto | JWT de 15 min + token de refresco opaco rotado y guardado con hash; BCrypt para contraseñas y PIN |
| RNF-02 | Seguridad | Autorización por rol | `x-roles` en cada operación de la API; comprobación en Spring Security |
| RNF-03 | Seguridad | Aislamiento entre familias | `familia_id` en todas las tablas de datos; el disparador del libro rechaza movimientos entre familias; un id ajeno responde 404 |
| RNF-04 | Seguridad | HTTPS | Proxy inverso con TLS en el despliegue |
| RNF-05 | Privacidad | Del menor solo nombre, avatar y edad | `miembro` guarda solo `anio_nacimiento`, sin correo ni teléfono (restricción `hijo_sin_correo`) |
| RNF-06 | Privacidad | Consentimiento del adulto y borrado | `consentimiento_en` obligatorio en el alta; baja que anonimiza el miembro |
| RNF-07 | Integridad | Cantidades enteras | `BIGINT` en monedas y céntimos; interés y conversiones redondean hacia abajo |
| RNF-08 | Integridad | Ningún saldo negativo; operaciones transaccionales | Restricción `saldo_no_negativo` y bloqueo de filas en el disparador (probado con dos compras simultáneas) |
| RNF-09 | Trazabilidad | Historial de solo inserción | Disparador que impide `UPDATE` y `DELETE` en `movimiento` y `evento_experiencia`; correcciones enlazadas |
| RNF-10 | Usabilidad | Modo hijo con acciones en tres pasos como máximo | Diseño de pantallas (T4) |
| RNF-11 | Usabilidad | SUS ≥ 68 | Prueba con familias (T10) |
| RNF-12 | Rendimiento | Respuesta < 1 s | Saldo cacheado en `cuenta` e índices por cuenta y fecha |
| RNF-13 | Compatibilidad | Android 8.0 (API 26) | Decisión técnica de la app |
| RNF-14 | Mantenibilidad | Pruebas automáticas e integración continua | Pruebas del libro en SQL ([`prueba-libro.sql`](../diseno/pruebas/prueba-libro.sql)); Testcontainers y GitHub Actions en el backend |
| RNF-15 | Portabilidad | Despliegue con Docker | Docker Compose con backend y PostgreSQL |
