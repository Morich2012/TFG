# Operaciones de la API

Generado de `docs/diseno/api/openapi.yaml` con `tabla_operaciones.py`: **79 operaciones**. Roles: Adm = adulto administrador, Ad = adulto, H = hijo; «público» = sin sesión. Mecánica = la que tiene que tener desbloqueada el hijo (`x-mecanica`).

## Acceso (5)

| Método | Ruta | operationId | Qué hace | Roles | Mecánica |
|---|---|---|---|---|---|
| POST | `/familias` | `registrarFamilia` | Registra un adulto y crea su familia (RF-01) | público |  |
| POST | `/sesiones` | `crearSesion` | Inicia o renueva una sesión (RF-01, RF-02, RF-04) | público |  |
| GET | `/sesiones/actual` | `obtenerSesionActual` | Quién soy: miembro y familia del token | Adm, Ad, H |  |
| PATCH | `/sesiones/actual` | `editarSesionActual` | Guarda el token de Firebase Cloud Messaging del dispositivo (RF-28) | Adm, Ad, H |  |
| DELETE | `/sesiones/actual` | `cerrarSesion` | Cierra la sesión del dispositivo actual y revoca su token de refresco | Adm, Ad, H |  |

## Familia (13)

| Método | Ruta | operationId | Qué hace | Roles | Mecánica |
|---|---|---|---|---|---|
| GET | `/f/{f}` | `obtenerFamilia` | Datos de la familia | Adm, Ad, H |  |
| PATCH | `/f/{f}` | `editarFamilia` | Cambia el nombre, la moneda, el tipo de cambio (RF-35) o el premio de las huchas bloqueadas (RF-20) | Adm, Ad |  |
| DELETE | `/f/{f}` | `borrarFamilia` | Borra la familia y todos sus datos (RGPD art. 17, derecho de supresión) | Adm |  |
| GET | `/f/{f}/miembros` | `listarMiembros` | Miembros de la familia (nombre, avatar, rol, nivel y etapa) | Adm, Ad, H |  |
| POST | `/f/{f}/miembros` | `altaHijo` | Da de alta a un hijo sin correo (RF-03) | Adm, Ad |  |
| GET | `/f/{f}/miembros/{miembroId}` | `obtenerMiembro` | Un miembro de la familia | Adm, Ad, H |  |
| PATCH | `/f/{f}/miembros/{miembroId}` | `editarMiembro` | Edita nombre, avatar, año de nacimiento o PIN de un miembro (RF-05) | Adm, Ad |  |
| DELETE | `/f/{f}/miembros/{miembroId}` | `bajaMiembro` | Da de baja a un miembro y borra sus datos personales (RF-05, RNF-06) | Adm |  |
| POST | `/f/{f}/miembros/{miembroId}/codigos-vinculacion` | `generarCodigoVinculacion` | Genera el código QR para vincular el dispositivo de un hijo (RF-04) | Adm, Ad |  |
| GET | `/f/{f}/miembros/{miembroId}/dispositivos` | `listarDispositivos` | Dispositivos vinculados de un miembro | Adm, Ad |  |
| DELETE | `/f/{f}/miembros/{miembroId}/dispositivos/{dispositivoId}` | `revocarDispositivo` | Desvincula un dispositivo (por ejemplo, un móvil perdido) | Adm, Ad |  |
| POST | `/f/{f}/invitaciones` | `invitarAdulto` | Genera un código para invitar a un segundo adulto (RF-02) | Adm |  |
| GET | `/f/{f}/resumen` | `resumenFamilia` | Resumen de cada hijo para la pantalla de inicio del adulto (RF-27) | Adm, Ad |  |

## Progreso (6)

| Método | Ruta | operationId | Qué hace | Roles | Mecánica |
|---|---|---|---|---|---|
| GET | `/f/{f}/miembros/{miembroId}/progreso` | `obtenerProgreso` | Nivel, experiencia, etapa y logros de un miembro (RF-22, RF-23) | Adm, Ad, H |  |
| GET | `/f/{f}/miembros/{miembroId}/eventos-experiencia` | `historialExperiencia` | De dónde sale cada punto de experiencia | Adm, Ad, H |  |
| GET | `/f/{f}/miembros/{miembroId}/mecanicas` | `listarMecanicas` | Mecánicas con su estado para un miembro (RF-25, RF-34) | Adm, Ad, H |  |
| PUT | `/f/{f}/miembros/{miembroId}/mecanicas/{codigo}` | `ajustarMecanica` | Los padres adelantan o desactivan una mecánica para un hijo (RF-34) | Adm, Ad |  |
| PUT | `/f/{f}/miembros/{miembroId}/etapa` | `fijarEtapa` | Fija la etapa de un hijo a mano o la devuelve a automática (RF-34) | Adm, Ad |  |
| GET | `/f/{f}/hitos` | `hitosFamilia` | Qué logros tiene cada miembro y quién falta (RF-43) | Adm, Ad, H |  |

## Cuentas (6)

| Método | Ruta | operationId | Qué hace | Roles | Mecánica |
|---|---|---|---|---|---|
| GET | `/f/{f}/cuentas` | `listarCuentas` | Cuentas visibles con su saldo (RF-09) | Adm, Ad, H |  |
| GET | `/f/{f}/cuentas/{cuentaId}` | `obtenerCuenta` | Una cuenta con su saldo | Adm, Ad, H |  |
| GET | `/f/{f}/cuentas/{cuentaId}/movimientos` | `listarMovimientos` | Historial de una cuenta, del más reciente al más antiguo (RF-10, RF-16) | Adm, Ad, H |  |
| POST | `/f/{f}/transferencias` | `transferir` | Un hijo envía monedas a un hermano con un concepto (RF-13) | H | TRANSFERENCIAS |
| POST | `/f/{f}/ajustes` | `ajusteManual` | Ingreso o retirada manual justificada en el monedero de un hijo (RF-12) | Adm, Ad |  |
| PUT | `/f/{f}/movimientos/{movimientoId}/correccion` | `corregirMovimiento` | Anula un movimiento con otro contrario enlazado (RNF-09) | Adm, Ad |  |

## Huchas (6)

| Método | Ruta | operationId | Qué hace | Roles | Mecánica |
|---|---|---|---|---|---|
| POST | `/f/{f}/huchas` | `crearHucha` | Crea una hucha con nombre, meta y fecha opcional (RF-18) | H | HUCHA_META |
| PATCH | `/f/{f}/huchas/{huchaId}` | `editarHucha` | Cambia nombre, meta, fecha o icono | H |  |
| DELETE | `/f/{f}/huchas/{huchaId}` | `cerrarHucha` | Cierra la hucha y devuelve su saldo al monedero | H |  |
| POST | `/f/{f}/huchas/{huchaId}/aportaciones` | `aportarHucha` | Mueve monedas del monedero a la hucha (RF-18) | H |  |
| POST | `/f/{f}/huchas/{huchaId}/retiradas` | `retirarHucha` | Mueve monedas de la hucha al monedero | H |  |
| PUT | `/f/{f}/huchas/{huchaId}/bloqueo` | `bloquearHucha` | Bloquea la hucha hasta una fecha a cambio de una bonificación (RF-20) | H | HUCHA_BLOQUEADA |

## Reglas (7)

| Método | Ruta | operationId | Qué hace | Roles | Mecánica |
|---|---|---|---|---|---|
| GET | `/f/{f}/miembros/{miembroId}/paga` | `obtenerPaga` | Paga configurada de un hijo (RF-11) | Adm, Ad, H |  |
| PUT | `/f/{f}/miembros/{miembroId}/paga` | `configurarPaga` | Crea o cambia la paga periódica y su reparto (RF-11) | Adm, Ad |  |
| DELETE | `/f/{f}/miembros/{miembroId}/paga` | `quitarPaga` | Deja de ingresar la paga | Adm, Ad |  |
| GET | `/f/{f}/reglas/interes` | `obtenerInteres` | Regla de interés de la familia | Adm, Ad, H |  |
| PUT | `/f/{f}/reglas/interes` | `configurarInteres` | Tipo, modalidad y periodicidad del interés de las huchas (RF-19) | Adm, Ad |  |
| GET | `/f/{f}/reglas/inflacion` | `obtenerInflacion` | Regla de inflación de la tienda | Adm, Ad, H |  |
| PUT | `/f/{f}/reglas/inflacion` | `configurarInflacion` | Activa la inflación mensual de los precios de la tienda (RF-17) | Adm, Ad |  |

## Tareas (8)

| Método | Ruta | operationId | Qué hace | Roles | Mecánica |
|---|---|---|---|---|---|
| GET | `/plantillas-tarea` | `plantillasTareas` | Plantillas de tareas habituales (RF-37) | Adm, Ad |  |
| GET | `/f/{f}/tareas` | `listarTareas` | Definiciones de tareas de la familia | Adm, Ad |  |
| POST | `/f/{f}/tareas` | `crearTarea` | Crea una tarea puntual o periódica con recompensa (RF-06) | Adm, Ad |  |
| PATCH | `/f/{f}/tareas/{tareaId}` | `editarTarea` | Edita una tarea; los cambios afectan a las asignaciones futuras | Adm, Ad |  |
| DELETE | `/f/{f}/tareas/{tareaId}` | `archivarTarea` | Archiva la tarea (no se borra porque hay asignaciones cobradas) | Adm, Ad |  |
| GET | `/f/{f}/asignaciones` | `listarAsignaciones` | Tareas que tiene que hacer cada hijo en una fecha, o las pendientes de revisar | Adm, Ad, H |  |
| POST | `/f/{f}/asignaciones/{asignacionId}/entregas` | `marcarHecha` | El hijo entrega su tarea como hecha (RF-07) | H |  |
| POST | `/f/{f}/asignaciones/{asignacionId}/revisiones` | `revisarTarea` | Un adulto aprueba o rechaza una tarea hecha (RF-08) | Adm, Ad |  |

## Tienda (14)

| Método | Ruta | operationId | Qué hace | Roles | Mecánica |
|---|---|---|---|---|---|
| GET | `/f/{f}/categorias` | `listarCategorias` | Categorías de gasto (RF-16) | Adm, Ad, H |  |
| GET | `/plantillas-recompensa` | `plantillasRecompensas` | Plantillas de recompensas habituales (RF-37) | Adm, Ad |  |
| GET | `/f/{f}/recompensas` | `listarRecompensas` | Catálogo de la tienda familiar | Adm, Ad, H |  |
| POST | `/f/{f}/recompensas` | `crearRecompensa` | Publica una recompensa con precio en monedas o en euros (RF-14, RF-35) | Adm, Ad |  |
| PATCH | `/f/{f}/recompensas/{recompensaId}` | `editarRecompensa` | Edita una recompensa (queda en el historial de precios) | Adm, Ad |  |
| DELETE | `/f/{f}/recompensas/{recompensaId}` | `archivarRecompensa` | Retira la recompensa de la tienda | Adm, Ad |  |
| GET | `/f/{f}/recompensas/{recompensaId}/precios` | `historialPrecios` | Evolución del precio de una recompensa (inflación, RF-17) | Adm, Ad, H |  |
| GET | `/f/{f}/compras` | `listarCompras` | Compras de la familia o del hijo que pregunta | Adm, Ad, H |  |
| POST | `/f/{f}/compras` | `comprarRecompensa` | Un hijo compra una recompensa si le llega el saldo (RF-15) | H | TIENDA |
| PUT | `/f/{f}/compras/{compraId}/entrega` | `entregarCompra` | El adulto confirma que ha entregado la recompensa (RF-15) | Adm, Ad |  |
| PUT | `/f/{f}/compras/{compraId}/cancelacion` | `cancelarCompra` | Cancela una compra no entregada y devuelve las monedas | Adm, Ad |  |
| POST | `/f/{f}/canjes` | `canjearEuros` | Un hijo canjea monedas por euros (RF-36) | H | TIENDA |
| GET | `/f/{f}/pagos-pendientes` | `listarPagosPendientes` | Dinero real que los padres deben a cada hijo (RF-36) | Adm, Ad, H |  |
| PUT | `/f/{f}/pagos-pendientes/{pagoId}/pago` | `marcarPagado` | El adulto marca que ha dado el dinero en mano | Adm, Ad |  |

## Presupuesto (2)

| Método | Ruta | operationId | Qué hace | Roles | Mecánica |
|---|---|---|---|---|---|
| GET | `/f/{f}/miembros/{miembroId}/presupuestos/{semana}` | `obtenerPresupuesto` | Presupuesto de una semana con lo gastado en cada partida (RF-21) | Adm, Ad, H |  |
| PUT | `/f/{f}/miembros/{miembroId}/presupuestos/{semana}` | `definirPresupuesto` | El hijo reparte su gasto previsto por categorías (RF-21) | H | PRESUPUESTO |

## Retos (5)

| Método | Ruta | operationId | Qué hace | Roles | Mecánica |
|---|---|---|---|---|---|
| GET | `/f/{f}/retos` | `listarRetos` | Retos de la familia o del hijo que pregunta, de la semana más reciente a la más antigua | Adm, Ad, H |  |
| POST | `/f/{f}/retos` | `proponerReto` | Un adulto propone un reto semanal a un hijo (RF-24) | Adm, Ad |  |
| GET | `/f/{f}/retos/{retoId}` | `obtenerReto` | Un reto con su progreso | Adm, Ad, H |  |
| PUT | `/f/{f}/retos/{retoId}/aceptacion` | `aceptarReto` | El hijo acepta un reto suyo antes de que acabe su semana | H |  |
| PUT | `/f/{f}/retos/{retoId}/retirada` | `retirarReto` | El adulto retira un reto que el hijo aún no ha aceptado | Adm, Ad |  |

## Felicitaciones (3)

| Método | Ruta | operationId | Qué hace | Roles | Mecánica |
|---|---|---|---|---|---|
| GET | `/f/{f}/miembros/{miembroId}/felicitaciones` | `listarFelicitaciones` | Felicitaciones de un hijo del último año, de la más nueva a la más antigua | Adm, Ad, H |  |
| POST | `/f/{f}/miembros/{miembroId}/felicitaciones` | `felicitar` | Un adulto manda una felicitación corta a un hijo | Adm, Ad |  |
| PUT | `/f/{f}/felicitaciones/{felicitacionId}/lectura` | `leerFelicitacion` | El hijo marca como leída una felicitación suya | H |  |

## Estadísticas (1)

| Método | Ruta | operationId | Qué hace | Roles | Mecánica |
|---|---|---|---|---|---|
| GET | `/f/{f}/miembros/{miembroId}/estadisticas` | `estadisticasMiembro` | Datos para las gráficas de saldo, gastos, ahorro e interés (RF-26) | Adm, Ad, H |  |

## Cuestionarios (3)

| Método | Ruta | operationId | Qué hace | Roles | Mecánica |
|---|---|---|---|---|---|
| GET | `/cuestionarios/{codigo}` | `obtenerCuestionario` | Preguntas del cuestionario de conocimientos, sin las respuestas correctas (RF-44) | Adm, Ad, H |  |
| POST | `/f/{f}/miembros/{miembroId}/intentos-cuestionario` | `responderCuestionario` | Envía las respuestas del cuestionario inicial o final (RF-44) | Adm, Ad, H |  |
| GET | `/f/{f}/resultados-cuestionarios` | `resultadosCuestionarios` | Resultado inicial y final de cada miembro, por área PISA (evaluación) | Adm, Ad, H |  |

Las rutas `/f/{f}` son `/api/v1/familias/{familiaId}`.
