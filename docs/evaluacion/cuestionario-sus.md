# Cuestionarios SUS (BORRADOR)

> Traducción de trabajo para que Miguel la revise. Si se usa una versión española validada (ver
> `protocolo.md`), sustituir los enunciados por los suyos sin cambiar el orden: las preguntas impares
> son positivas y las pares negativas, y el cálculo depende de ello.

Código de familia: ____ (F1…F5)  Fecha: ____

## Adultos
Marca del 1 (*totalmente en desacuerdo*) al 5 (*totalmente de acuerdo*).

| # | Afirmación | 1 | 2 | 3 | 4 | 5 |
|---|---|---|---|---|---|---|
| 1 | Creo que me gustaría usar esta app con frecuencia. | | | | | |
| 2 | La app me ha parecido innecesariamente complicada. | | | | | |
| 3 | La app me ha parecido fácil de usar. | | | | | |
| 4 | Creo que necesitaría ayuda de alguien con conocimientos técnicos para usar esta app. | | | | | |
| 5 | Las distintas funciones de la app están bien integradas. | | | | | |
| 6 | La app me ha parecido demasiado incoherente. | | | | | |
| 7 | Creo que la mayoría de la gente aprendería a usar esta app muy rápido. | | | | | |
| 8 | La app me ha parecido muy pesada de usar. | | | | | |
| 9 | Me he sentido muy seguro/a usando la app. | | | | | |
| 10 | Tuve que aprender muchas cosas antes de poder manejarme con la app. | | | | | |

**Preguntas abiertas**
1. ¿Qué es lo que más te ha gustado?
2. ¿Qué te ha costado o te ha molestado?
3. ¿Crees que ha ayudado a tu hijo/a a entender mejor el dinero? ¿Por qué?

## Hijos (adaptado)
Rodea la cara que más se parece a lo que piensas.
😣 No, nada · 🙁 Poco · 😐 Más o menos · 🙂 Bastante · 😄 ¡Sí, mucho!  (se puntúan 1 a 5)

| # | Pregunta | 😣 | 🙁 | 😐 | 🙂 | 😄 |
|---|---|---|---|---|---|---|
| 1 | ¿Te gustaría usar la app muchas veces? | | | | | |
| 2 | ¿Te ha parecido liosa? | | | | | |
| 3 | ¿Ha sido fácil usarla? | | | | | |
| 4 | ¿Has necesitado que un mayor te ayudara a usarla? | | | | | |
| 5 | ¿Las partes de la app (tareas, tienda, huchas…) encajan bien entre ellas? | | | | | |
| 6 | ¿Había cosas que no tenían sentido? | | | | | |
| 7 | ¿Crees que tus amigos aprenderían a usarla rápido? | | | | | |
| 8 | ¿Se te ha hecho pesada? | | | | | |
| 9 | ¿Te has sentido seguro/a de lo que hacías con la app? | | | | | |
| 10 | ¿Has tenido que aprender muchas cosas antes de poder usarla? | | | | | |

**Preguntas abiertas** (se pueden responder en voz alta y que el adulto las apunte)
1. ¿Qué es lo que más te ha gustado?
2. ¿Qué cambiarías?
3. ¿Has aprendido algo sobre el dinero? ¿Qué?

## Formato para el análisis
Una fila por cuestionario en un CSV con estas columnas (ver `respuestas-ejemplo.csv`):
`familia,grupo,p1,p2,p3,p4,p5,p6,p7,p8,p9,p10` donde `grupo` es `adulto` o `hijo` y cada `pN` es 1-5.
