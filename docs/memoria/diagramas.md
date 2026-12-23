# Diagramas para la memoria (BORRADOR)

Diagramas en [Mermaid](https://mermaid.js.org): GitHub los dibuja al ver este archivo. Para la memoria,
exportarlos como SVG o PNG con <https://mermaid.live> (pegar el bloque ▸ *Actions* ▸ *PNG/SVG*) o con
`npx @mermaid-js/mermaid-cli -i diagramas.md -o figuras/`. Revisar los textos antes de usarlos.

## 1. Arquitectura general

```mermaid
flowchart LR
    subgraph Moviles["Móviles de la familia (Android 8+)"]
        A["App del adulto<br/>Java + XML, MVVM"]
        H["App del hijo<br/>misma app, otro rol"]
    end
    subgraph Servidor["Servidor (Docker Compose, UE)"]
        C["Caddy<br/>HTTPS (Let's Encrypt)"]
        B["Backend Spring Boot 4<br/>Java 21, API REST /api/v1"]
        D[("PostgreSQL 16<br/>libro de movimientos,<br/>disparadores de saldo")]
    end
    A -- "HTTPS + JWT" --> C
    H -- "HTTPS + JWT" --> C
    C --> B
    B -- "JDBC / JPA,<br/>Flyway" --> D
```

## 2. Capas del backend (paquetes por funcionalidad)

```mermaid
flowchart TB
    subgraph Web["Entrada"]
        F["Filtro JWT + ComprobadorFamilia<br/>(404 si la familia no es la del token)"]
        CT["Controladores REST<br/>(un método = un operationId del contrato)"]
    end
    subgraph Dominio["Servicios por funcionalidad"]
        S1["familia · acceso"]
        S2["tareas · tienda"]
        S3["cuentas (ServicioLibro)"]
        S4["reglas: paga, interés, inflación"]
        S5["presupuesto · retos · progreso · cuestionarios"]
    end
    T["Tareas programadas<br/>(liquidar paga, interés, inflación,<br/>cerrar presupuestos)"]
    BD[("PostgreSQL")]
    F --> CT --> S1 & S2 & S5
    S2 --> S3
    S4 --> S3
    T --> S4 & S5
    S3 -- "único que inserta movimientos" --> BD
    S1 & S5 --> BD
```

## 3. Despliegue

```mermaid
flowchart LR
    Dev["PC de desarrollo"] -- "git push / PR" --> GH["GitHub<br/>CI: pruebas backend + app,<br/>imagen Docker, APK firmado"]
    GH -- "git pull" --> EC2
    subgraph EC2["AWS EC2 (Ubuntu, 2 GB)"]
        Caddy["caddy :443"] --> Back["backend :8080"] --> PG[("postgres :5432<br/>volumen «datos»")]
        Cron["cron: pg_dump diario"] --> PG
    end
    Fam["Móviles de las familias<br/>(APK firmado)"] -- "HTTPS<br/>hucha.duckdns.org" --> Caddy
```

## 4. Dinero como libro de doble entrada

```mermaid
flowchart LR
    Banco["Cuenta BANCO de la familia<br/>(emite y recoge monedas;<br/>única que puede quedar en negativo)"]
    Mon["MONEDERO del hijo"]
    Hu["HUCHA del hijo"]
    Mon2["MONEDERO del hermano"]
    Banco -- "RECOMPENSA_TAREA · PAGA ·<br/>RECOMPENSA_RETO" --> Mon
    Banco -- "PAGA (parte de ahorro) · INTERES ·<br/>BONIFICACION_BLOQUEO" --> Hu
    Mon -- "AHORRO" --> Hu
    Hu -- "RETIRADA_HUCHA" --> Mon
    Mon -- "COMPRA · CANJE_EUROS" --> Banco
    Mon -- "TRANSFERENCIA" --> Mon2
```

Cada flecha es una fila de `movimiento` (cuenta de origen, cuenta de destino, importe entero) y su tipo
(`TipoMovimiento`). El libro es de solo inserción: un error se arregla con un movimiento de
`CORRECCION`, nunca borrando. Los saldos los mantiene un disparador de la base de datos, que también
comprueba el sentido de cada tipo; ninguna cuenta salvo BANCO puede quedar en negativo, y como cada
movimiento solo pasa monedas de una cuenta a otra, la suma de los saldos de una familia es siempre cero.

## 5. Vincular el móvil del hijo (sin correo ni contraseña)

```mermaid
sequenceDiagram
    actor Ad as Adulto
    participant AA as App del adulto
    participant API as Backend
    participant AH as Móvil del hijo
    Ad->>AA: «Vincular el móvil de Lucía»
    AA->>API: POST /familias/{f}/miembros/{m}/codigos-vinculacion
    API-->>AA: código XXXX-XXXX + QR (10 min, un solo uso; se guarda su SHA-256)
    AA-->>AH: el hijo escanea el QR o teclea el código
    AH->>API: POST /sesiones {tipo: CODIGO_VINCULACION, codigo}
    API-->>AH: tokenAcceso (JWT 15 min) + tokenRefresco
    Note over AH: el token de refresco se guarda cifrado<br/>con el Android Keystore
    AH->>API: POST /sesiones {tipo: TOKEN_REFRESCO, pin}
    Note over API: 5 PIN fallidos → 15 min de bloqueo
```

## 6. Modelo de datos (tablas principales)

```mermaid
erDiagram
    FAMILIA ||--o{ MIEMBRO : tiene
    FAMILIA ||--o{ CUENTA : tiene
    MIEMBRO ||--o{ CUENTA : "es titular de"
    CUENTA ||--o{ MOVIMIENTO : "origen / destino"
    MIEMBRO ||--o{ DISPOSITIVO : usa
    FAMILIA ||--o{ TAREA : define
    TAREA ||--o{ ASIGNACION_TAREA : "se asigna en"
    ASIGNACION_TAREA ||--o{ REVISION_TAREA : "se revisa con"
    FAMILIA ||--o{ RECOMPENSA : ofrece
    RECOMPENSA ||--o{ COMPRA : "se compra en"
    MIEMBRO ||--o| REGLA_PAGA : cobra
    MIEMBRO ||--o{ PRESUPUESTO : planifica
    PRESUPUESTO ||--o{ PARTIDA_PRESUPUESTO : "se reparte en"
    MIEMBRO ||--o{ RETO : acepta
    MIEMBRO ||--o{ EVENTO_EXPERIENCIA : gana
    MIEMBRO ||--o{ LOGRO_MIEMBRO : consigue
    MECANICA ||--o{ MECANICA_MIEMBRO : "se ajusta por"
```

El modelo completo (35 tablas) está en `docs/diseno/modelo-datos.md` y `docs/diseno/esquema.sql`.
