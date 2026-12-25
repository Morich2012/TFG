# Capturas de la app para la memoria

Hechas el 25 dic 2026 en un móvil real (OnePlus CPH2207, Android 13, 1080×2400) con la app de `main`
(8cde36d) y la familia de demostración de `herramientas/datos_demo.py` (adulta Marta; hijos Lucía, 11 años, y
Pablo, 8). Se ha recortado la barra de estado y la de gestos, y se han reducido a 720 px de ancho.

Los pies de foto son una propuesta; el capítulo indica dónde encajan mejor.

## Adulto

| Archivo | Qué se ve | Capítulo |
|---|---|---|
| `01-bienvenida.png` | Pantalla inicial con la ardilla y las cuatro formas de entrar | Diseño de la interfaz |
| `02-entrar.png` | Inicio de sesión del adulto (correo y contraseña) | Acceso y seguridad |
| `03-guia-1.png` … `03-guia-5.png` | Guía de bienvenida en 5 pasos: resalta cada parte de la pantalla | Diseño de la interfaz (bloque 8.4) |
| `04-inicio-adulto.png`, `04-inicio-adulto-2.png` | Inicio del adulto: «Para celebrar», pendientes (aprobar tareas, entregar compras) y resumen de cada hijo | Diseño de la interfaz |
| `05-tareas.png` | Lista de tareas con recompensa, periodicidad y a quién se asignan | Tareas (iteración 2) |
| `06-nueva-tarea.png` | Crear una tarea | Tareas |
| `07-plantillas.png` | Tareas desde plantilla (con recompensa sugerida) | Tareas |
| `08-tienda-adulto.png`, `-2`, `-3` | Tienda: recompensas con su precio en monedas y en euros, interés de las huchas, premio por bloquear, inflación y compras por entregar | Tienda, interés e inflación |
| `09-familia.png` | Miembros de la familia, invitar a otro adulto, retos y cuestionario | Familia |
| `10-ficha-hija-1.png`, `-2`, `-3` | Ficha de Lucía: nivel y etapa, paga, enlaces a números, presupuesto y retos, y «Qué puede usar» (mecánicas por etapa) | Mecánicas por etapa (`x-mecanica`) |
| `11-mecanica.png` | Ajuste de una mecánica: automática, adelantada o desactivada | Mecánicas por etapa |
| `12-logros.png` | Nivel, puntos y logros con lo que enseña cada uno | Progreso y logros |
| `13-estadisticas.png`, `-2` | «Números de Lucía»: gráfica de saldo, tasa de ahorro, interés ganado, de dónde viene y en qué se va el dinero | Estadísticas |
| `14-presupuesto-adulto.png` | Presupuesto semanal de Lucía por categorías | Presupuesto |
| `15-retos-hija.png`, `16-proponer-reto.png` | Retos de la semana y el diálogo para proponer uno (siete tipos) | Retos semanales |
| `17-cuestionario-adulto.png`, `18-pregunta.png` | Cuestionario de educación financiera (OCDE/INFE y PISA) y una pregunta | Cuestionarios |
| `19-menu.png`, `20-privacidad.png`, `-2` | Menú y «Privacidad y datos» (qué se guarda, derechos, borrar la familia) | Impacto: privacidad del menor |
| `21-codigo-vinculacion.png` | Código de un solo uso para vincular el móvil del hijo | Acceso y seguridad |

## Hijo

| Archivo | Qué se ve | Capítulo |
|---|---|---|
| `22-vincular-hijo.png` | El móvil del hijo con el código escrito | Acceso y seguridad |
| `23-guia-hijo-1.png` … `-5` | Guía de bienvenida del hijo, contada por la ardilla | Diseño de la interfaz |
| `24-inicio-hijo.png`, `24-inicio-hijo-b.png` | Inicio del hijo: nivel, monedero, tareas de hoy, paga, hucha más cercana y consejo de la ardilla | Diseño de la interfaz |
| `25-tareas-hijo.png` | Tareas del hijo con el reto de la semana arriba | Tareas y retos |
| `26-tienda-hijo.png`, `-2` | Tienda del hijo: lo que le falta, el precio en tareas, «Ahorrar para esto» y canjear por euros | Coste de oportunidad |
| `27-huchas.png`, `-2` | Huchas como tarros, con la proyección con interés simple y compuesto | Huchas e interés |
| `28-simulador-tarro.png` | «¿Y si meto…?»: cuánto tardaría en llenar la hucha según lo que meta cada semana | Huchas |
| `29-yo.png` | Pestaña «Yo»: ardilla según la etapa, nivel y accesos | Progreso |
| `30-presupuesto-hijo.png`, `-2` | Presupuesto con sobres y avisos de la ardilla | Presupuesto |
| `31-enviar-hermano.png` | Transferencia a un hermano con concepto | Transferencias |
| `32-logros-hijo.png`, `33-numeros-hijo.png` | Logros y números vistos por el hijo | Progreso y estadísticas |
| `34-tarea-hecha.png`, `35-tareas-cobradas.png` | La tarea marcada como hecha («Esperando a que la revisen») y ya cobrada tras aprobarla el adulto | Tareas |
| `36-nueva-hucha.png`, `37-meter.png`, `38-hucha-llena.png` | Crear una hucha, meter monedas y la celebración de hucha llena | Huchas y celebraciones (8.5b) |

## Problemas vistos al hacer las capturas (para la evaluación heurística)

Todos se corrigieron el 25 dic (PR «Arreglos de usabilidad»); las capturas son de antes del arreglo.

| # | Dónde | Problema | Heurística de Nielsen | Gravedad (0-4) propuesta | Arreglo |
|---|---|---|---|---|---|
| 1 | Barra inferior del adulto (`fallo-barra-atras.png`) | Inicio → Tareas → «atrás»: vuelve a Inicio, pero la barra sigue marcando «Tareas» y pulsarla no hace nada (hay que ir a otra pestaña y volver) | 1. Visibilidad del estado del sistema | 3 | La pantalla de origen no marca la pestaña nueva |
| 2 | «Números», «Presupuesto» y «Retos» vistos por el adulto (`13-`, `14-`, `15-`) | Los textos hablan al niño en segunda persona («De tus padres», «has ganado», «Te quedan», «Llevas») aunque los lea el adulto | 4. Consistencia y estándares | 2 | Textos en tercera persona para el adulto |
| 3 | Tienda del hijo (`26-tienda-hijo.png`) | «Te faltan 1 moneda»: falta el singular | 4. Consistencia y estándares | 1 | «Te falta 1 moneda» |
| 4 | Tienda del hijo (`26-tienda-hijo.png`) | «= 4 veces Hacer la cama» va justo debajo de «Te faltan 1 moneda» y parece referirse a lo que falta, pero es el precio entero en tareas | 2. Relación con el mundo real | 2 | «Cuesta lo mismo que 4 veces…» |
| 5 | Huchas (`27-huchas.png`) | Con saldos pequeños el interés redondea a 0 (35 × 2 % = 0,7 → 0), y el texto dice «en 10 semanas tendrás 35. Con interés compuesto serían 35», que no enseña nada | 2. Relación con el mundo real | 2 | Explica que hacen falta 50 monedas para que el interés dé 1 |
| 6 | Enviar a un hermano (`31-enviar-hermano.png`) | El botón «Enviar» queda fuera de la pantalla y hay que desplazarse para verlo | 8. Diseño estético y minimalista | 1 | Botón fijo abajo, siempre visible |
| 7 | Menú «Cerrar sesión» del hijo | Cierra la sesión sin confirmar; para volver a entrar necesita que un adulto le genere otro código | 5. Prevención de errores | 2 | Pide confirmación y avisa de que hará falta otro código |
