#!/usr/bin/env bash
# Crea el servidor de producción en AWS desde CloudShell (la terminal de la consola web de AWS, que
# ya tiene la sesión iniciada: no hace falta instalar nada ni crear claves de acceso).
#
# Uso, dentro de CloudShell:
#   curl -fsSLO https://raw.githubusercontent.com/Morich2012/TFG/main/despliegue/crear-servidor-cloudshell.sh
#   bash crear-servidor-cloudshell.sh SUBDOMINIO TOKEN_DUCKDNS TU_IP
#     SUBDOMINIO     el que creaste en duckdns.org, sin «.duckdns.org» (p. ej. hucha-familiar)
#     TOKEN_DUCKDNS  el «token» que enseña duckdns.org arriba (se queda en CloudShell, no va al servidor)
#     TU_IP          la IP pública de tu casa (https://checkip.amazonaws.com): solo ella podrá entrar por SSH
#
# Crea: un par de claves «hucha» (descárgalo desde CloudShell: Actions ▸ Download file ▸ hucha.pem),
# un grupo de seguridad (80 y 443 abiertos; 22 solo desde TU_IP), una IP elástica, la apunta en DuckDNS
# y lanza una t3.small con Ubuntu 24.04 y 20 GB que al arrancar se instala sola (ver DATOS_USUARIO).
set -euo pipefail

SUBDOMINIO=${1:?Falta el subdominio de DuckDNS}
TOKEN=${2:?Falta el token de DuckDNS}
MI_IP=${3:?Falta tu IP pública}
REGION=${REGION:-eu-west-3}     # París (UE). España (eu-south-2) hay que activarla antes en la cuenta.
TIPO=${TIPO:-t3.small}          # 2 GB: Java y PostgreSQL no caben bien en 1 GB
NOMBRE=hucha-familiar
# CloudShell define AWS_REGION (la región de la consola) y esta manda sobre AWS_DEFAULT_REGION.
export AWS_REGION=$REGION AWS_DEFAULT_REGION=$REGION

echo "== Región $REGION, tipo $TIPO, dominio $SUBDOMINIO.duckdns.org"

AMI=$(aws ssm get-parameter --name /aws/service/canonical/ubuntu/server/24.04/stable/current/amd64/hvm/ebs-gp3/ami-id \
      --query Parameter.Value --output text)
echo "   Imagen Ubuntu 24.04: $AMI"

if [ ! -f hucha.pem ]; then
  aws ec2 create-key-pair --key-name hucha --key-type rsa --query KeyMaterial --output text > hucha.pem
  chmod 400 hucha.pem
  echo "   Par de claves creado: hucha.pem"
fi

VPC=$(aws ec2 describe-vpcs --filters Name=isDefault,Values=true --query 'Vpcs[0].VpcId' --output text)
SG=$(aws ec2 describe-security-groups --filters Name=group-name,Values=$NOMBRE Name=vpc-id,Values=$VPC \
     --query 'SecurityGroups[0].GroupId' --output text)
if [ "$SG" = "None" ]; then
  SG=$(aws ec2 create-security-group --group-name $NOMBRE --vpc-id "$VPC" \
       --description "Hucha familiar: HTTP y HTTPS publicos, SSH solo desde casa" --query GroupId --output text)
  aws ec2 authorize-security-group-ingress --group-id "$SG" --protocol tcp --port 80 --cidr 0.0.0.0/0 > /dev/null
  aws ec2 authorize-security-group-ingress --group-id "$SG" --protocol tcp --port 443 --cidr 0.0.0.0/0 > /dev/null
  aws ec2 authorize-security-group-ingress --group-id "$SG" --protocol tcp --port 22 --cidr "$MI_IP/32" > /dev/null
fi
echo "   Grupo de seguridad: $SG"

# La IP fija y DuckDNS van antes que el servidor: así, cuando Caddy arranque, el dominio ya apunta
# a él y Let's Encrypt puede dar el certificado a la primera.
read -r ASIGNACION IP < <(aws ec2 allocate-address --domain vpc --query '[AllocationId,PublicIp]' --output text)
echo "   IP elástica: $IP"
RESPUESTA=$(curl -fsS "https://www.duckdns.org/update?domains=$SUBDOMINIO&token=$TOKEN&ip=$IP")
if [ "$RESPUESTA" != "OK" ]; then
  echo "DuckDNS no ha aceptado el cambio ($RESPUESTA): revisa el subdominio y el token." >&2
  aws ec2 release-address --allocation-id "$ASIGNACION"
  exit 1
fi
echo "   DuckDNS: $SUBDOMINIO.duckdns.org -> $IP"

# Lo que hace el servidor la primera vez que arranca (cloud-init, como root). Las contraseñas se
# generan allí mismo y solo existen en su .env.
DATOS_USUARIO=$(cat <<'FIN'
#!/bin/bash
set -eux
exec > /var/log/instalacion-hucha.log 2>&1
# 2 GB de intercambio: compilar el backend con Maven en 2 GB de RAM va justo
fallocate -l 2G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
echo '/swapfile none swap sw 0 0' >> /etc/fstab
curl -fsSL https://get.docker.com | sh
usermod -aG docker ubuntu
cd /home/ubuntu
git clone https://github.com/Morich2012/TFG.git
cd TFG/despliegue
umask 077
cat > .env <<ENV
DOMINIO=__DOMINIO__
BD_CONTRASENA=$(openssl rand -hex 24)
JWT_SECRETO=$(openssl rand -base64 48 | tr -d '\n')
ENV
chown -R ubuntu:ubuntu /home/ubuntu/TFG
docker compose up -d --build
# Copia de seguridad diaria a las 4:00 (guarda 14 días)
echo '0 4 * * * ubuntu /home/ubuntu/TFG/despliegue/copia-seguridad.sh' > /etc/cron.d/hucha-copia
echo INSTALACION_TERMINADA
FIN
)
DATOS_USUARIO=${DATOS_USUARIO//__DOMINIO__/$SUBDOMINIO.duckdns.org}

INSTANCIA=$(aws ec2 run-instances --image-id "$AMI" --instance-type "$TIPO" --key-name hucha \
  --security-group-ids "$SG" --user-data "$DATOS_USUARIO" \
  --metadata-options HttpTokens=required \
  --block-device-mappings '[{"DeviceName":"/dev/sda1","Ebs":{"VolumeSize":20,"VolumeType":"gp3","Encrypted":true}}]' \
  --tag-specifications "ResourceType=instance,Tags=[{Key=Name,Value=$NOMBRE}]" \
  --query 'Instances[0].InstanceId' --output text)
echo "   Servidor: $INSTANCIA (arrancando...)"
aws ec2 wait instance-running --instance-ids "$INSTANCIA"
aws ec2 associate-address --instance-id "$INSTANCIA" --allocation-id "$ASIGNACION" > /dev/null

cat <<TEXTO

== Listo. El servidor se está instalando solo (unos 10 minutos: Docker y compilar el backend).
   Dirección:  https://$SUBDOMINIO.duckdns.org/actuator/health   (cuando diga {"status":"UP"}, ya está)
   IP:         $IP
   Servidor:   $INSTANCIA en $REGION
   Llave SSH:  descárgala ahora: arriba a la derecha, Actions ▸ Download file ▸ hucha.pem
TEXTO
