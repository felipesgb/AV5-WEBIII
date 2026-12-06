#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
if [ -f .env ]; then echo '.env existente preservado.'; exit 0; fi
umask 077
senha=$(head -c 32 /dev/urandom | base64 | tr -d '\n')
chave=$(head -c 32 /dev/urandom | base64 | tr -d '\n')
printf 'AUTOBOTS_ADMIN_USER=admin\nAUTOBOTS_ADMIN_PASSWORD=%s\nJWT_SECRET=%s\n' "$senha" "$chave" > .env
echo '.env criado com senha inicial e chave JWT aleatorias. Consulte o arquivo para fazer login; nao o compartilhe.'
