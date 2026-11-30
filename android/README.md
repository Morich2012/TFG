# App Android

App de la familia en Java con vistas XML. Habla con el backend (`../backend`) por la API REST
de `docs/diseno/api/openapi.yaml`.

## Qué hace (iteración 2)

| Quién | Pantalla | Qué puede hacer |
|---|---|---|
| Adulto | Acceso | Entrar con correo y contraseña |
| Adulto | Familia | Ver las tareas entregadas y aprobarlas (se paga la recompensa) o devolverlas con un motivo; ver el monedero de cada hijo y generar el código para vincular su móvil |
| Hijo | Vincular | Vincular su móvil con el código de un solo uso que genera un adulto |
| Hijo | Inicio | Ver su saldo y sus tareas de hoy, marcarlas como hechas y ver por qué le han devuelto una |

Las altas de familia, miembros y tareas aún se hacen desde Swagger
(`http://localhost:8080/swagger-ui.html`); sus pantallas llegan en las siguientes iteraciones.

## Cómo ejecutarla

Requisitos: Android Studio (o el SDK de Android con la plataforma 36) y JDK 17 o superior.

1. Arranca el backend (ver `../backend/README.md`). Debe escuchar en el puerto 8080.
2. Abre la carpeta `android/` en Android Studio y ejecuta la configuración `app` en un emulador.
   Desde la terminal: `./gradlew installDebug` con el emulador abierto.
3. En el emulador, la app llama a `http://10.0.2.2:8080/api/v1/`, que es el ordenador anfitrión.

En un móvil real conectado a la misma wifi hay que indicar la IP del ordenador:

```bash
./gradlew installDebug -PapiUrl=http://192.168.1.20:8080/api/v1/
```

y añadir esa IP a `app/src/main/res/xml/seguridad_red.xml`, porque la app solo permite HTTP sin
cifrar hacia el emulador (en producción la API iría por HTTPS).

## Pruebas

```bash
./gradlew testDebugUnitTest lintDebug
```

`ClienteApiTest` prueba el cliente HTTP contra un servidor simulado (MockWebServer): login, uso del
token, renovación automática cuando caduca, sesión revocada, errores de la API con su código,
clave de idempotencia al aprobar, código de vinculación y falta de conexión. El workflow `.github/workflows/android.yml`
las pasa en cada pull request y deja el APK de depuración como artefacto.

## Estructura

```
app/src/main/java/es/upm/tfg/app/
├── TfgApp.java            Crea una vez el cliente de la API y el almacén de la sesión
├── datos/                 Acceso a la API, sin dependencias de pantallas
│   ├── Api.java           Rutas del contrato (Retrofit)
│   ├── Dto.java           Objetos JSON del contrato
│   ├── ClienteApi.java    Tokens, renovación en 401 y traducción de errores
│   ├── AlmacenSesion.java Sesión guardada; el token de refresco cifrado con el Android Keystore
│   └── ErrorApi.java      Error con el código estable del Problema (RFC 9457)
└── ui/                    Actividades, ViewModels y adaptadores de listas
```

## Decisiones

- **Java y vistas XML** con ViewModel y LiveData, en lugar de Kotlin y Compose, por ser el
  lenguaje que domina el autor; la arquitectura (capa de datos separada de las pantallas, estado
  inmutable observado por la vista) es la misma que se usaría con Compose.
- **Sesión**: el token de acceso (15 minutos) solo vive en memoria. El de refresco se guarda
  cifrado con AES-GCM y una clave del Android Keystore que no sale del dispositivo; si se restaura
  una copia en otro móvil no se puede descifrar y hay que volver a entrar. Cada uso del token de
  refresco lo rota, así que la renovación está sincronizada para no gastarlo dos veces.
- **Pantalla completa (Android 15)**: con targetSdk 36 la app se dibuja detrás de las barras del
  sistema; `ui/Bordes.java` añade su espacio (y el del teclado) al relleno de cada pantalla, y las
  pantallas principales usan su propia barra superior (`MaterialToolbar`).
- **El servidor manda**: la app no calcula saldos; tras cada acción vuelve a pedir los datos.
- **Idempotencia**: aprobar envía una `Idempotency-Key` que se reutiliza si el adulto repite la
  aprobación tras un fallo de red, para no pagar dos veces la misma tarea.

## Limitaciones conocidas

- No hay pantallas de alta de tareas ni de miembros (se hacen en Swagger).
- No hay notificaciones: los datos se actualizan al abrir la app, al deslizar hacia abajo o con
  el menú *Actualizar*.
- Sin icono propio todavía.
