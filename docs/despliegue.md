# Despliegue para la prueba con familias (bloque 9)

Objetivo: que los móviles de las familias del piloto y de la evaluación SUS hablen con un servidor
en Internet con HTTPS, sin depender del PC de desarrollo. Todo corre en **un único servidor** con
Docker Compose (`despliegue/compose.yaml`):

```
móvil ──HTTPS──▶ Caddy (80/443, certificado Let's Encrypt automático)
                   └──▶ backend (Spring Boot, perfil prod) ──▶ PostgreSQL 16 (volumen «datos»)
```

Solo Caddy publica puertos; la base de datos y el backend no son accesibles desde fuera. Para unas
pocas familias durante unas semanas basta una máquina pequeña (2 GB de RAM).

## 1. Crear la cuenta de AWS
1. Ir a <https://aws.amazon.com/free/> y pulsar «Crear una cuenta». Hace falta correo, teléfono y una
   tarjeta (para verificar; no se cobra mientras se esté dentro del plan gratuito).
2. Elegir el **plan Free**: da créditos para probar servicios durante 6 meses. Comprobar en la consola
   (Billing ▸ Credits) cuántos créditos quedan.
3. **Seguridad de la cuenta (importante):** activar MFA en el usuario raíz (menú de la cuenta ▸
   Security credentials) y crear una **alerta de presupuesto** (Billing ▸ Budgets ▸ «Zero spend
   budget» o uno de 5 USD) para recibir un correo si algo empieza a costar.
4. Arriba a la derecha, elegir una región de la UE, p. ej. **Europa (España) eu-south-2** o
   **Europa (París) eu-west-3**: los datos de las familias se quedan en la UE (RGPD).

## 2 (camino rápido). Crear todo desde CloudShell
CloudShell es la terminal de la consola web de AWS (icono `>_` arriba a la derecha); ya tiene la sesión
iniciada. El script `despliegue/crear-servidor-cloudshell.sh` hace los pasos 2-5 de una vez: par de
claves, grupo de seguridad (80/443 abiertos, 22 solo desde tu IP), IP elástica, actualiza DuckDNS y
lanza una `t3.small` (Ubuntu 24.04, 20 GB cifrados, IMDSv2) que al arrancar se instala sola: 2 GB de
intercambio, Docker, el repo, un `.env` con contraseñas aleatorias generadas en el propio servidor,
`docker compose up -d --build` y la copia de seguridad diaria. Antes hay que crear el subdominio en
DuckDNS (paso 3) y apuntar el *token* que enseña la web.
```bash
curl -fsSLO https://raw.githubusercontent.com/Morich2012/TFG/main/despliegue/crear-servidor-cloudshell.sh
bash crear-servidor-cloudshell.sh SUBDOMINIO TOKEN_DUCKDNS TU_IP
```
Región por defecto: París (`eu-west-3`), porque España hay que activarla antes en la cuenta; otra con
`REGION=eu-north-1 bash crear-servidor-cloudshell.sh ...`. **Servidor del TFG (25 dic 2026):** `t3.small` en
Estocolmo (`eu-north-1`, UE), `https://hucha-familiar.duckdns.org`; quedó allí porque la primera versión
del script usaba la región de CloudShell. Después,
descargar `hucha.pem` (Actions ▸ Download file) y esperar unos 10 minutos a que
`https://SUBDOMINIO.duckdns.org/actuator/health` diga `UP`. El registro de la instalación queda en el
servidor en `/var/log/instalacion-hucha.log`.

## 2. Crear el servidor (EC2) a mano
1. EC2 ▸ Launch instance:
   - Nombre: `hucha-familiar`.
   - Imagen: **Ubuntu Server 24.04 LTS**.
   - Tipo: una con **2 GB de RAM** (p. ej. `t3.small` o `t4g.small`). Con 1 GB, Java y PostgreSQL
     van justos.
   - Par de claves: crear uno nuevo (`hucha.pem`) y **guardarlo bien**: es la llave para entrar por SSH.
   - Red: permitir **SSH solo desde «Mi IP»**, y HTTP y HTTPS desde Internet.
   - Disco: 20 GB.
2. EC2 ▸ Elastic IPs ▸ Allocate ▸ Associate con la instancia: así la IP pública no cambia al reiniciar.

## 3. Un nombre de dominio gratuito
Let's Encrypt necesita un nombre, no solo una IP:
1. Entrar en <https://www.duckdns.org> (con GitHub o Google), crear un subdominio, p. ej.
   `hucha-familiar`, y poner en «current ip» la Elastic IP del paso 2.
2. El dominio será `hucha-familiar.duckdns.org`.

## 4. Preparar el servidor
Desde el PC (PowerShell), con la clave descargada:
```powershell
ssh -i C:\ruta\hucha.pem ubuntu@IP_ELASTICA
```
Ya dentro del servidor:
```bash
# Docker (script oficial) y permiso para usarlo sin sudo
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker ubuntu && exit   # salir y volver a entrar por SSH
# Código
git clone https://github.com/Morich2012/TFG.git && cd TFG/despliegue
cp .env.ejemplo .env
nano .env   # DOMINIO, y las dos claves generadas con los comandos openssl que indica el archivo
```

## 5. Arrancar
```bash
docker compose up -d --build      # la primera vez tarda unos minutos (compila el backend)
docker compose ps                 # los tres servicios «running» / «healthy»
curl https://hucha-familiar.duckdns.org/actuator/health   # {"status":"UP"}
```
Flyway crea las tablas al arrancar. Si algo falla: `docker compose logs -f backend`.

**Copias de seguridad:** `crontab -e` y añadir
`0 4 * * * /home/ubuntu/TFG/despliegue/copia-seguridad.sh` (copia diaria, guarda 14 días).

**Actualizar tras fusionar un PR:** `cd ~/TFG && git pull && cd despliegue && docker compose up -d --build`.

## 6. La app apuntando al servidor
El APK de prueba se compila con la URL del servidor:
```powershell
cd android
.\gradlew.bat assembleRelease -PapiUrl=https://hucha-familiar.duckdns.org/api/v1/
```
Con HTTPS no hace falta tocar `seguridad_red.xml` (solo permite HTTP en local). La firma del APK se
explica en `android/README.md`.

## 7. Al terminar la evaluación
- Exportar lo que haga falta para la memoria (resultados anónimos) y borrar los datos de las familias
  (`borrar_familia(id)` o `docker compose down -v`, que borra también el volumen).
- **Terminar la instancia y liberar la Elastic IP** (una IP elástica sin usar cuesta dinero).

## Alternativas si AWS da problemas
- **Amazon Lightsail**: lo mismo con precio mensual fijo y una consola más sencilla; los pasos 4-6 no
  cambian.
- **Cualquier VPS con Ubuntu** (Hetzner, OVH, etc.): de nuevo, pasos 4-6 iguales; solo cambia cómo se
  crea la máquina.
- **Sin servidor, solo para el piloto en casa:** el PC con el backend y el móvil en la misma Wi-Fi
  (`-PapiUrl=http://IP_DEL_PC:8080/api/v1/` y la IP en `seguridad_red.xml`). No sirve para la
  evaluación con otras familias.

## Seguridad aplicada en producción
- Perfil `prod` (`application-prod.yaml`): sin valores por defecto para la base de datos ni para la
  clave de los JWT (si faltan, no arranca); Swagger apagado; Actuator solo expone `health` sin detalles;
  sin trazas de error ni SQL en las respuestas o en los registros.
- Inicio de sesión: 10 contraseñas fallidas seguidas con el mismo correo bloquean ese correo 15 min;
  5 PIN fallidos bloquean el dispositivo 15 min.
- Contenedor del backend sin usuario root; HSTS y cabeceras básicas en Caddy.
- Secretos solo en el `.env` del servidor, que nunca se sube a GitHub.
