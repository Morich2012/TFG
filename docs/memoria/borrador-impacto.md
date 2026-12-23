# Borrador: análisis de impacto, limitaciones y trabajo futuro

> **Borrador para que Miguel lo reescriba.** Las normas de la ETSIINF piden un análisis de impacto en la
> memoria final. Las referencias marcadas con ⚠ hay que comprobarlas en la fuente antes de citarlas.

## 1. Impacto social y educativo

- **Objetivo:** que los niños practiquen en familia, con dinero ficticio y sin riesgo, conceptos que
  normalmente solo se explican: el ahorro con una meta, el coste de oportunidad (cuántas tareas cuesta
  un capricho), el interés simple y compuesto, el presupuesto y la inflación.
- **Relación con los ODS de la Agenda 2030** ⚠ (comprobar el texto exacto de las metas en
  <https://www.un.org/sustainabledevelopment/es/>):
  - ODS 4, *Educación de calidad*: meta 4.4 (competencias para la vida y el empleo) y 4.6 (competencias
    básicas). La educación financiera la incluye PISA como competencia desde 2012 ⚠ (OCDE, *PISA
    Financial Literacy Framework*).
  - ODS 8, *Trabajo decente y crecimiento económico*: meta 8.10 (acceso a servicios financieros), de
    forma indirecta: entender el dinero antes de tener una cuenta real.
  - ODS 10, *Reducción de las desigualdades*: la app es gratuita y funciona en móviles Android baratos
    (Android 8, 2017, en adelante), y la educación financiera en casa depende mucho del nivel de los padres.
- **Implicación de la familia:** los padres aprueban tareas, ponen la paga y las reglas y felicitan sin
  dinero (bloque 8.5b), así que la app es una excusa para hablar de dinero en casa, no un sustituto.

## 2. Impacto ético y riesgos

| Riesgo | Qué hace la app para reducirlo |
|---|---|
| **Motivación extrínseca**: pagar por todo puede quitar las ganas de hacer las cosas por sí mismas (efecto de sobrejustificación ⚠, Deci, Koestner y Ryan, 1999) | Los padres eligen qué tareas se pagan; felicitaciones sin monedas; las mecánicas tienen un objetivo educativo explícito («Lo que aprendes: …»), no son solo puntos |
| **Gamificación adictiva** | Sin rachas que castiguen, sin anuncios, sin compras dentro de la app ni notificaciones insistentes |
| **Comparar a los hermanos** | No hay clasificaciones; las estadísticas son de cada hijo con él mismo |
| **Mecánicas inadecuadas para la edad** | Desbloqueo por etapa y nivel, y los padres pueden activar o desactivar cada mecánica |
| **Confundir monedas con dinero real** | Las monedas son ficticias; el canje a euros lo decide y lo paga el adulto fuera de la app |

## 3. Privacidad y protección de datos del menor

- **Minimización (RGPD art. 5.1.c ⚠):** del hijo solo se guarda nombre o apodo, avatar dibujado, **año**
  de nacimiento y el hash del PIN; sin correo, teléfono, fotos ni ubicación. El móvil del hijo se vincula
  con un código de un solo uso, sin cuenta propia.
- **Consentimiento:** en España, un menor de 14 años no puede consentir por sí mismo el tratamiento de
  sus datos ⚠ (LOPDGDD, art. 7). Lo da el adulto al dar de alta al hijo (`consentimiento: true`) y queda
  registrado.
- **Derecho de supresión (RGPD art. 17 ⚠):** la baja de un hijo anonimiza su fila; el administrador
  puede borrar toda la familia desde la app (PR #35, función `borrar_familia` de la base de datos).
- **Seguridad:** HTTPS, contraseñas con BCrypt, tokens de 15 minutos, token de refresco cifrado con el
  Android Keystore, límite de intentos de PIN y de contraseña, servidor en la UE.
- **Evaluación con familias:** hoja informativa, consentimiento de los padres y asentimiento del niño
  (`docs/evaluacion/consentimiento.md`); solo se guardan respuestas anónimas.

## 4. Impacto ambiental y económico

- **Servidor pequeño:** una sola máquina virtual de 2 GB con Docker es suficiente para el piloto; coste
  estimado de unos pocos euros al mes (ver `docs/despliegue.md`) y consumo eléctrico bajo.
- **Sin blockchain en el núcleo:** la decisión del tutor de usar una base de datos centralizada evita el
  coste y el consumo de una red pública. El capítulo exploratorio (T9) solo plantea blockchain para una
  comunidad de familias, con redes de prueba de participación (*proof of stake*) y no de trabajo.
- **Móviles existentes:** la app funciona en móviles antiguos (minSdk 26), así que no obliga a comprar
  ninguno.

## 5. Limitaciones

- Evaluación con pocas familias (3-5) y poco tiempo: el SUS mide la usabilidad percibida, no si los
  niños aprenden más. Medir el aprendizaje exigiría un estudio de semanas con grupo de control.
- Solo Android; sin versión de iOS ni web para los padres.
- Sin pruebas automáticas de la interfaz (Espresso); se compensó con pruebas en un móvil real.
- Un solo servidor sin réplica: una copia de seguridad diaria, pero sin alta disponibilidad.
- 9 de las 20 mecánicas del registro están descritas pero no implementadas (`implementada = FALSE` en
  la tabla `mecanica`), sobre todo las de las etapas 2 y 3 (crédito, impuestos, emprendimiento).

## 6. Trabajo futuro

- Estudio de aprendizaje: cuestionario de conocimientos antes y después (el bloque de cuestionarios ya
  guarda los resultados) con más familias y más tiempo.
- Versión para iOS o web de los padres.
- Comunidad de familias o colegio (capítulo exploratorio T9): retos entre familias y una economía
  compartida, con las alternativas de blockchain analizadas y sus límites.
- Notificaciones (tarea por revisar, paga cobrada) y modo oscuro.
- Las 9 mecánicas del registro que están diseñadas pero no implementadas (11 de 20 lo están): hucha
  solidaria (donación), lista de deseos con espera (compra impulsiva), comparar precios, oferta y
  demanda, préstamos entre hermanos y adelanto de paga (crédito y deuda), el «Estado familiar»
  (impuestos), mis servicios (emprendimiento) y suscripciones (gasto recurrente).
