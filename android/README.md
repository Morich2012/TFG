# App Android · Hucha familiar

App en Kotlin con Jetpack Compose que usa la API del [backend](../backend/README.md). Android 8.0 o
superior (minSdk 26, RNF-13).

**Primera versión (iteración 2):** cierra el ciclo de las tareas.

- **Hijo:** vincula su móvil con el código que genera un adulto (RF-04), ve su saldo y sus tareas de hoy y
  entrega las que ha hecho (RF-07). Si le devuelven una, ve el motivo.
- **Adulto:** entra con correo y contraseña, ve los monederos de sus hijos y aprueba (se ingresa la
  recompensa) o devuelve con un motivo las tareas entregadas (RF-08).

## Cómo ejecutarla

1. Arranca el backend (ver [`backend/README.md`](../backend/README.md)). Tiene que responder en
   `http://localhost:8080`.
2. Abre la carpeta `android` en Android Studio y ejecuta la configuración `app` en un emulador. Desde la
   línea de órdenes:

   ```bash
   cd android
   ./gradlew assembleDebug       # Windows: gradlew.bat assembleDebug
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

El emulador ve el ordenador como `10.0.2.2`, que es la dirección de `API_URL` en
[`app/build.gradle.kts`](app/build.gradle.kts). Para un móvil real hay que cambiarla por la IP del
ordenador en la red local y añadirla a [`red_desarrollo.xml`](app/src/main/res/xml/red_desarrollo.xml),
que solo permite HTTP sin cifrar hacia esas direcciones de desarrollo.

Para vincular el móvil de un hijo, un adulto genera el código con
`POST /api/v1/familias/{familiaId}/miembros/{miembroId}/codigos-vinculacion` (en Swagger, hasta que la
app del adulto tenga esa pantalla).

## Cómo está hecha

```
app/src/main/java/es/upm/tfg/app/
├── MainActivity.kt
├── datos/
│   ├── ApiTfg.kt           operaciones de la API (Retrofit)
│   ├── Modelos.kt          representaciones de la API, con los nombres de openapi.yaml
│   ├── Repositorio.kt      sesión, token en cada petición y renovación automática al caducar (401)
│   └── AlmacenSesion.kt    token de refresco cifrado con una clave AES del Android Keystore
└── ui/
    ├── Modelos.kt          AppViewModel: estado de la pantalla y acciones
    ├── Pantallas.kt        entrar, pantalla del hijo y del adulto (Compose)
    └── Tema.kt             colores claros y oscuros
```

- **Sesión.** El token de acceso (15 minutos) solo vive en memoria. El de refresco se guarda cifrado con
  una clave del Keystore que no sale del dispositivo, y al abrir la app se usa para entrar sin volver a
  escribir nada. Si una petición responde 401, se renueva el token una vez y se repite; si varias caducan
  a la vez, solo una lo renueva, porque el backend rota el token de refresco en cada uso.
- **Errores.** La app enseña el `detail` del Problema (RFC 9457) que devuelve la API.
- **Aprobar** envía una `Idempotency-Key` nueva en cada pulsación, para que un reintento de red no pague
  dos veces.

**Pendiente:** exigir huella o PIN para usar la clave del Keystore en el móvil del hijo (como en la PoC),
leer el código de vinculación con la cámara (QR) en vez de escribirlo, crear tareas y generar códigos desde
la app del adulto, y pruebas automáticas de la interfaz.
