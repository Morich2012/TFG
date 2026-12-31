# App Android

App de la familia en Java con vistas XML. Habla con el backend (`../backend`) por la API REST
de `docs/diseno/api/openapi.yaml`.

## Qué hace (iteración 3)

| Quién | Pantalla | Qué puede hacer |
|---|---|---|
| Adulto | Crear familia | Registrar la familia y su adulto administrador, aceptando la privacidad (con enlace a la política); entra directamente |
| Todos | Privacidad y datos | En el menú de las pantallas principales: qué se guarda, para qué y cuánto tiempo. El administrador puede **borrar la familia** y todos sus datos (escribiendo BORRAR para confirmar) |
| Adulto | Acceso | Entrar con correo y contraseña |
| Adulto | Invitar a otro adulto (iteración 4) | El administrador genera en «Familia» un código de invitación (48 h, un solo uso); el otro adulto pulsa en el inicio «Tengo una invitación de otro adulto» y escribe el código, su nombre, su correo y una contraseña, y entra como adulto |
| Adulto | Familia | Ver las tareas entregadas y aprobarlas (se paga la recompensa) o devolverlas con un motivo; ver el monedero de cada hijo y generar el código para vincular su móvil; añadir hijos (nombre, año de nacimiento opcional y consentimiento) |
| Adulto | Ficha del hijo: monedas y baja (iteración 4) | En el menú de la ficha: dar o quitar monedas con un motivo que el hijo ve en su historial (un regalo, arreglar un error); el administrador puede dar de baja a un hijo (se anonimiza y se desvincula su móvil; su historial se conserva sin nombre) |
| Adulto | Tareas | Ver las tareas de hoy de cada hijo y aprobar o devolver allí mismo las entregadas; ver todas las tareas, crearlas en blanco o desde una plantilla (una vez, cada día o algunos días de la semana, para uno o varios hijos), cambiarlas y archivarlas |
| Hijo | Vincular | Vincular su móvil con el código de un solo uso que genera un adulto |
| Hijo | Inicio | Ver su saldo y sus tareas de hoy, marcarlas como hechas y ver por qué le han devuelto una |
| Hijo | Tienda | Comprar recompensas con su saldo viendo cuánto le quedaría o le falta y qué parte de su hucha supone; leer el coste de oportunidad tras comprar; seguir sus compras; cambiar monedas por euros |
| Hijo | Mis huchas | Crear huchas con una meta (máximo 5), meter y sacar monedas, cerrarlas; ver el interés que ha ganado, cuánto tendría en 10 periodos si no la toca (y con interés compuesto, si la regla es simple) y cuánto tardaría en llegar a la meta solo con el interés; tocar una hucha para cambiar su nombre o su meta |
| Adulto | Tienda y ahorro | Entregar o cancelar las compras pedidas; ver el dinero real que debe y marcarlo como pagado; publicar recompensas (o partir de una plantilla), editarlas y retirarlas; fijar el interés de las huchas con un ejemplo en vivo |
| Adulto | Ficha del hijo (iteración 4) | Tocando a un hijo: ver su nivel, su experiencia y su etapa; fijar la etapa o dejarla automática; ver qué mecánicas puede usar y adelantar o desactivar cada una |
| Hijo | Mis logros (iteración 4) | Su nivel y lo que le falta; cada logro con el concepto que enseña (conseguidos y pendientes); de dónde salen sus últimos puntos; quién tiene cada logro en la familia, sin clasificación |
| Hijo | Mis números (iteración 4) | Gráfica de su saldo (monedero y huchas) por días, semanas o meses, tasa de ahorro, interés ganado, de dónde viene su dinero y en qué se va; el adulto la abre desde la ficha del hijo |
| Hijo y adulto | Cuestionario (iteración 4) | Responder el cuestionario de conocimientos al empezar y, una semana después, el final, pregunta a pregunta (primero las de conocimiento y después las de hábitos); ver sus aciertos por área, su puntuación de hábitos y cuánto ha mejorado. El adulto ve también los de cada miembro de la familia |
| Adulto | Paga e inflación (iteración 4) | En la ficha del hijo, poner, cambiar o quitar su paga (cantidad, cada semana o cada mes, qué día y qué parte va sola a una de sus huchas, con un ejemplo en vivo del reparto); en Tienda y ahorro, fijar la inflación mensual de los precios con un ejemplo de lo que costará un premio de 100 dentro de un año |
| Hijo | Paga e inflación (iteración 4) | En el inicio, cuánto cobra en su próxima paga, cuándo y qué parte irá a su hucha; en la tienda, cuánto suben los precios cada mes, qué costará dentro de un año lo que hoy cuesta 100, por qué ayuda ahorrar con interés y cuándo es la próxima subida |
| Hijo | Presupuesto (iteración 4) | Repartir lo que piensa gastar esta semana o la siguiente entre categorías; ver cuánto lleva y cuánto le queda de cada partida, con aviso cuando queda poco, y cómo le fue la semana pasada. Al comprar en la tienda, si la compra le deja cerca del límite, le pasa de él o es de algo que no estaba en el presupuesto, se lo dice antes de confirmar. El adulto lo ve (sin cambiarlo) desde la ficha del hijo |
| Hijo | Enviar a un hermano (iteración 4) | Elige al hermano por su avatar, la cantidad (con botones rápidos de 5, 10 y 20) y para qué es (obligatorio, con ideas que se tocan); la ardilla dice cómo le quedaría el monedero mientras escribe. Se confirma antes de enviar, porque no hay vuelta atrás. Aparece en el inicio cuando tiene la mecánica de transferencias |
| Hijo y adulto | Hucha bloqueada (iteración 4) | El hijo toca una hucha con dinero para bloquearla de 1 a 26 semanas y ve en vivo hasta cuándo y qué premio gana (la misma cuenta que el servidor). Una hucha bloqueada enseña su fecha y su premio; sacar o cerrar avisa de que se pierde. El adulto elige el premio semanal en «Tienda y ahorro» |
| Hijo y adulto | Retos (iteración 4) | El adulto propone a un hijo un reto para esta semana o la siguiente (ahorrar una cantidad, completar tareas, cumplir el presupuesto, no gastar en una categoría, guardar parte de lo que gane, no tocar las huchas, mantener un saldo mínimo o gastar menos que la semana pasada) con un premio en monedas, y retira los que aún no se han aceptado. El hijo acepta los suyos, ve cómo va el de esta semana y el resultado de los anteriores. Se abre desde el inicio de cada uno y desde la ficha del hijo |
| Hijo | Barra inferior (iteración 4) | Cinco pestañas: Inicio, Tareas, Tienda, Huchas y Yo. Tienda y Huchas, si aún no están desbloqueadas, dicen al tocarlas cuándo se abren |
| Hijo | Inicio (iteración 4) | Primero sus tareas de hoy y cuántas lleva hechas; arriba, su ardilla (crece con su etapa), su nivel con lo que le falta y su saldo; debajo, su próxima paga, la hucha que tiene más cerca de la meta y un consejo de la ardilla (si su paga ahorra sola en esa hucha, en cuántas semanas la llenará; si no, un consejo de educación financiera distinto cada día) |
| Hijo | Tareas (iteración 4) | El reto de la semana con cómo va y su premio (o el que le proponen, para verlo y aceptarlo) y sus tareas de hoy |
| Hijo | Yo (iteración 4) | Su ardilla en grande con su etapa y su nivel; accesos a sus logros, sus números, su presupuesto, enviar a un hermano y el cuestionario. Los que aún no tiene salen con candado (al tocarlos dice cuándo se abren) y abajo, lo próximo que desbloquea |

Una familia puede empezar de cero desde la app, sin Swagger: crear la familia, añadir a los hijos,
vincular sus móviles, crear tareas y recompensas, fijar el interés y la inflación y poner la paga de cada hijo.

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

### APK para las familias

El APK que se reparte va firmado y apunta al servidor con HTTPS (ver `../docs/despliegue.md`). La clave
de firma **no está en el repositorio**: se crea una vez y se guarda fuera (si se pierde, las familias
tendrían que desinstalar la app para instalar la siguiente versión).

1. Crear la clave (una sola vez; guardar el `.jks` y la contraseña en un sitio seguro):
   ```powershell
   keytool -genkeypair -keystore C:\claves\familias.jks -alias hucha -keyalg RSA -keysize 2048 -validity 3650 -storetype PKCS12
   ```
2. **Desde GitHub** (recomendado): crear tres secretos del repositorio
   ```powershell
   gh secret set FIRMA_ALIAS --body hucha
   gh secret set FIRMA_CONTRASENA          # la pide sin que se vea
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("C:\claves\familias.jks")) | gh secret set FIRMA_KEYSTORE_BASE64
   ```
   y lanzar Actions ▸ «APK para las familias» ▸ *Run workflow* con la URL del servidor. El APK queda
   como artefacto de la ejecución (30 días). Cada ejecución sube el `versionCode`, así que se instala
   encima del anterior sin perder la sesión.
3. **Desde el PC:** poner en `%USERPROFILE%\.gradle\gradle.properties` (fuera del repo)
   `FIRMA_ARCHIVO=C:/claves/familias.jks`, `FIRMA_CONTRASENA=...` y `FIRMA_ALIAS=hucha`, y ejecutar
   `.\gradlew.bat assembleRelease -PapiUrl=https://SERVIDOR/api/v1/ -PVERSION_CODE=2`.

Sin la clave, `assembleRelease` genera un APK sin firmar, que Android no deja instalar. Las familias lo
instalan abriendo el archivo en el móvil y permitiendo «instalar apps desconocidas» para el navegador o
el gestor de archivos.

## Pruebas

```bash
./gradlew testDebugUnitTest lintDebug
```

`ClienteApiTest` prueba el cliente HTTP contra un servidor simulado (MockWebServer): login, uso del
token, renovación automática cuando caduca, sesión revocada, errores de la API con su código,
clave de idempotencia al aprobar, código de vinculación y falta de conexión. `FinanzasTest` prueba
los cálculos que la app enseña al niño (interés simple y compuesto, periodos hasta la meta, paso
de monedas a euros), que siguen la misma fórmula que el servidor: `floor(base × tipo / 10000)`. De la
interfaz se prueba la lógica que no necesita un móvil: `EsperaTest` (varias llamadas a la vez avisan una
sola vez, con el primer error), `IconosTest` (cada código y categoría del servidor tiene dibujo) y
`TarjetaTest` (qué cuenta como contenido para que la lista repinte), `LlavesTest` (qué vídeo abre cada pantalla) y
`ClanTest` (lo lleno de la megahucha y las reacciones). El workflow `.github/workflows/android.yml`
las pasa en cada pull request y deja el APK de depuración como artefacto.

## Estructura

```
app/src/main/java/es/upm/tfg/app/
├── TfgApp.java            Crea una vez el cliente de la API y el almacén de la sesión
├── datos/                 Acceso a la API, sin dependencias de pantallas
│   ├── Api.java           Rutas del contrato (Retrofit)
│   ├── Dto.java           Objetos JSON del contrato
│   ├── Finanzas.java      Cálculos de interés, inflación, paga y euros para las explicaciones (Java puro, probado)
│   ├── Desbloqueos.java   Qué mecánicas bloqueadas se enseñan con candado (Java puro, probado)
│   ├── Novedades.java     Qué ha cambiado desde la última vez: nivel, etapa, desbloqueos, logros,
│   │                      huchas llenas y retos superados (probado)
│   ├── Momentos.java      Lo que ven los padres para celebrar y cuánto tardó en llenar una hucha (probado)
│   ├── Cuestionarios.java Qué cuestionario le toca a cada uno: inicial, final o ninguno (probado)
│   ├── Presupuestos.java  Avisos del presupuesto al comprar (80 % y 100 %) y barras (probado)
│   ├── Retos.java         Tipos de reto, qué pide cada uno y en qué orden se enseñan (probado)
│   │                      (Finanzas.premioBloqueo: premio de la hucha bloqueada, probado)
│   ├── Resumenes.java     Monedero, dinero en huchas y reto actual de cada hijo (probado)
│   ├── Ritmos.java        Ritmo de ahorro de cada hucha y semanas hasta llenarla (probado)
│   ├── CosteCompra.java   Precio en tareas y semanas que retrasa la hucha (probado)
│   ├── ClienteApi.java    Tokens, renovación en 401 y traducción de errores
│   ├── AlmacenSesion.java Sesión guardada; el token de refresco cifrado con el Android Keystore
│   └── ErrorApi.java      Error con el código estable del Problema (RFC 9457)
└── ui/                    Actividades, ViewModels y adaptadores de listas
    ├── ModeloBase.java    Base de los ViewModels de la iteración 3: acción + recarga + avisos
    ├── Tarjeta.java       Fila genérica (título, cifra, detalle, barra de progreso, dos botones)
    ├── Dialogos.java      Confirmar, informar y pedir una cantidad con ayuda en vivo
    ├── TiendaActivity / HuchasActivity            Pantallas del hijo
    ├── TiendaAdultoActivity                       Tienda y ahorro del adulto
    ├── AdultoActivity / AdaptadorPanelHijos       Inicio del adulto: una tarjeta grande por hijo y lo pendiente
    ├── TareasActivity                             Tareas del adulto: las de hoy por hijo y todas
    ├── AdaptadorPremios                           Premios a la venta en cuadrícula (Tienda del adulto)
    ├── FamiliaActivity                            Familia del adulto: hijos, adultos, el clan, retos y cuestionario
    ├── Motivo                                     Diálogo del motivo al devolver una tarea
    ├── FichaHijoActivity                          Animal, vincular móvil, nivel, etapa, paga y mecánicas de un hijo
    ├── BarraHijo / BarraAdulto / Pestanas         Barras inferiores y cambio de pestaña sin apilar
    ├── Avatares / SelectorAvatar / AltaHijo       Los 8 animales, su selector y el diálogo de alta de hijo
    ├── Guia                                       Guía de bienvenida sobre la pantalla real
    ├── Vacio                                      Pantalla vacía: la ardilla con un bocadillo
    ├── Tarro                                      Hucha dibujada como un tarro que se llena de bellotas
    ├── Bellota                                    La bellota de la maqueta (la usan el tarro y el confeti)
    ├── Confeti                                    Lluvia de papelitos y bellotas
    ├── Celebracion                                Celebración a pantalla completa con aplausos
    ├── Felicitar                                  Diálogo «Felicítale»: frases hechas o texto propio
    ├── HojaCompra                                 Pausa antes de comprar, suscribirse o darse de baja
    ├── Iconos / SelectorIcono                     Los 16 iconos de recompensa y su selector (adulto)
    ├── LogrosActivity / EstadisticasActivity      Logros y números de un hijo
    ├── CuestionarioActivity                       Cuestionario de conocimientos y resultados
    ├── PresupuestoActivity                        Presupuesto de esta semana, la siguiente y la pasada
    ├── RetosActivity                              Retos: proponer (adulto), aceptar y seguir (hijo)
    ├── TransferirActivity                         Enviar monedas a un hermano
    └── GraficaSaldo.java                          Gráfica de barras apiladas dibujada con Canvas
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
  aprobación tras un fallo de red, para no pagar dos veces la misma tarea. Comprar, cambiar por
  euros, meter y sacar de una hucha hacen lo mismo (`ModeloBase.clave`): la clave es de la
  operación concreta ("meter 20 en la hucha 3") y se olvida en cuanto el servidor responde, bien
  o con error; solo se reutiliza si no hubo conexión.
- **Formularios**: los diálogos no se cierran si falta un dato o no es válido; marcan el campo
  con el error (`Dialogos.aceptarSiValido`).
- **Cambiar sin romper lo pactado** (iteración 4): una tarea se cambia con el mismo diálogo que se
  crea, ya relleno; solo se envía lo que cambia (`PATCH`) y no se puede cambiar cada cuánto se
  repite. El diálogo avisa de que lo ya asignado conserva su recompensa (lo garantiza el servidor).
- **Educación financiera antes que puntos**: la app no se limita a restar monedas. Antes de
  comprar enseña cuánto quedaría y qué parte de la hucha más cercana supone; después muestra el
  coste de oportunidad que calcula el servidor; las huchas proyectan el saldo a 10 periodos y
  comparan interés simple con compuesto; el adulto ve un ejemplo de lo que daría el tipo que
  elige antes de guardarlo.
- **Listas genéricas**: las tres pantallas nuevas usan una sola fila (`Tarjeta` +
  `item_tarjeta.xml`) en lugar de un adaptador por tipo de dato.
  Las acciones de cada tarjeta se buscan al pulsar (no al pintar): si el contenido visible no
  cambia, `DiffUtil` no repinta la fila y el botón usaría los datos de la carga anterior. El título
  y la cifra van en `FilaTitulo`: en la misma línea si caben y, con letra grande, la cifra baja
  debajo del título en lugar de aplastarlo.
- **Mecánicas cercanas y lejanas** (iteración 4): una mecánica bloqueada se enseña con candado si
  se abre como mucho tres niveles por encima del actual, en la etapa del hijo o la siguiente; si
  está más lejos o la han desactivado los padres, no aparece, porque una lista larga de cosas que
  no puede usar abruma más que motiva (`Desbloqueos`). El servidor sigue siendo quien decide: si
  la app no sabe aún qué está desbloqueado, no bloquea nada y el servidor responde con el error.
- **Novedades y celebraciones graduales** (iteración 4): la app guarda una foto del progreso (nivel,
  etapa, experiencia, mecánicas abiertas, logros, huchas llenas y retos superados) y, al volver,
  celebra lo nuevo. Lo grande (hucha llena, nueva etapa) va a pantalla completa con confeti, la
  ardilla, sus números («en 5 semanas, metiendo unas 20 a la semana»), lo que ha aprendido, los
  puntos y lo que se desbloquea; lo pequeño (nivel, reto, logro), con confeti y un diálogo. Graduar
  la celebración evita que todo parezca igual de importante. Los momentos grandes y las
  felicitaciones suenan con confeti, fanfarria, aplausos y silbidos, y los pequeños con un arpegio (ver «Sonidos»).
  Si las animaciones del sistema están desactivadas, no cae confeti. La primera vez en un móvil
  solo guarda la foto, para no celebrar todo de golpe; las fotos de versiones anteriores se leen.
- **Para celebrar, en el inicio del adulto** (iteración 4): una tarjeta por hijo con sus huchas
  llenas, retos superados y logros desde la última vez, para que le feliciten en persona; sale del
  historial de experiencia, sin cambios en el servidor, y desaparece al pulsar «Visto». Una hucha
  llena en menos de 7 días no sale, igual que no da puntos (regla del servidor contra las trampas).
- **Felicítale** (iteración 4): desde «Para celebrar» (al enviarla, la tarjeta se marca como vista) o
  desde la ficha del hijo, el adulto elige una de 12 frases (orgullo, esfuerzo, ánimo y planes juntos;
  sin género, sirven para cualquier adulto) o escribe la suya, hasta 140 caracteres. El hijo la ve en
  su inicio dicha por su ardilla, con confeti pequeño; al tocarla queda leída y pasa a «Tus
  felicitaciones» en «Yo». El hijo no responde, para no guardar texto libre del menor; el servidor
  las borra al año. La explicación del diálogo recuerda que elogiar el esfuerzo ayuda más que elogiar
  el resultado.
- **Gráfica accesible** (iteración 4): sin librerías, dibujada con `Canvas`. Barras finas apiladas
  (monedero abajo, huchas arriba) con un hueco entre tramos; azul y naranja, dos tonos que se
  distinguen con los tipos de daltonismo más comunes (comprobado con un validador de paleta). El
  color nunca va solo: hay leyenda, al tocar
  una barra se leen sus cifras y la gráfica tiene una descripción para TalkBack.
- **Cuestionario sin pistas** (iteración 4): una pregunta cada vez, se puede volver atrás y cambiar
  la respuesta hasta enviar, y nunca dice cuál era la buena, porque el mismo cuestionario se repite
  al final y la comparación tiene que valer. Lo elegido vive en el ViewModel, así que girar el móvil
  no lo borra. La app pide los resultados del propio miembro para saber si le toca el inicial, el
  final (7 días después, como exige el servidor) o ninguno.

- **Paga e inflación con las cuentas del servidor** (iteración 4): el ejemplo del reparto de la paga
  y el precio dentro de un año los calcula `Finanzas` con las mismas reglas que el servidor (parte de
  ahorro redondeada hacia abajo; precio exacto con 4 decimales y cobrado redondeado), así que lo que
  la app promete es lo que pasa. La parte de ahorro se elige de 10 en 10 % y solo si el hijo tiene
  alguna hucha; el día del mes llega al 28 para que exista en todos los meses. Si la familia no tiene
  regla de inflación o no tiene paga, el servidor responde 404 y la app lo trata como «sin regla»
  (`ModeloBase.RecogerOpcional`).

- **La inflación en algo que quiere** (iteración 4): con la inflación activa, al ir a comprar se
  pide el historial de precios de esa recompensa y, si ha subido, la pausa antes de pagar dice
  cuánto costaba cuando llegó a la tienda y cuánto cuesta ahora (`Precios`, con pruebas). Un
  porcentaje se olvida; «el helado costaba 12 y ahora 13» se entiende. Si el historial no llega, se
  compra igual, sin ese dato.
- **Presupuesto que avisa antes, no después** (iteración 4): el presupuesto no bloquea compras, porque
  equivocarse con poco dinero también enseña; pero el aviso llega en la confirmación de la compra, cuando
  todavía se puede cambiar de idea, y no cuando ya se ha gastado. Si la semana ya ha empezado, el
  formulario explica que solo se pueden bajar límites, y si lo hizo después de gastar, la pantalla
  explica por qué esa semana no da experiencia.

- **Retos como un trato** (iteración 4): antes de aceptar, el hijo lee qué tiene que hacer, qué gana y
  que no hay vuelta atrás; el adulto ve en el formulario qué enseña cada tipo de reto. El progreso se
  explica en palabras («Llevas 30 de 50 monedas. Aún no lo tienes») con las cuentas del servidor.

- **Interfaz para niños de 8 a 12 años** (iteración 4, bloque 8): sale de un cuestionario con el autor y
  de una maqueta aprobada antes de tocar la app. Base común en `res/values/themes.xml`: azul de base y
  naranja de acento, con todos los textos a un contraste de al menos 4,5:1; **solo tema claro**, porque
  la maqueta se diseñó así y un tema oscuro mal cuidado es peor que no tenerlo; títulos y cifras en
  **Nunito** (redondeada, más cercana para niños; licencia SIL OFL en `licencias/Nunito-OFL.txt`, incluida solo con el grosor 800 y
  los caracteres latinos, 28 KB) y el texto corrido en la letra del sistema, que se lee mejor en tamaños
  pequeños; tarjetas blancas sin sombra con esquinas de 20 dp y botones de al menos 48 dp de alto. Todas
  las pantallas usan los estilos de texto del tema y medidas en `sp`, así que respetan el tamaño de letra
  que el usuario elija en Android. La barra superior es azul y se estira por detrás de la barra de estado
  (`Bordes`).
- **Chips en lugar de desplegables** (bloque 8): para elegir una cosa entre pocas (el hijo de un
  reto, el tipo de reto, la categoría de una recompensa o de un reto, la hucha de la paga) se
  enseñan todas las opciones a la vez, con el avatar o el icono, y se elige con un toque (`Chips`,
  estilo «filtro» de Material 3). Un desplegable esconde las opciones y en el móvil es más lento.
  Solo queda desplegable el día de la paga mensual (28 opciones).
- **La ardilla** (iteración 4): mascota original, en vectores (`drawable/ardilla_1` a `ardilla_5`, sin
  imágenes). Crece con el hijo: un dibujo por etapa educativa (`Ardilla.dibujo`), con su descripción para
  TalkBack. También es el icono de la app.

- **Pestañas sin fragmentos** (iteración 4): cada pestaña del hijo es una actividad, como el resto de la
  app, y `BarraHijo` las abre sin animación y sin apilarlas: debajo solo queda el Inicio, así que «atrás»
  vuelve al Inicio y desde él sale, como recomienda la guía de navegación de Android. Inicio, Tareas y Yo
  comparten `HijoViewModel`. La barra es blanca y sin elevación, porque la elevación de Material 3 la
  teñiría de azul.
- **Interfaz del adulto (propuesta B, «panel por hijo», 28 dic):** el adulto entra para ver cómo van sus
  hijos y hacer algo, así que cada pestaña empieza por eso, con el mismo estilo que las del hijo pero con menos
  explicaciones:
  - **Inicio:** sobre la cabecera azul, una tarjeta grande por hijo que se desliza de lado y se para de una en
    una (`AdaptadorPanelHijos`, `PagerSnapHelper`, con un puntito por tarjeta): su cara, nivel y etapa, su
    monedero, su hucha más avanzada que aún no ha llegado a la meta, un anillo con las tareas de hoy y un botón
    naranja «N tareas por revisar» (o verde «Todo revisado»); al tocarla se abre su ficha. La última tarjeta es
    «Añadir hijo». Debajo, lo que hay para celebrar y «Te esperan» (tareas por aprobar, compras por entregar y
    pagos en euros, cada uno con su botón). Las cuentas están en `Resumenes` (`huchaDestacada`, `hoy`,
    `porRevisar`), con sus pruebas.
  - **Tareas:** «Hoy», una tarjeta por hijo con sus tareas de hoy y una barra de lo que lleva, y en las
    entregadas los botones redondos de devolver (pide el motivo) y aprobar (con `Idempotency-Key`); «Todas»,
    la lista para cambiarlas o archivarlas. Abajo, Servicios, Préstamos y Bote común, y el botón flotante
    naranja «Nueva tarea».
  - **Tienda y ahorro:** arriba, solo si hay algo, las compras por entregar y el dinero que debe; luego los
    premios a la venta en cuadrícula de dos (al tocar uno se edita o se retira) y las **reglas del dinero** en
    tarjetas que se deslizan (interés de las huchas, premio por bloquear, espera de la lista de deseos e
    inflación), cada una con su valor en corto y la explicación larga para el lector de pantalla. Botón
    flotante «Nuevo premio».
  - **Familia:** el nombre de la familia y las caras de todos en la cabecera; una tarjeta por hijo (año de
    nacimiento, nivel y etapa; abre su ficha) con su botón «Vincular móvil», que da el código ahí mismo;
    añadir hijo e invitar adulto; los adultos, y los accesos al clan, los retos y el cuestionario.

  Las cuatro pestañas usan el mismo `Pestanas` que las del hijo, recuerdan lo último que cargaron y, en cuanto
  el Inicio tiene datos, `Precarga.adulto` carga las otras tres; así se abren ya con sus datos. Al recargar,
  «Hoy» no se rehace si nada ha cambiado (al rehacerla, la barra de avance salía vacía un instante; se vio
  grabando el cambio de pestaña a 60 fps).
- **Avatares de animales** (iteración 4): el hijo no sube fotos (privacidad del menor); elige uno de 8
  animales dibujados en vectores (`drawable/avatar_1` a `avatar_8`). Se guarda el código (`avatar-3`) en el
  campo `avatar` que ya tenía el contrato, así que no hizo falta tocar el servidor. Cada animal tiene su
  nombre para TalkBack y el elegido se marca con un anillo, no solo con color. El código de vinculación se
  enseña grande y en letra de ancho fijo para copiarlo sin confundir caracteres.
- **Guía de bienvenida sobre la pantalla real** (iteración 4): en lugar de unas diapositivas al empezar,
  que se olvidan, la ardilla explica la pantalla de verdad paso a paso: oscurece todo menos lo que señala
  (con un aro naranja, para no depender solo del contraste) y lo cuenta en un bocadillo con «Siguiente» y
  «Saltar». Sale una vez por miembro y móvil, y se puede repetir desde el menú. Está hecha sin librerías
  (`Guia`, una capa sobre la ventana): mientras está abierta TalkBack solo ve la guía y lee cada paso, «atrás»
  la cierra y no se anima si el móvil tiene las animaciones desactivadas. Si al entrar hay novedades que
  celebrar, la guía espera a que se cierre ese diálogo.
- **Pantallas vacías con la ardilla** (iteración 4): una lista vacía no es un error, es un momento para
  explicar qué hacer. `Vacio` sustituye a los textos sueltos con la ardilla (la de la etapa del hijo) y un
  bocadillo que dice qué se puede hacer.
- **Huchas como tarros, con planificación** (iteración 4): cada hucha es un tarro que se llena de bellotas
  (`Tarro`, dibujado con Canvas a partir de la maqueta; candado si está bloqueada). La ardilla dice cuándo lo
  llenará a su ritmo, que sale de la parte de la paga que va a esa hucha o, si no hay, de lo que ha metido
  de verdad en las últimas 4 semanas menos lo que ha sacado (`Ritmos`; el interés no cuenta, para que la
  estimación sea prudente). Al tocar el tarro, «¿Y si meto…?» deja probar otros ritmos con una barra: ver
  que meter un poco más acorta mucho la espera es la lección de planificación. Más allá de un año no se
  da fecha, porque desanima más que ayuda.
- **Tienda que enseña lo que cuesta** (iteración 4): cada recompensa lleva uno de 16 iconos dibujados para
  el proyecto (planos, con los colores de la ardilla), que elige el adulto al crearla; los de las plantillas
  antiguas se dibujan con el más parecido. Si no le llega, una barra enseña cuánto lleva y «Ahorrar para
  esto» crea una hucha con ese nombre, icono y precio como meta. El precio se traduce además a la tarea que
  más veces le han aprobado («Cuesta lo mismo que 3 veces «Hacer la cama»»), porque un niño entiende mejor el esfuerzo que
  los números (`CosteCompra`). Antes de pagar, una hoja que sube desde abajo (`HojaCompra`, 29 dic) lo
  enseña con dibujos en vez de un párrafo: el premio en grande con su precio, el montón de bellotas de ahora
  y el de después (el número baja hasta lo que le quedaría), una pegatina de color con una frase corta por
  cada aviso (coste de oportunidad: cuántas semanas más tarde llenaría su hucha más cercana y hacia qué
  fecha; su presupuesto, en rojo si se pasa; la inflación; el pack) y «¿Lo necesitas o solo te apetece?»
  con «¡Comprar!» y «Me lo pienso» (que lo apunta en su lista de deseos; si no puede, «Ahora no»).
- **Presupuesto con sobres y la ardilla** (iteración 4): cada partida es un sobre con el icono de su
  categoría y una barra verde, naranja desde el 80 % y roja al pasarse (el texto dice lo mismo, para no
  depender del color). El hijo planifica repartiendo su paga de la semana (la parte que no va sola a la
  hucha; sin paga, lo que tiene en el monedero) en sobres con − y +; lo que no reparte queda para ahorrar.
  La ardilla comenta el reparto (si se pasa de lo que tiene, si deja vacío un sobre en el que gastó la
  semana pasada o cuánto ahorrará), resume la semana («llevas 30 de 50; te quedan 4 días»), avisa en el
  sobre casi vacío y, al empezar la semana, cuenta cómo fue la anterior. Si se pasa, solo avisa, sin
  regañar: equivocarse con su dinero también enseña. Empezada la semana los sobres solo bajan (regla del
  servidor) y el + se apaga.
- **Arreglos de la revisión de usabilidad** (25 dic, tras hacer las capturas de la memoria; lista completa
  en `docs/memoria/capturas/README.md`):
  - La barra inferior no marca la pestaña nueva en la pantalla de origen; antes, al volver con «atrás», el
    Inicio seguía con otra pestaña marcada y pulsarla no hacía nada (`Pestanas`).
  - Números, Presupuesto y Retos de un hijo vistos por un adulto usan textos en tercera persona («Le
    quedan», «ha ganado») en vez de hablarle al niño (variantes `*_adulto` en `strings.xml`).
  - «Te falta 1 moneda» / «Te faltan 3 monedas» con plural (`Textos.faltan`).
  - El precio en tareas dice «Cuesta lo mismo que 4 veces…»: antes («= 4 veces…») parecía referirse a lo
    que falta.
  - Si la hucha tiene tan poco que el interés redondea a 0, se explica cuánto hace falta para que crezca
    (`Finanzas.minimoParaInteres`; 50 monedas con un 2 %) en vez de proyectar «35 → 35».
  - «Enviar a un hermano»: el botón va fijo abajo, siempre visible.
  - «Cerrar sesión» se confirma; al hijo se le avisa de que necesitará otro código.
  - «Te quedaría 1 moneda» / «Te quedarían 3 monedas» con plural (`Textos.quedarian`).
- **Hucha solidaria** (25 dic): con la mecánica desbloqueada, al crear una hucha el hijo puede marcar «Es
  para donar» y escribir la causa. La tarjeta dice «Para donar a: …» y su botón es «Donar» (sacar o cerrar
  pasa al menú de la tarjeta). Al donar ve cuántos euros son y que ya no serán suyos. En el Inicio del adulto
  aparece «Lucía dona 0,50 €» con «Entregada», que pregunta si la familia pone lo mismo («Poner lo mismo» o
  «Solo lo suyo»).
- **Lista de deseos** (25 dic): si le llega para algo, junto a «Comprar» aparece «Pensármelo», que lo apunta en
  su lista; en la hoja de compra es el botón «Me lo pienso». Mientras espera, la tarjeta dice hasta cuándo y
  «Comprar» está apagado; pasada la espera pregunta «¿Lo sigues queriendo?» con «Ya no lo quiero», que le
  dice cuántas monedas conserva. El adulto elige la espera (1-7 días) en su Tienda.
- **Adelanto de paga** (25 dic): en «Yo», «Pedir un adelanto» explica qué es un préstamo y la comisión, dice
  cuánto puede pedir (la mitad de su paga) y, mientras escribe, «Recibes 8 ahora y el lunes te quitan 9: cobrarás
  11 en vez de 20» (`Adelantos`, las mismas cuentas que el servidor). Antes de pedirlo pregunta si
  puede esperar («esperar te sale gratis»). El adulto lo aprueba o rechaza en su Inicio.
- **Suscripciones** (25 dic): en la tienda, las recompensas semanales se ven como «5 monedas/semana · unas 22 al
  mes y 260 al año». «Suscribirme» abre la misma hoja que al comprar (`HojaCompra`): tres montones que crecen, «Cada semana → Al
  mes → Al año», una pegatina «Se paga solo cada lunes» y, si ya tiene otras, cuánto suman todas;
  al suscribirse, la hoja dice «¡Ya estás suscrito!» con tres pegatinas (próximo cobro, lo pagado hoy y lo que
  serán en un año, y que se puede dar de baja) y un solo botón;
  la tarjeta dice el próximo cobro y lo pagado, con «Darme de baja» (también en la hoja: «Lo que te ahorras» a la
  semana, al mes y al año en verde, que lo de esta semana ya está pagado y, si lleva varias, lo pagado hasta hoy) (y «Reactivar» si se pausó por falta de
  saldo). El adulto marca la casilla «Suscripción» al crear o editar la recompensa (`Suscripciones`: las mismas
  cuentas que el servidor).
- **Mis servicios** (25 dic): en «Yo», el hijo ofrece un servicio con su precio (el campo le recuerda cuánto le
  paga su tarea habitual, para comparar), ve lo que le han contratado y pulsa «¡Hecho!». El adulto entra desde
  Tareas en «Servicios que ofrecen tus hijos» para contratar, y paga desde ahí o desde los pendientes del Inicio.
- **Oferta y demanda** (25 dic): el adulto puede poner las unidades disponibles de una recompensa (el campo explica
  la regla). Cuando quedan 2 o menos, el hijo con la mecánica lo ve: «¡Solo quedan 2! Como quedan pocas, cuesta
  un 20 % más (normalmente 10). Si esperas a que repongan, volverá a su precio».
- **Comparar precios** (25 dic): el adulto puede añadir un pack a una recompensa («5 por 12»). El hijo con la
  mecánica lo ve en la tarjeta con el precio por unidad («2,4 cada uno: ahorras 3 frente a comprarlos sueltos», o
  «¡Ojo! Sale más caro»), elige al comprar entre una unidad o el pack, y la pausa le pregunta si va a usar las 5.
  Arriba de la tienda tiene el reto del día «¿cuál sale más barato?»: al responder le explica el truco (dividir el
  precio entre las unidades) y, si acierta, gana 10 puntos (`Packs`, con su prueba).
- **Bote común** (25 dic): el adulto lo crea desde Tareas («Bote común (impuesto sobre tareas)»): para qué es,
  qué porcentaje se retiene de cada tarea y una meta. El hijo con la mecánica lo abre desde Yo y ve «de cada tarea
  que te pagan, el 10 % va al bote: de una tarea de 10, 1 moneda», la barra hasta la meta, quién ha aportado y en
  qué se ha gastado. Solo el adulto lo gasta (`BoteActivity`, `BoteViewModel`).
- **Préstamos entre hermanos** (26 dic): desde Yo, el hijo pide prestado a un hermano. Elige cantidad, intereses y
  días, y un resumen le dice en vivo «devolverás 22 monedas el 2 de enero: un 10 % más». El hermano lo acepta o lo
  rechaza (sabiendo que no podrá usar esas monedas mientras tanto) y el adulto lo aprueba desde los pendientes del
  Inicio o desde Tareas. Cada uno ve lo que debe y lo que le deben, y quien lo pidió puede devolverlo antes
  (`PrestamosActivity`, `PrestamosViewModel`).
- **Avisos sin Firebase** (26 dic): `AvisosWorker` (WorkManager, cada 15 minutos y solo con red) pregunta a
  `GET /avisos` qué ha pasado desde la última vez y enseña una notificación local por cada aviso nuevo
  («Te han llegado 20 monedas: Regar las plantas», «Lucía ha hecho «Poner la mesa»: revísala»). Recuerda las
  últimas 100 claves para no repetir y lleva la cuenta por miembro. En Android 13 o superior pide el permiso de
  notificaciones una sola vez, al entrar (`PermisoAvisos`). Sin servicios de terceros: a cambio, el aviso puede
  tardar hasta 15 minutos (`Avisos`, con su prueba).
- **Revisión** (25 dic): la hucha solidaria enseña la última donación («tus padres pusieron otros 0,50 €: en
  total, 1,00 €» o «aún tienen que entregarla»), y los textos con cantidades ya no fallan en singular («Te
  queda: 1 moneda»).
- **Palabras con «?»** (26 dic): las palabras de dinero que un niño puede no entender (interés, inflación,
  comisión, préstamo, impuesto, suscripción, precio por unidad, coste de oportunidad... 30 en total) salen subrayadas con un «?» detrás
  en las explicaciones, las tarjetas y los diálogos. Al tocarlas se abre qué significan, con palabras sencillas y
  un ejemplo en monedas («Con 100 monedas al 10 %: primero 110, luego 121, luego 133…»). Solo se marca la primera
  vez que sale cada palabra, para no llenar el texto de «?»; fuera de la palabra, tocar la tarjeta sigue haciendo
  lo de siempre. Todas juntas, en orden alfabético, están en el **Diccionario del dinero** (Yo y el menú ⋮, también
  para el adulto). La búsqueda está en `datos/Glosario` (con su prueba) y la parte visual en `ui/Ayuda` y
  `GlosarioActivity`; no necesita el servidor.
  Los textos fijos de cada pantalla (los del layout) también se marcan: `TfgApp` recorre al abrir cada
  pantalla sus textos largos (sin botones, campos ni listas) con `Ayuda.marcarPantalla`.
- **Lecciones de la ardilla** (`LeccionActivity`, `Lecciones`, contenido en `res/values/lecciones.xml`): al
  desbloquearse una mecánica, después de celebrarlo, la ardilla la explica en tres pasos y hace una pregunta
  rápida con tres respuestas (al fallar se tacha la respuesta y se puede volver a probar; al acertar sale la
  explicación). Hay una por cada una de las 20 mecánicas; salen una vez por miembro y móvil y se repasan
  en **Aprende** (botón destacado en Yo, `AprendeActivity`). No necesitan el servidor.
- **Vídeos de Aprende** (`AprendeActivity`, `AprendeViewModel`, `VideoActivity`): vídeos cortos de YouTube en
  español sobre cada concepto, con una pregunta. El hijo ve los de lo que ya ha desbloqueado y los que le
  recomiendan (primero); el vídeo se ve dentro de la app con `youtube-nocookie.com` (sin cookies de
  seguimiento, sin vídeos sugeridos al acabar) en un `WebView` 16:9, y debajo la pregunta: al fallar se tacha
  la respuesta, al acertar por primera vez gana 10 puntos y se entregan solas sus tareas de ver ese vídeo
  (en la lista de tareas el botón dice «Ver el vídeo» en vez de «Hecha»). El adulto entra desde el menú
  («Aprende: vídeos»): ve todos, los oculta, los recomienda a un hijo, los pone como tarea o añade los suyos
  (tema, enlace, título y pregunta opcional). Desde una lección, «Ver un vídeo» abre los de esa mecánica.
- **Personalizar** (RF-42, `PersonalizarActivity`, `PersonalizarViewModel`, `Adornos`): desde Yo, el hijo elige
  color, marco, título y emblema entre los que ha ganado al subir de nivel o con sus logros; lo bloqueado sale
  apagado con un candado y al tocarlo dice cómo se consigue. Se ve en la cabecera de Yo (barra, cabecera,
  círculo y barra de nivel del color elegido; marco alrededor de la ardilla; emblema en una chapa; título bajo
  el nombre) y, en el inicio del adulto, el marco y el emblema junto al avatar de cada hijo. El servidor guarda
  solo códigos: los colores (todos con contraste 4,5:1 con el blanco), marcos y emojis están en `Adornos`.
- **Arreglos de la evaluación heurística** (26 dic, ver `docs/memoria/evaluacion-heuristica.md`): iconos propios
  de un solo color en Yo y Tareas (adelanto, préstamos, servicios, bote) y en las notificaciones; libro para el
  Diccionario (el «?» es del Cuestionario); «Lo que aprende: …» en la ficha del hijo y en las novedades sin
  repetir el nombre; el pack no se ofrece si no quedan unidades para él; «10 %» con un espacio que no se parte
  (`Finanzas.PORCENTAJE`); errores del servidor sin códigos («Algo ha fallado en el servidor. Prueba otra vez
  dentro de un rato.»); textos de presupuesto, servicios y préstamos corregidos.
- **Bellotas y el montón del monedero** (28 dic): la moneda de la app es la bellota (icono `ic_bellota`, textos
  y «Moneda» en el Diccionario, que explica que las bellotas son como el dinero). En el Inicio, la cabecera dice
  cuántas tiene con el logo de la bellota al lado. En Tienda y Huchas el monedero es la misma tarjeta
  (`monedero.xml`, `Monedero`; en la Tienda, con «Cambiar por euros»): un montón de bellotas que crece con lo que
  tiene para gastar, las bellotas y lo que valen en euros. Hay 22 dibujos (`monton_01` … `monton_22`, `Monton`),
  con rangos cortos al principio para que cada bellota se note (0, 1, 2… 5, 6-7, 8-9…, 25-29… «80 o más»); son
  propios y se generan con `herramientas/montones.py`: cada uno tiene tantas bellotas como el principio de su
  rango, y las que ya estaban no se mueven. Cuando pasa a un montón más grande, da un salto; si gasta, cambia sin más.
- **Estética del bloque 2** (28 dic):
  - **Palabras con «?»** (`Ayuda`): la palabra va resaltada en naranja claro y en negrita (`Ayuda.Resalte`),
    sin subrayado de enlace, con un «?» naranja detrás (`ic_ayuda_palabra`). Al tocarla, la ardilla la explica
    en una hoja que sube desde abajo (`hoja_palabra.xml`), con el ejemplo en bellotas y el botón al diccionario.
  - **Diccionario** (`GlosarioActivity`): buscador sin tildes ni mayúsculas (también busca en la explicación) y
    una ficha por palabra con su inicial en un círculo de color y el ejemplo en un recuadro con una bellota.
  - **Felicitaciones con motivo:** desde «Para celebrar», la app del adulto guarda por qué felicita («Has llenado
    tu hucha «Bici»», V24) y el hijo lo ve en el Inicio y en «Yo»: «Has llenado tu hucha «Bici» y Mamá te ha
    felicitado así: «…»».
  - **Mis logros** (`AdaptadorLogros`): rejilla de medallas con el color de su área (ganar y gastar, ahorrar y
    planear, hacer crecer el dinero, pensar en los demás) y su dibujo; las que faltan, en gris con candado y cómo
    conseguirlas. Arriba, cuántas medallas tiene de todas.
  - **Mis números** para niños: «8 de cada 10» en vez de porcentajes, una frase por fila («6 de cada 10 bellotas
    que has ganado») e iconos en cada ingreso y gasto. Lo que sale sin categoría se nombra por su origen
    («Enviadas a hermanos», «Donaciones», «Impuestos de la familia»…): ya no hay «Sin categoría».
  - **«Cómo van mis bellotas»** (antes «Mis números», en el hijo): en vez de la gráfica de barras, una fila de
    montones de bellotas, uno por semana (o día, o mes), con lo que tenía entre monedero y huchas; el último
    («Esta semana») va elegido y, al tocar otro, se dice cuánto había en cada sitio. El adulto sigue viendo las barras.
  - **De dónde salen tus puntos** (Mis logros), resumido por tipo con icono: «Tareas hechas: 6 veces, +30
    puntos», «Medallas conseguidas: 5 medallas, +90 puntos»… El servidor ya no devuelve códigos internos
    (RETO_SUPERADO, PRESUPUESTO_CUMPLIDO) como descripción de los puntos.
  - **En la familia** (Mis logros, `AdaptadorHitos`): cada logro que alguien tiene, con su medalla y la cara de
    cada hermano; en color y con un tic quien ya lo tiene, en gris quien aún no («La tienen 1 de 2», «¡La tenéis
    todos!»). Arriba, «Entre todos tenéis 6 medallas»: sin puntos ni clasificación. Cada fila lleva la etiqueta
    de su tipo (el color de la medalla) y, al tocarla, la pantalla sube a esa medalla en la rejilla y la hace botar.
- **Pantallas del hijo más visuales (bloque 3 de las mejoras del 28 dic):**
  - Inicio: cada hucha con su tarro pequeño lleno según lo que lleva (`item_hucha_inicio.xml`); con una sola,
    al lado va «40 de 100 bellotas / Te faltan 60 bellotas».
  - Tareas: cada tarea con su dibujo según las palabras del título (`IconoTarea`: cama, mascota, mesa, platos,
    basura, plantas, ropa, deberes, compra, ordenar; si no, el tic) y su estado con icono y color (reloj
    naranja si espera revisión, tic verde si está cobrada). «¡Hecha!» va debajo, para que las filas sean iguales.
  - Retos dentro de Tareas, sin cambiar de pantalla: solo el de esta semana; «Ver N retos más» despliega ahí
    mismo los de las semanas siguientes («empieza el lunes 4/1») y «Ver menos» los recoge. Los propuestos se
    aceptan desde la tarjeta. Junto a «Tus retos», «Historial» despliega los pasados con la misma tarjeta en
    otro tono (verde oscuro si se consiguió, gris pizarra si no).
- **Presupuesto con bellotas (bloque 5):** los «sobres» pasan a ser **apartados**. Al repartir, arriba está el
  montón de la paga (`PilaBellotas`, una bellota por bellota hasta 15, en pirámide), que baja con cada + y sube con
  cada −; cada apartado tiene su icono y sus bellotas apiladas, y la bellota nueva cae encima. En la pantalla, «Lo
  que te queda esta semana» enseña un montón por apartado con lo que le queda (baja al gastar) y, al final, lo que
  sobró de la paga para ahorrar. Tocar un montón hace saltar sus bellotas.
- **Sonidos (estilo madera):** `herramientas/sonidos.py` sintetiza los seis sonidos de `res/raw` (marimba,
  toques de madera, bellotas y aplausos de ruido filtrado; sin grabaciones ni licencias de terceros) y `Sonidos`
  los carga una vez en un `SoundPool`. Toque de madera en los botones rellenos y nota corta en los chips (lo pone
  `Pantalla`, la base de todas las actividades, al levantar el dedo sobre ellos, sin tocar cada botón); bellotas
  que caen al comprar, aportar, transferir, al llegar al tarro al marcar una tarea, al crecer el monedero y al
  tocar tarros y montones; nota al tocar la ardilla, las reacciones y los iconos de tareas; arpegio en logros,
  niveles, lecciones y vídeos acertados; un aplauso corto (1,5 s, con un «¡ding!» de marimba) al marcar una
  tarea como hecha, cuando sale el confeti de la ardilla; en las felicitaciones, la megahucha llena y las celebraciones grandes,
  una fiesta de 2,8 s que va con el confeti de la pantalla: el «pum» de un cañón de confeti, los papelitos
  cayendo, la fanfarria, aplausos fuertes y dos silbidos de alegría (con una compresión suave para que el
  golpe del principio no apague lo demás). El adulto también la oye, con confeti, al enviar una felicitación. Cada felicitación se celebra una sola
  vez: la última celebrada se guarda en las preferencias, así que girar el móvil (que vuelve a crear la
  pantalla) o volver a abrir la app no repite la fiesta. Solo suenan con el timbre en modo normal y con «Sonidos» marcado en el menú ⋮.
- **Todo responde al tocarlo:** los botones, los chips y las filas de accesos se hunden un poco al pulsarlos y
  vuelven con un rebote (`animator/pulsar.xml` y `pulsar_suave.xml`, puestos en los estilos del tema: `Boton.*`,
  `Pastilla`, `FilaAcceso`, `Tarjeta`); como es un `stateListAnimator`, Android lo quita solo si el móvil tiene las
  animaciones desactivadas. Los iconos de las tareas aparecen con un saltito escalonado al abrir la lista, se
  menean al tocarlos y botan cuando la tarea cambia de estado (`Animar`).
- **Cambiar de pestaña sin saltos:** en cuanto el Inicio tiene sus datos, `Precarga` carga en segundo plano
  la Tienda y las Huchas, y cada pantalla recuerda lo último que cargó; así una pestaña se abre ya con sus
  datos en vez de vacía y apareciendo a trozos. Si aún no hay datos, `Animar.revelar` lo enseña todo junto
  de una vez. El circulito de «cargando» solo sale si la carga tarda más de 0,6 s o si se tira de la pantalla
  (`Refresco`), y las pestañas se abren y cierran sin animación también en Android 14 o más. Cada pantalla trae su
  propia barra inferior y Material 1.12 coloca el icono y la píldora en un segundo paso, así que el primer
  fotograma salía con todos los iconos unos píxeles más arriba y sin píldora (un saltito de todos a la vez).
  `Pestanas.preparar`, antes del primer dibujo, le pide que lo coloque ya (`setItemActiveIndicatorWidth`) y
  repite la colocación sin dibujar ese fotograma (sigue viéndose la pantalla anterior, con la barra igual) y, ya colocada, la píldora de la pestaña nueva crece desde el centro y su icono da un botecito.
- **El Clan (bloque 7), como el chat de la familia:** «El clan: muro y megahucha», en Yo (hijo) y en Familia
  (adulto), abre `ClanActivity`. Arriba, fija, la tira de la **megahucha**: un tarro pequeño, lo que lleva sobre la
  meta y una barra con lo que ha puesto cada uno en su color (`BarraAportes`, `ColoresMiembro`); al tocarla sale el
  detalle (quién ha puesto cuánto y lo que falta). El hijo aporta desde su monedero (el diálogo dice cuántas bellotas
  le quedarían; con `Idempotency-Key`) y, cuando se llena, salen aplausos, confeti y el aviso del logro «En equipo».
  El adulto la crea, cambia el nombre o la meta y la usa (se gastan sus bellotas y se cierra; vacía no se puede usar).
  En medio, el **muro** como un chat (`AdaptadorMuro`): del más antiguo arriba al más nuevo abajo, con un separador por
  día; lo propio a la derecha en burbuja azul, lo de los demás a la izquierda con su cara y su nombre en su color, y los
  avisos automáticos (logros, aportaciones, megahucha llena) en el centro. Al tocar un mensaje salen las cuatro
  reacciones fijas (👏 ❤️ 😄 💪; la propia va resaltada y tocarla otra vez la quita) y la papelera, que sale en lo
  propio y, para un adulto, en todo; mantener pulsado un mensaje que se puede borrar pide confirmación para
  borrarlo, como en cualquier chat (si no se puede, abre las reacciones); debajo de cada mensaje se ven las
  reacciones que tiene. Abajo, fijos, las frases
  hechas de un toque para los pequeños y el campo para un texto propio de hasta 140 caracteres (`ClanViewModel`).
- **Vídeos, llave de su mecánica (bloque 6):** las pantallas de «Yo» con mecánica (presupuesto, transferencias,
  adelanto, servicios, préstamos y bote) ya desbloqueadas por nivel no se abren hasta ver uno de sus vídeos y acertar
  la pregunta (o verlo, si no tiene): su botón lleva el icono de vídeo y abre el vídeo; al acertar, «Abrir «…»»
  (`Llaves`, `VideoActivity.abrirLlave`). Las pestañas de abajo no llevan llave, y sin vídeos visibles se abre sin
  más. Es una regla de la app (el servidor sigue desbloqueando por nivel). **La pregunta sale sola al acabar el
  vídeo**: el reproductor avisa con los mensajes de la API de iframes de YouTube (`enablejsapi=1`, sin cargar su
  script de youtube.com) a un `@JavascriptInterface` que solo enseña la pregunta; si en 10 s no responde, sale «Ya lo
  he visto». **Vídeos pendientes** (llaves de pantallas ya desbloqueadas y recomendados sin pasar): círculo naranja
  con su número en la pestaña Yo, círculo blanco en el botón Aprende y tarjeta «Vídeo para abrir «…»» en Inicio.
- **Tienda: cada premio en una tarea distinta (bloque 5):** «Cuesta lo mismo que N veces «…»» ya no usa siempre la
  tarea que más hace: cada premio se compara con una de sus tareas distintas (las aprobadas y las de esta semana,
  `CosteCompra.tareasDistintas`), sin repetir mientras haya tareas, y el reparto cambia cada día
  (`CosteCompra.tareaDeCadaPremio`, barajado con el día como semilla: igual al recargar, distinto mañana).
- **Sin datos falsos al cambiar de pestaña:** cada pestaña del hijo (Inicio, Tareas, Yo, Tienda, Huchas, y
  Personalizar) arranca con lo último que cargó para ese miembro mientras recarga (`HijoViewModel` y
  `ModeloBase.recordar/recordado`); antes, al abrir Yo salía «nivel 1» y en Tienda o Huchas «0 bellotas» un momento.
  La primera vez, el monedero y el interés no se enseñan hasta que llegan los datos.
- **Ardilla animada (bloque 4):** al marcar una tarea como hecha, `LanzaBellotas` enseña una tarjeta en el centro
  donde la ardilla salta y lanza las bellotas (una por cada una de recompensa, hasta 6) en arco a un tarro que se
  llena y bota; al final, confeti y «Cuando la revisen, +5 bellotas para ti» (aún no son suyas: falta que un
  adulto la apruebe). Se quita sola o al tocarla. Además, `ArdillaViva` hace que la ardilla de Inicio, de Yo y de
  los bocadillos dé un saltito cada 8 s y salte al tocarla. Sin animaciones continuas (gastarían batería y
  redibujarían la pantalla sin parar) y nada si el móvil tiene las animaciones desactivadas.
  Al tocar un tarro, sus bellotas botan en ola (`Tarro.agitar`; en Huchas el simulador se abre justo después) y,
  al tocar un montón (monedero, «Cómo van mis bellotas»), se aplasta y unas bellotas saltan y vuelven a caer
  (`SaltanBellotas`). En Inicio y Yo el círculo es un marco aparte, para que al saltar se mueva solo la ardilla.
  - Retos por aceptar: círculo naranja con su número sobre la pestaña Tareas (en todas las pestañas,
    `BarraHijo.avisarRetos`) y en «Ver N retos más» si entre los que no se ven hay alguno por aceptar.
  - Huchas: menos texto (el interés en una línea) y bloquear en su propio botón con candado; el diálogo explica
    «¿Por qué merece la pena?». Tocar la hucha solo cambia su nombre o su meta.
- **Tutorial completo y lecciones más largas (tras la prueba con una familia):**
  - Inicio del hijo y del adulto: un recorrido de 8-9 pasos que señala cada pestaña y explica lo que hay dentro.
    Además, cada pantalla (Tareas, Tienda, Huchas, Yo, Retos, Clan, Aprende, Familia, la ficha del hijo…) tiene su
    propia guía corta la primera vez (`Pantalla.pasosGuia` y `guiaTrasCargar`) y «Ver la guía» en el menú ⋮.
    Se corrigieron las frases que no cuadraban (los retos ya no están en «Yo», sino en Tareas).
  - Lección al desbloquear una mecánica: palabra nueva y su definición, cuatro pasos con ejemplos en bellotas,
    el vídeo curado del tema dentro de la app (se puede saltar) y la pregunta. `lecciones.xml` admite cualquier
    número de pasos (`Lecciones.pasos`, `pregunta`, `correcta`, `explicacion`).
  - Aprende, por niveles: una sección «Nivel N» con los temas que se abren en él y sus vídeos; al hijo, los que le
    recomiendan van antes. En Inicio del adulto, la tarjeta «Aprende con tus hijos» lleva a los vídeos.
  - «Nueva tarea» y «Nuevo premio» abren una hoja (`HojaNueva`) con «Haz la tuya» / «Crea el tuyo» y las ya
    hechas por grupos; desaparece el botón aparte «Desde plantilla», que no se entendía.
  - Los vídeos se pueden ver a pantalla completa (en horizontal, sin barras; «atrás» vuelve).
- **Aprende en filas y atajos en el Inicio del adulto.** Tras probarlo, la tarjeta naranja del Inicio se
  confundía con los mensajes de la ardilla y las cabeceras «Nivel N» parecían un vídeo más:
  - El Inicio del adulto tiene una fila de **atajos** (Vídeos, Retos, El clan, Diccionario), con el mismo
    estilo que los accesos de Familia.
  - Aprende pinta **una fila deslizable por nivel** (`AdaptadorFilasVideos`, dentro de un `ConcatAdapter`
    con la cabecera y las lecciones), con la **portada real** de cada vídeo (`Miniaturas`: la imagen fija
    de `i.ytimg.com` con OkHttp y caché en memoria; solo la imagen, sin cookies ni reproductor) y una
    etiqueta encima (Para ti, Acertado, Falta la pregunta, Oculto). El adulto tiene «Opciones» en cada
    vídeo o mantiene pulsado.

- **Arreglos tras probarla con una familia (31 dic): Ardi y la guía.**
  - La guía del Inicio empieza con la **presentación de Ardi** (`vista_presentacion.xml`): la ardilla en
    grande dice quién es y para qué sirve la app, con un texto para el adulto y otro para el hijo
    (`Pantalla.presentacionGuia`).
  - «Saltar» pasa a ser **«Cerrar guía»**, porque parecía que saltaba solo un paso. Si se cierra en los
    primeros 5 segundos (casi siempre sin querer), Ardi pregunta «¿Volvemos?»; al cerrarla sin acabar,
    recuerda que se puede ver otra vez desde ⋮ → Ver la guía. El contador pasa a «1/9» (TalkBack lee
    «Paso 1 de 9»).
  - Textos de la guía del hijo sin palabras técnicas sin explicar: «experiencia» pasa a «puntos para subir
    de nivel», el interés se explica con palabras sencillas y se quita «coste de oportunidad». También
    «Dar de alta a un hijo» en vez de «Añadir hijo», «Míralo» en vez de «Velo» y «Lecciones de Ardi».
  - Al tocar a la ardilla suena un **mordisquito** a una bellota (`mordisco.wav`, sintetizado en
    `herramientas/sonidos.py` como los demás) en vez de la nota aguda.

- **Bellotas con su logo y su valor en euros (31 dic).**
  - `Cambio` guarda en el móvil cuántas bellotas vale un euro en la familia (se refresca al abrir el
    Inicio), así cualquier campo puede enseñar los euros al momento.
  - `CampoEuros` en todos los campos donde se escriben bellotas (precio, recompensa, meta, paga, ajuste,
    megahucha, transferir, adelanto, préstamo, servicio y el diálogo de cantidad): llevan la bellota y,
    para el **adulto**, un campo en euros al lado enlazado (escribe en el que quiera y el otro se rellena
    solo); para el **hijo**, «= 2,50 €» dentro del campo mientras escribe. Las conversiones están en
    `Finanzas.eurosAproximados` y `Finanzas.monedasDeEuros`, con pruebas.
  - `LogoBellota`: la bellota junto a los números que son bellotas («+3», «40 / 100», «−5») y en los
    botones que las mueven (Meter, Sacar, Donar, Aportar, Enviar). Las tarjetas lo piden con
    `cifraBellotas` y `botonesBellota`.
  - Cada hucha y la megahucha dicen lo que valen en euros («Vale 4,00 € de 10,00 €»).

- **Huchas personalizables y fáciles de eliminar; ojito en la contraseña (31 dic).**
  - Al crear o cambiar una hucha, «Personalízala»: un tarro de muestra, una fila de colores para la tapa y
    otra de dibujos (emoji). Se guarda en el campo `icono` que ya tenía la hucha en la API («📚:verde»,
    `EstiloHucha`), así que no hace falta tocar el servidor; `Tarro.estilo` pinta la tapa del color
    elegido y el dibujo como una etiqueta en el cristal, en Huchas y en el Inicio del hijo.
  - «Eliminar hucha» (antes escondido como «Cerrar hucha» dentro de «Sacar») sale en rojo en el diálogo
    de la hucha, con el aviso de que las bellotas vuelven al monedero (y de que se pierde el premio si
    está bloqueada).
  - Ojito para ver la contraseña al entrar y al registrarse (`endIconMode="password_toggle"`).

- **Aprende al compás del nivel del hijo (31 dic).**
  - Dos pestañas para el hijo: «Vídeos» y «Lecciones de Ardi» (antes las lecciones quedaban al final y
    parecían información, no una sección).
  - Las filas «Nivel N» solo llevan lo que corresponde a su nivel. Lo que sus padres le han abierto antes
    de tiempo va en una fila aparte («Te lo han abierto antes tus padres»): antes a una niña de nivel 2 le
    salía «Nivel 5».
  - Debajo, los próximos niveles (hasta 3) en gris y con candado, con lo que se abre en cada uno («Se abre
    en el nivel 3: Hucha solidaria»). No hay niveles 4 ni 9 porque ninguna mecánica se abre en ellos.

- **Puntos de nivel a la vista (31 dic).**
  - Icono propio para los puntos de nivel: una estrella en un círculo azul (`ic_xp`), para no confundirlos con
    las bellotas. Sale en el Inicio, en la ficha del hijo, en «Mi nivel y logros» y en el acceso desde Yo.
  - **Aviso flotante «+10 puntos de nivel»** con el motivo («Tarea: hacer la cama») cuando ha ganado puntos desde la
    última vez, y la barra de nivel crece poco a poco. También al completar una lección de Ardi (+15).
  - **«Mi nivel y logros»**: qué se abre en el siguiente nivel y una tarjeta con cómo se gana cada punto.
  - **Cada logro dice lo que da** (+50 con la estrella y, si los padres lo han puesto, +5 bellotas) y por dónde
    va («Llevas 3 de 10»). Los que faltan siguen en gris con candado.
  - **Premio por logro** en las reglas del dinero del adulto: nada, 2, 5, 10 o 20 bellotas por logro, pagadas por
    los padres como una tarea.

- **Ficha del hijo más completa (31 dic).**
  - Primero lo del día a día:
    - las tareas de hoy («10 de 14 hechas», con la barra y cada tarea hecha, por revisar o sin hacer);
    - el monedero, en bellotas y en euros, con lo último que ha entrado y salido;
    - cada hucha con su tarro y su meta.
  - Después, el nivel con sus medallas, la paga y los ajustes.
  - Las mecánicas abiertas llevan un visto; las cerradas, un candado gris.
  - En el panel del adulto, el anillo dice «Tareas hechas hoy» en vez de «Hoy».
  - En toda la app, una tarjeta que se puede tocar entera lleva una flecha a la derecha.

- **Caja de impuestos y bellotas respaldadas (31 dic, V28).**
  - El «bote común» se llama ahora **«Caja de impuestos»** en todos los textos y guías (en el código sigue
    siendo `Bote*`). La megahucha queda para los gastos comunes y los planes de la familia.
  - **Bellotas respaldadas:** mientras la megahucha no está llena, el adulto tiene el botón «Poner». Las bellotas
    salen del banco de la familia, respaldadas por el dinero de los padres, y en la lista de quién ha aportado
    salen como «Mamá: 50 respaldadas». Usarla y cambiarla pasan a la ventana que se abre al tocar la tira.
  - Debajo del tarro: «Respaldo: 2,50 € de 5 €». Al tocar «Respaldo» se abre su entrada del diccionario, que
    explica que cada bellota vale dinero de verdad que ponen los padres.

- **Mis plantillas y premios más claros (31 dic, V28).**
  - Las hojas de «Nueva tarea» y «Nuevo premio» tienen un botón **«Editar»**. Con él, al tocar una plantilla se
    cambia su nombre y su precio (en euros si es dinero real) o se quita. Si es de las que vienen con la app, el
    cambio solo lo ve esa familia.
  - Para añadir una plantilla propia, se crea la tarea o el premio a mano y se marca «Guardar también en mis
    plantillas». Las tareas propias salen en el grupo «Mis plantillas».
  - **Al usar una plantilla de premio** solo se piden el nombre y el precio, con una cabecera con su dibujo y su
    tipo; el tipo, la categoría y el dibujo ya vienen.
  - **Diálogo de premio rediseñado:**
    - los tipos van uno debajo de otro y con su explicación; «Regalo» pasa a llamarse **«Objeto»**;
    - las unidades, el pack y la suscripción van plegados en **«Opciones avanzadas»**;
    - el pack lleva un ejemplo y sus campos van uno debajo de otro, para que no se corten.
  - En la tienda del hijo, «Quedan 1» pasa a «Queda 1 en la tienda».

## Limitaciones conocidas

- Las tareas no se editan desde la app (sí en la API: `PATCH`); se archivan y se crean de nuevo.
  Tampoco hay en la app historial de precios, invitación de otros adultos ni baja de miembros.
- No hay notificaciones: los datos se actualizan al abrir la app, al deslizar hacia abajo o con
  el menú *Actualizar*.
- La interfaz se está rehaciendo por partes (iteración 4, bloque 8): ya están la base visual, las
  pestañas del hijo y el inicio del adulto, la guía de bienvenida, las pantallas vacías, los tarros y
  las celebraciones, la tienda y el presupuesto con sobres.
- En el emulador, el arranque en frío de la versión de depuración tarda unos 5 s (igual que antes del
  bloque 8); queda por medir en un móvil real con la versión firmada.
