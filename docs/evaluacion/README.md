# Evaluación con familias

Material para la prueba de usabilidad (SUS) con 3-5 familias. **Borradores** para revisar.

| Archivo | Qué es |
|---|---|
| [`protocolo.md`](protocolo.md) | Objetivo, participantes y consentimiento, calendario, tareas de la sesión de arranque y análisis |
| [`guia-familias.md`](guia-familias.md) | Guía de una página para las familias: instalar, crear la familia, vincular móviles, primera semana y borrar los datos |
| [`cuestionario-sus.md`](cuestionario-sus.md) | SUS para adultos, SUS adaptado para hijos (con caras) y preguntas abiertas |
| [`analisis_sus.py`](analisis_sus.py) | Calcula la puntuación SUS, la media, la DT y el IC 95 % por grupo, y el adjetivo de Bangor |
| [`respuestas-ejemplo.csv`](respuestas-ejemplo.csv) | Formato del CSV de respuestas (datos inventados) |
| [`test_analisis_sus.py`](test_analisis_sus.py) | Pruebas del cálculo |

```bash
cd docs/evaluacion
python analisis_sus.py respuestas.csv        # respuestas reales (no subirlas si tienen datos personales)
python -m unittest test_analisis_sus.py      # pruebas
```
