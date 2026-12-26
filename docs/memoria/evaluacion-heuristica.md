# Borrador: evaluación heurística de la interfaz

> **Borrador para que Miguel lo reescriba.** Sustituye a la prueba con familias (SUS), que queda como
> trabajo futuro (ver [`../evaluacion/`](../evaluacion/)). Las referencias marcadas con ⚠ hay que
> comprobarlas en la fuente antes de citarlas.

## 1. Método

- **Heurísticas:** las diez de Nielsen ⚠ (Nielsen y Molich, 1990; Nielsen, 1994, *Enhancing the
  explanatory power of usability heuristics*, CHI '94).
- **Gravedad:** escala de 0 a 4 de Nielsen ⚠ (*Severity Ratings for Usability Problems*, 1995):
  0 no es un problema, 1 solo estético, 2 menor, 3 importante (hay que arreglarlo), 4 catástrofe.
  Tiene en cuenta la frecuencia, el impacto y si el problema se repite cada vez.
- **Evaluador:** el autor, en dos pasadas sobre un móvil real (OnePlus CPH2207, Android 13) con la familia
  de demostración (`herramientas/datos_demo.py`):
  1. **25 dic 2026**, a la vez que las [capturas](capturas/) de la app (todas las pantallas del adulto y
     del hijo).
  2. **26 dic 2026**, después de añadir las mecánicas de la etapa 2 y 3 (V12 a V20) y los avisos.
- **Tareas recorridas**, las de los casos de uso principales:
  - Adulto: crear la familia, crear tareas (también desde plantilla), aprobar y devolver tareas, poner la
    paga, configurar interés, bloqueo e inflación, entregar compras, vincular el móvil de un hijo, adelantar
    o desactivar mecánicas, proponer un reto, responder el cuestionario y borrar la familia.
  - Hijo: vincular el móvil, seguir la guía, marcar tareas, comprar y ahorrar para una recompensa, crear una
    hucha, meter monedas y bloquearla, planificar el presupuesto, enviar monedas a un hermano y consultar
    logros y números. En la segunda pasada, además: lista de deseos, donar, pedir un adelanto,
    suscribirse, ofrecer un servicio, comprar un pack y el reto de comparar precios, el bote común, pedir
    y devolver un préstamo, y las notificaciones.
- **Limitación:** un solo evaluador, que además es quien ha hecho la app. Nielsen calcula que un evaluador
  encuentra en torno a un tercio de los problemas y recomienda de tres a cinco ⚠ (*How to Conduct a
  Heuristic Evaluation*, 1994). Por eso los resultados se presentan como una cota inferior y se
  complementan con la evaluación técnica (pruebas automáticas, CI y prueba de extremo a extremo) y con lo
  que se vio al usar la app en el móvil durante el desarrollo (fallos anotados en los PR).

## 2. Resultados por heurística

| # | Heurística | Lo que la app hace bien (captura) | Problemas |
|---|---|---|---|
| 1 | Visibilidad del estado del sistema | Estado de cada tarea («Por hacer», «Esperando a que la revisen», «¡Cobrada!», `24-`); barra hasta la meta en huchas y recompensas (`26-`, `27-`); «Te faltan 25 puntos para el nivel 2» (`29-`); aviso al hijo cuando le llegan monedas, aunque la app esté cerrada | 1, 13 |
| 2 | Relación con el mundo real | Monedas con su equivalencia en euros (`26-`); el precio en tareas («Cuesta lo mismo que 4 veces Hacer la cama»); huchas como tarros y presupuesto como sobres (`27-`, `30-`); la ardilla habla como un niño; ejemplos con cantidades reales («Devolverás 11 monedas el 2 de enero: un 10 % más», `43-`) | 4, 5, 8, 11, 14 |
| 3 | Control y libertad del usuario | Se puede cancelar una compra, darse de baja de una suscripción, retirar un deseo, devolver un préstamo antes de tiempo y salir de la hucha (salvo bloqueada, que es la gracia); los diálogos tienen siempre «Cancelar» | — |
| 4 | Consistencia y estándares | Misma tarjeta (`Tarjeta`) en todas las listas; barra inferior de Material 3; el adulto y el hijo ven las mismas pantallas con textos en tercera o segunda persona | 2, 3, 9, 12, 15, 18, 22, 24 |
| 5 | Prevención de errores | Aviso antes de comprar si se sale del presupuesto o deja la hucha a medias; resumen antes de pedir un adelanto o un préstamo (`43-`); lista de deseos con espera antes de comprar (`50-`); antes de suscribirse, cuánto suma al año (`52-`); botones desactivados si no hay saldo; confirmación al cerrar sesión; claves de idempotencia para no cobrar dos veces | 7, 20 |
| 6 | Reconocer antes que recordar | Plantillas de tareas y recompensas (`07-`); ideas de concepto al enviar monedas; las cantidades rápidas (5, 10, 20) | — |
| 7 | Flexibilidad y eficiencia | Pendientes del adulto en el Inicio con «Aprobar» directo (`04-`); deslizar para actualizar; la guía se puede saltar y volver a ver desde el menú | — |
| 8 | Diseño estético y minimalista | Una acción principal por tarjeta; mecánicas ocultas hasta que se desbloquean (el niño de 8 años ve menos cosas que el de 11) | 6, 17, 19, 21, 23 |
| 9 | Ayudar a reconocer, diagnosticar y recuperarse de errores | Los errores del servidor llegan en lenguaje natural y dicen qué hacer («Sin paga no hay adelanto: pide a tus padres que te pongan una») | 10, 11 |
| 10 | Ayuda y documentación | Guía de bienvenida de 5 pasos para cada rol (`03-`, `23-`); «Lo que aprendes» en cada logro y mecánica; palabras con «?» y Diccionario del dinero (`55-`, `56-`) | 8, 16 |

## 3. Problemas encontrados

| # | Pasada | Dónde | Problema | Heurística | Gravedad | Estado |
|---|---|---|---|---|---|---|
| 1 | 1 | Barra inferior del adulto (`fallo-barra-atras.png`) | Tras «atrás», la barra sigue marcando la pestaña anterior y pulsarla no hace nada | 1 | 3 | Arreglado (#45) |
| 2 | 1 | Números, Presupuesto y Retos vistos por el adulto | Hablan al niño en segunda persona aunque los lea el adulto | 4 | 2 | Arreglado (#45) |
| 3 | 1 | Tienda del hijo (`26-`) | «Te faltan 1 moneda» | 4 | 1 | Arreglado (#45) |
| 4 | 1 | Tienda del hijo (`26-`) | «= 4 veces Hacer la cama» parece referirse a lo que falta, pero es el precio entero | 2 | 2 | Arreglado (#45) |
| 5 | 1 | Huchas (`27-`) | Con poco saldo el interés redondea a 0 y la proyección no enseña nada | 2 | 2 | Arreglado (#45) |
| 6 | 1 | Enviar a un hermano (`31-`) | El botón «Enviar» queda fuera de la pantalla | 8 | 1 | Arreglado (#45) |
| 7 | 1 | Menú del hijo | «Cerrar sesión» sin confirmar; para volver a entrar hace falta otro código | 5 | 2 | Arreglado (#45) |
| 8 | 1-2 | Toda la app | Palabras como «interés compuesto», «inflación» o «comisión» salen sin explicar, y la app es para niños de 6 a 14 años | 10 y 2 | 3 | Arreglado (#61): «?» en cada palabra y Diccionario del dinero |
| 9 | 2 | Presupuesto del hijo (`30-`) | «Llevas gastado 12 monedas de 25 monedas»: falta la concordancia («gastadas») y repite «monedas» | 4 | 1 | Arreglado (#63) |
| 10 | 2 | Cualquier pantalla, si el servidor falla | El error genérico es «Algo ha fallado (500)»: no dice qué hacer y enseña un código técnico | 9 | 2 | Arreglado (#63) |
| 11 | 2 | Operaciones repetidas | Si se repite una operación con otros datos, el mensaje habla de la «Idempotency-Key». Es raro (la app genera la clave), pero un niño no lo entendería | 2 y 9 | 1 | Arreglado (#63) |
| 12 | 2 | Pestaña «Yo» | «Cuestionario» y «Diccionario del dinero» usan los dos un icono de interrogación | 4 | 1 | Arreglado (#63) |
| 13 | 2 | Notificaciones | Un aviso puede tardar hasta 15 minutos: se consulta al servidor cada 15 minutos para no usar servicios de terceros ni guardar identificadores del móvil | 1 | 1 | Aceptado (decisión de privacidad, ver `android/README.md`) |
| 14 | 2 | Ficha del hijo, «Qué puede usar» (`10-`) | El concepto de cada mecánica está en jerga («Gratificación diferida», «Coste de oportunidad») y a veces repite el nombre («Interés simple · Interés») | 2 | 1 | Arreglado (#63): «Lo que aprende: …» con su «?» (4 palabras nuevas en el glosario) y sin repetir el nombre |
| 15 | 2 | Pestaña «Yo» (`39-`) | «Pedir un adelanto» y «Préstamos» tenían el icono de la moneda, que con el tinte se ve como un círculo relleno, y «Mis servicios» el de Tareas | 4 | 1 | Arreglado (#63): iconos propios de un solo color |
| 16 | 2 | Textos fijos de las pantallas (`40-`) | El «?» del glosario solo salía en los textos que pone el código, no en los del diseño (la explicación de arriba de cada pantalla) | 10 | 2 | Arreglado (#63): se marcan al abrir cada pantalla |
| 17 | 2 | Aviso de novedades (`fallo-novedades.png`) | «Interés compuesto. Lo que aprendes: Interés compuesto.» | 8 | 1 | Arreglado (#63) |
| 18 | 2 | Mis servicios (`42-`) | «Te lo han pagado 0 veces»; el adulto también leía «te» | 4 | 1 | Arreglado (#63): «Todavía no se ha pagado ninguna vez» / «Pagado 2 veces» |
| 19 | 2 | Préstamos (`44-`) | «…intereses: 1 moneda A devolver: 11 monedas»: faltaba el salto de línea (estaba escrito tal cual en el XML y Android lo convierte en un espacio) | 8 | 1 | Arreglado (#63) |
| 20 | 2 | Tienda del hijo (`49-`) | Con 2 helados en existencias, la tarjeta seguía ofreciendo el «Pack de 3» (al comprarlo ya no salía, pero la oferta engañaba) | 5 | 2 | Arreglado (#63) |
| 21 | 2 | Toda la app | «10 %» se partía entre dos líneas | 8 | 1 | Arreglado (#63): espacio que no se parte |
| 22 | 2 | Tienda del hijo (`46-`) | El reto de comparar precios tenía un icono negro, distinto de los de color de las recompensas | 4 | 1 | Arreglado (#63): balanza en color |
| 23 | 2 | Tienda del hijo (`49-`) | Con escasez, la tarjeta del helado tenía nueve líneas de texto | 8 | 1 | Arreglado (#63): texto de escasez más corto |
| 24 | 2 | Notificaciones (`57-`) | El icono pequeño de la notificación salía como un círculo gris (el de la moneda en color, que Android pinta de un solo color) | 4 | 1 | Arreglado (#63): moneda en silueta |


## 4. Resumen

| Gravedad | Encontrados | Arreglados | Pendientes | Aceptados |
|---|---|---|---|---|
| 3 (importante) | 2 | 2 | 0 | 0 |
| 2 (menor) | 7 | 7 | 0 | 0 |
| 1 (estético) | 15 | 14 | 0 | 1 |
| **Total** | **24** | **23** | **0** | **1** |

No se ha encontrado ningún problema de gravedad 4. Están arreglados todos menos uno: el retraso de los
avisos (13), que es el precio de no usar servicios de notificaciones de terceros. La segunda pasada, con
las mecánicas nuevas, encontró 12 de los 24 problemas: las pantallas más recientes son las que menos
se habían usado.

## 5. Conclusiones para la memoria

- Las heurísticas con más problemas son la 2 (relación con el mundo real) y la 4 (consistencia), lo que
  encaja con una app cuyo reto principal es explicar conceptos financieros a niños con textos cortos.
- La heurística 10 (ayuda) era el punto más débil antes del glosario: la guía de bienvenida explica la
  app, pero no las palabras de dinero.
- Las metáforas físicas (tarros, sobres, la ardilla) y el precio en tareas cubren bien la 2 en lo que se
  ve, pero no en lo que se lee.
- La evaluación no sustituye a la prueba con usuarios reales: no mide si los niños aprenden ni si la
  entienden igual a los 7 que a los 13 años. Queda como trabajo futuro con el material ya preparado
  (protocolo, consentimiento y análisis SUS en `docs/evaluacion/`).
