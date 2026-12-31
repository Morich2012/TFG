# Modelo de datos

Borrador de la tarea T4 (capítulo 4.2 de la memoria). Concreta la sección 3 del
diseño: las tablas del núcleo y de los módulos del
MVP con sus columnas, restricciones y datos iniciales. El esquema completo está en
[`esquema.sql`](esquema.sql) y se ha probado sobre PostgreSQL 16 con
[`pruebas/prueba-libro.sql`](pruebas/prueba-libro.sql).

## 1. Diagrama entidad-relación

```mermaid
erDiagram
    FAMILIA ||--o{ MIEMBRO : tiene
    FAMILIA ||--|{ CUENTA : "tiene (1 BANCO)"
    MIEMBRO ||--o{ CUENTA : "es titular (1 MONEDERO, n HUCHAS)"
    MIEMBRO ||--o{ DISPOSITIVO : vincula
    FAMILIA ||--o{ CODIGO_ACCESO : genera
    CUENTA ||--o{ MOVIMIENTO : "origen"
    CUENTA ||--o{ MOVIMIENTO : "destino"
    MOVIMIENTO o|--o| MOVIMIENTO : corrige
    CATEGORIA |o--o{ MOVIMIENTO : clasifica

    FAMILIA ||--o{ TAREA : define
    TAREA ||--|{ TAREA_HIJO : "asignada a"
    TAREA ||--o{ ASIGNACION_TAREA : "se repite en"
    MIEMBRO ||--o{ ASIGNACION_TAREA : hace
    ASIGNACION_TAREA |o--o| MOVIMIENTO : "se paga con"
    ASIGNACION_TAREA ||--o{ REVISION_TAREA : "se revisa en"

    FAMILIA ||--o{ RECOMPENSA : ofrece
    CATEGORIA ||--o{ RECOMPENSA : clasifica
    RECOMPENSA ||--|{ PRECIO_RECOMPENSA : "historial"
    RECOMPENSA ||--o{ COMPRA : "se compra en"
    MIEMBRO ||--o{ COMPRA : hace
    COMPRA ||--|| MOVIMIENTO : "se paga con"
    COMPRA |o--o| PAGO_PENDIENTE : genera
    MIEMBRO ||--o{ PAGO_PENDIENTE : "se le debe"

    MIEMBRO ||--o| REGLA_PAGA : recibe
    FAMILIA ||--o| REGLA_INTERES : fija
    FAMILIA ||--o| REGLA_INFLACION : fija
    FAMILIA ||--o{ LIQUIDACION : registra

    MIEMBRO ||--o{ PRESUPUESTO : planifica
    PRESUPUESTO ||--|{ PARTIDA_PRESUPUESTO : reparte
    CATEGORIA ||--o{ PARTIDA_PRESUPUESTO : limita

    ETAPA ||--|{ MECANICA : agrupa
    MIEMBRO ||--o{ MECANICA_MIEMBRO : "ajuste de padres"
    MECANICA ||--o{ MECANICA_MIEMBRO : ""
    MIEMBRO ||--o{ EVENTO_EXPERIENCIA : gana
    MIEMBRO ||--o{ LOGRO_MIEMBRO : consigue
    LOGRO ||--o{ LOGRO_MIEMBRO : ""

    CUESTIONARIO ||--|{ PREGUNTA : contiene
    CUESTIONARIO ||--o{ INTENTO_CUESTIONARIO : ""
    MIEMBRO ||--o{ INTENTO_CUESTIONARIO : responde
    INTENTO_CUESTIONARIO ||--|{ RESPUESTA_CUESTIONARIO : ""

    CUENTA {
        bigint id PK
        bigint familia_id FK
        varchar tipo "BANCO | MONEDERO | HUCHA"
        bigint titular_id FK "NULL si BANCO"
        bigint saldo "cacheado, >= 0 salvo BANCO"
        bigint meta "solo hucha"
        date bloqueada_hasta "solo hucha"
    }
    MOVIMIENTO {
        bigint id PK
        bigint cuenta_origen_id FK
        bigint cuenta_destino_id FK
        bigint cantidad "> 0"
        varchar tipo "PAGA, COMPRA, INTERES..."
        bigint categoria_id FK
        varchar concepto
        bigint autor_id FK "NULL = sistema"
        varchar origen_tipo "tarea, compra..."
        bigint origen_id
        bigint corrige_a_id FK
        varchar clave_idempotencia
        timestamptz creado_en
    }
    MIEMBRO {
        bigint id PK
        bigint familia_id FK
        varchar rol "ADULTO_ADMIN | ADULTO | HIJO"
        varchar nombre
        varchar email "solo adultos"
        smallint anio_nacimiento "solo hijos"
        int experiencia
        smallint nivel
        smallint etapa_fijada "NULL = automática"
    }
```

## 2. El libro contable: cuenta y movimiento

Es la pieza central y la que sustituye a la blockchain de la propuesta original.

- **Partida doble.** Todo cambio de dinero es un movimiento de una cantidad positiva entre dos
  cuentas de la misma familia. Así el dinero nunca aparece ni desaparece sin rastro.
- **La cuenta BANCO** de cada familia emite el dinero nuevo (recompensas, paga, intereses) y recibe
  el gastado (compras, canjes). Es la única que puede quedar en negativo: su saldo, cambiado de
  signo, es el total de monedas en circulación en la familia, y la suma de todas las cuentas de una
  familia es siempre 0. Esto da una comprobación de integridad gratis.
- **Solo inserción (RNF-09).** Un disparador rechaza cualquier `UPDATE` o `DELETE` sobre
  `movimiento`. Un error se corrige con un movimiento `CORRECCION` enlazado al original.
- **Saldo cacheado y consistente.** Otro disparador actualiza los dos saldos al insertar el
  movimiento, en la misma transacción. El saldo de `cuenta` es un dato derivado del libro y la vista
  `cuenta_cuadre` comprueba que coinciden.
- **Sin saldos negativos (RNF-08)** sin código de bloqueo en Java: el `UPDATE` del disparador bloquea
  las filas de las cuentas (en orden de id, para evitar interbloqueos) y la restricción
  `saldo_no_negativo` rechaza el movimiento que dejaría una cuenta en negativo. Se ha probado
  lanzando dos compras de 20 monedas a la vez sobre un monedero de 30: una se confirma y la otra
  falla, y el libro sigue cuadrando.
- **Idempotencia.** `clave_idempotencia` es única por familia. Si el móvil pierde la respuesta y
  repite la compra con la misma cabecera `Idempotency-Key`, no se cobra dos veces.
- **Saldo protegido (V2).** Un disparador rechaza cualquier `UPDATE` del saldo que no venga del
  disparador de movimientos, así que el saldo no se puede cambiar a mano ni desde otro código.
- **Sentido de cada tipo (V2).** El disparador comprueba que cada tipo va entre los tipos de cuenta
  que le tocan: `PAGA` y `RECOMPENSA_TAREA` salen del banco, `COMPRA` vuelve al banco, `AHORRO` va
  del monedero a una hucha del mismo titular, etc.
- **Correcciones completas (V2).** Una `CORRECCION` anula el original entero: misma cantidad, cuentas
  al revés y una sola vez (`corrige_a_id` es único), como dice la API.
- **Supresión de una familia (V2, V3).** `borrar_familia(id)` es la única forma de borrar movimientos:
  marca la transacción con el id de la familia y el disparador de solo inserción deja borrar los de esa
  familia y solo los de esa (RGPD art. 17). Las FK de autoría de las tablas nuevas (`creada_por`,
  `revisada_por`...) son diferibles para que la cascada no falle con filas a dos niveles de `familia`.
- **Sin mezclar familias (V2).** Las FK a un miembro, una tarea, una recompensa o una compra de la
  familia son compuestas, `(familia_id, x_id)`, así que la base de datos rechaza un hijo de otra
  familia aunque el código falle.

> **Decisión de diseño que conviene revisar.** El diseño del 25 de octubre decía que el servicio de
> Java actualiza el saldo. Aquí lo hace la base de datos con disparadores, porque así las reglas del
> dinero se cumplen aunque haya un fallo en el código, y se pueden demostrar con una prueba SQL.
> El coste es que esa lógica está en PL/pgSQL y no en Java. Para un TFG en el que la integridad del
> libro es el argumento principal frente a la blockchain, creo que compensa. En JPA, la columna
> `saldo` se marca como de solo lectura (`insertable = false, updatable = false`) y se refresca tras
> cada movimiento.

## 3. Tablas por módulo

| Módulo | Tablas | Notas |
|---|---|---|
| Familia y acceso | `familia`, `miembro`, `dispositivo`, `codigo_acceso` | Un solo administrador por familia (índice único parcial). El hijo no tiene correo ni contraseña (restricción `hijo_sin_correo`). Los tokens de refresco y los códigos QR se guardan con hash |
| Etapas y mecánicas | `etapa`, `mecanica`, `mecanica_miembro` | Catálogo cargado por migración con las 20 mecánicas de las etapas 1 a 3; `implementada` indica cuáles entran en el MVP |
| Libro contable | `cuenta`, `movimiento`, `categoria` | Ver apartado 2 |
| Reglas automáticas | `regla_paga`, `regla_interes`, `regla_inflacion`, `liquidacion` | `liquidacion` tiene una clave única por tipo, referencia y periodo para que la paga o el interés no se paguen dos veces si el servidor se reinicia |
| Tareas | `plantilla_tarea`, `tarea`, `tarea_hijo`, `asignacion_tarea`, `revision_tarea` | Una asignación por hijo y día, con la recompensa pactada copiada. Una asignación APROBADA siempre tiene su movimiento (restricción). `revision_tarea` guarda cada revisión, también las rechazadas. Columna `version` para el bloqueo optimista |
| Tienda | `plantilla_recompensa`, `recompensa`, `precio_recompensa`, `compra`, `pago_pendiente` | Los euros se guardan en céntimos. `precio_recompensa` guarda el historial para la inflación y las gráficas |
| Presupuesto | `presupuesto`, `partida_presupuesto` | La semana se identifica por su lunes (restricción). Las marcas de aviso evitan repetir el del 80 % y el del 100 % |
| Progreso | `evento_experiencia`, `logro`, `logro_miembro` | `evento_experiencia` también es de solo inserción y tiene clave única por origen: la misma tarea no da experiencia dos veces |
| Evaluación | `cuestionario`, `pregunta`, `intento_cuestionario`, `respuesta_cuestionario` | Un intento INICIAL y uno FINAL por persona y cuestionario, para medir la mejora (objetivo 6) |
| Felicitaciones (V11) | `felicitacion` | Mensaje de un adulto a un hijo (como mucho 140 caracteres, sin texto del menor), con la fecha en que lo leyó. Se borra al año, con la baja del hijo y con la familia |
| Retos (V6) | `reto` | Un reto por hijo y semana con tipo cerrado, objetivo y categoría según el tipo (restricciones `reto_con_objetivo` y `reto_con_categoria`). Un reto SUPERADO siempre tiene su movimiento `RECOMPENSA_RETO` |

## 4. Reglas de cálculo

| Regla | Definición |
|---|---|
| Etapa | La mayor etapa cuya edad mínima cumple el hijo (por año de nacimiento) **y** cuyo nivel mínimo ha alcanzado, salvo que los padres la fijen (`etapa_fijada`). Sin año de nacimiento, etapa 1 |
| Mecánica desbloqueada | Su etapa ≤ etapa del hijo y su nivel mínimo ≤ nivel del hijo, salvo ajuste de los padres (`ACTIVADA` o `DESACTIVADA`) y siempre que esté implementada |
| Nivel | A partir de la experiencia con una curva creciente, por ejemplo XP necesaria para el nivel n = 50·(n−1)·n/2. Se fija en el backend y se puede recalcular desde `evento_experiencia` |
| Interés simple | `floor(base × tipo_pb / 10000)`, donde base = saldo mínimo del periodo − intereses ya recibidos |
| Interés compuesto | `floor(saldo mínimo del periodo × tipo_pb / 10000)` |
| Saldo mínimo del periodo | El menor saldo que ha tenido la hucha entre el inicio y el fin del periodo (V4): solo gana interés el dinero que ha estado ahorrado todo el periodo. Solo se liquidan periodos que empiezan después de `regla_interes.activa_desde` |
| Inflación | Cada mes, precio nuevo = `ceil(precio × (10000 + tipo_mensual_pb) / 10000)`, guardado en `precio_recompensa` |
| Conversión a euros | céntimos = monedas × 100 / monedas_por_euro; solo se aceptan cantidades que den céntimos exactos |

### 4.1 Cambios de la iteración 4 (V6 a V11)

Al implementar las reglas anteriores se han concretado estas, que mandan sobre la tabla:

| Regla | Definición en V6 |
|---|---|
| Mecánica desbloqueada | Desbloqueada si su etapa es **menor** que la del hijo, o si es **igual** y el hijo tiene su nivel mínimo. Con la etapa automática equivale a la regla anterior; la diferencia es que, si los padres fijan la etapa, se abren todas las mecánicas de las etapas anteriores y las de la suya van por nivel. El ajuste `ACTIVADA`/`DESACTIVADA` sigue mandando sobre todo |
| Nivel | XP total para llegar al nivel n = 50·n·(n−1): 100 para el nivel 2, 1.000 para el 5 y 4.500 para el 10 (`CurvaNiveles`) |
| Interés y mecánicas | Solo cobra interés el hijo con `INTERES_SIMPLE` o `INTERES_COMPUESTO` (según la modalidad) desbloqueada; si no, el periodo se cierra sin pago y no se recupera después |
| Inflación | Se guarda el precio teórico con decimales (`recompensa.precio_exacto`) y cada mes se multiplica por (10000 + tipo_mensual_pb) / 10000; el precio que se cobra es su redondeo. Así las subidas pequeñas se acumulan en vez de perderse o de inflarse con cada redondeo hacia arriba |
| Hucha bloqueada | Premio = `floor(saldo × familia.bloqueo_pb_semanal × semanas completas / 10000)`, calculado **al bloquear** con el saldo de ese momento y guardado en `cuenta.bonificacion_prometida` (V10), para que no baste con bloquear la hucha vacía y llenarla el último día. Se paga al llegar la fecha (`BONIFICACION_BLOQUEO`, liquidación `DESBLOQUEO_HUCHA`) y se pierde si se saca algo antes. La V10 pone el premio por defecto en 100 pb (1 % semanal), porque hasta ahora no había forma de cambiarlo y valía 0 |
| Paga, inflación | Como el interés, llevan `activa_desde`: solo se aplican los periodos posteriores, y la paga recupera las atrasadas (hasta 52) |
| Presupuesto | Gasto de una partida = compras de su categoría en la semana (lunes a domingo, zona de la familia), menos devoluciones y anulando correcciones; lo que sale sin categoría no cuenta. Gastar en una categoría sin partida incumple el presupuesto. Empezada la semana, los límites solo bajan. La V8 añade `presupuesto.creado_en`: la semana cumplida solo da experiencia si el presupuesto se hizo antes del primer gasto. `aviso_80_en` y `aviso_100_en` se dejan para las notificaciones (RF-28): la app avisa antes de comprar |
| Retos | Se comprueban al cerrar la semana con el libro: ahorro = metido en huchas menos sacado; tareas = aprobadas con su pago en la semana; tasa de ahorro = (ingresos − gastos) / ingresos, y sin ingresos no se supera; saldo mínimo = el menor saldo del monedero desde el lunes, contando el que tenía al empezar; gastar menos = gasto con categoría menor que el de la semana anterior. La V9 añade el índice único `reto_uno_por_semana` (hijo y semana, sin contar los retirados ni los caducados) |
| Datos existentes | La V6 deja activadas a mano las mecánicas que cada hijo ya usaba (huchas, interés, bloqueo), para no quitarle nada al actualizar |

## 5. Lo que se añadirá después

Cada módulo posterior trae su migración sin tocar las tablas anteriores, salvo ampliar los `CHECK`
de tipos de cuenta y de movimiento:

| Módulo | Tablas previstas | Cambio en el núcleo |
|---|---|---|
| Préstamos | `prestamo`, `oferta_prestamo`, `cuota` | Tipos de movimiento `PRESTAMO` y `CUOTA` |
| Estado familiar | `regla_impuesto`, `propuesta_mejora`, `voto` | Tipo de cuenta `FONDO_COMUN` y movimiento `IMPUESTO` |
| Clan | `evento_muro`, `mensaje`, `participacion` | Tipo de cuenta `MEGAHUCHA` |
| Aprende | `video`, `visualizacion`, `pregunta_video` | Ninguno |
| Personalización | `elemento_perfil`, `elemento_miembro` | Ninguno |

## 6. Ampliaciones hechas (V12 a V20)

Borrador. Al final de la iteración 4 se han añadido estas mecánicas, cada una con su migración. Como
se preveía, el núcleo solo cambia al ampliar los `CHECK` de tipos de cuenta y de movimiento (y la
función `movimiento_aplicar_saldos()`, que fija el sentido de cada tipo). El esquema completo está en
[esquema.sql](esquema.sql).

| Migración | Mecánica | Tablas y columnas | Cambio en el núcleo |
|---|---|---|---|
| V12 | Hucha solidaria | `cuenta.causa`, `donacion` | Movimiento `DONACION` (hucha → banco) |
| V13 | Lista de deseos | `deseo`, `familia.dias_espera_deseos` | Ninguno |
| V14 | Adelanto de paga | `adelanto_paga` | Movimiento `ADELANTO_PAGA` (banco → monedero) |
| V15 | Suscripciones | `suscripcion`, `recompensa.suscripcion`, `compra.suscripcion_id` | Ninguno (cada cobro es una compra) |
| V16 | Mis servicios | `servicio`, `contrato_servicio` | Movimiento `SERVICIO` (banco → monedero) |
| V17 | Oferta y demanda | Ninguna (usa `recompensa.existencias`) | Ninguno |
| V18 | Comparar precios | `recompensa.pack_unidades`, `recompensa.pack_precio`, `compra.unidades`, `comparacion` | Ninguno |
| V19 | El Estado familiar | `bote_comun` | Tipo de cuenta `BOTE` (de la familia, sin titular); movimientos `IMPUESTO` (monedero → bote) y `GASTO_COMUN` (bote → banco) |
| V20 | Préstamos entre hermanos | `prestamo` | Movimientos `PRESTAMO` y `DEVOLUCION_PRESTAMO` (monedero → monedero) |
| V27 | Premio por logro | `familia.bellotas_por_logro` (0-1000, 0 = solo experiencia) | Movimiento `RECOMPENSA_LOGRO` (banco → monedero). Las lecciones de Ardi dan experiencia con el motivo `LECCION_<mecánica>` en `evento_experiencia`, sin tabla nueva |
| V28 | Mis plantillas y bellotas respaldadas | `plantilla_tarea.familia_id`, `plantilla_recompensa.familia_id`, `plantilla_ajuste` (nombre, precio u oculta por familia) | Movimiento `APORTACION_RESPALDADA` (banco → megahucha). El bote común se llama «Caja de impuestos» |

Reglas de cálculo nuevas:

| Regla | Definición |
|---|---|
| Escasez | Con 1 o 2 existencias, precio = `ceil(precio × 1,2)` para los hijos con `OFERTA_DEMANDA`; el precio guardado no cambia |
| Precio unitario | Se compara sin decimales: A es más barata si `precio_a × unidades_b < precio_b × unidades_a`. La comparación del día nunca empata (`comparacion_sin_empate`) |
| Impuesto | `floor(pago × porcentaje / 100)`, con porcentaje de 0 a 50, en la misma transacción que el pago de la tarea |
| Préstamo | Intereses en monedas, como mucho la mitad de lo prestado (`prestamo_intereses_max`); plazo de 1 a 60 días. En la fecha se cobra todo o nada; si no hay saldo queda `VENCIDO` y se reintenta cada hora |
| Suscripción | Se cobra cada lunes; 52 semanas al año y `round(semanal × 52 / 12)` al mes. Sin saldo o sin existencias se pausa (no hay deudas) |

## 7. Ampliaciones de diciembre (V21 a V25)

Borrador. Mismo criterio que la sección 6: cada mecánica trae su migración y el núcleo solo cambia en
los `CHECK` de tipos y en `movimiento_aplicar_saldos()`.

| Migración | Mecánica | Tablas y columnas | Cambio en el núcleo |
|---|---|---|---|
| V21 | Aprende | `video`, `visualizacion`, `video_oculto`, `video_recomendado`, `tarea.video_id` | Ninguno |
| V22 | Personalización | `adorno`, columnas de apariencia en `miembro` | Ninguno |
| V23 | Bellotas como moneda | `familia.nombre_moneda` por defecto «bellotas» | Ninguno |
| V24 | Motivo de la felicitación | `felicitacion.motivo` | Ninguno |
| V25 | El Clan | `megahucha`, `mensaje_muro`, `reaccion_muro`; disparador `logro_miembro_muro`; logro `EN_EQUIPO` | Tipo de cuenta `MEGAHUCHA` (de la familia, sin titular); movimientos `APORTACION_COMUN` (monedero → megahucha) y `USO_COMUN` (megahucha → banco) |

Diferencias con lo previsto en la sección 5 para el Clan: en lugar de `evento_muro`, `mensaje` y
`participacion` hay una sola tabla `mensaje_muro` (mensajes y avisos automáticos, con su `tipo`) y las
reacciones en `reaccion_muro`; lo que ha puesto cada uno se calcula de los movimientos
`APORTACION_COMUN`, sin tabla aparte. Los mensajes caducan a los 90 días.
