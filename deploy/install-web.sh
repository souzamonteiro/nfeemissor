#!/usr/bin/env bash
set -euo pipefail

if [[ $EUID != 0 || $# -ne 1 ]]; then
    echo "Uso: sudo $0 ARQUIVO_WAR" >&2
    exit 2
fi

base=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
war=$(realpath -- "$1")
test -s "$war"
id tomcat >/dev/null
webapps=/opt/tomcat/webapps
test -d "$webapps"
envfile=/etc/nfeemissor/web.env
install -d -m 0750 /etc/nfeemissor

if [[ ! -e "$envfile" ]]; then
    install -m 0600 "$base/nfeemissor-web.env.example" "$envfile"
    echo "Preencha as credenciais em $envfile e execute novamente. O Tomcat continua em execução."
    exit 0
fi

if ! grep -Eq '^NFE_DB_PASSWORD=.+$' "$envfile"; then
    echo "Preencha NFE_DB_PASSWORD em $envfile." >&2
    exit 1
fi

install -d -m 0700 /opt/tomcat/nfe-backups
backup=$(mktemp -d /opt/tomcat/nfe-backups/deploy.XXXXXX)
install -o tomcat -g tomcat -m 0640 "$war" "$backup/novo.war"
dropin=/etc/systemd/system/tomcat.service.d/nfeemissor.conf
install -d -m 0755 "$(dirname "$dropin")"
if [[ -f "$dropin" ]]; then
    cp -p -- "$dropin" "$backup/dropin.conf"
fi
systemctl stop tomcat
if [[ -e "$webapps/nfeemissor.war" ]]; then
    mv -- "$webapps/nfeemissor.war" "$backup/anterior.war"
fi
if [[ -e "$webapps/nfeemissor" ]]; then
    mv -- "$webapps/nfeemissor" "$backup/anterior"
fi
mv -- "$backup/novo.war" "$webapps/nfeemissor.war"
printf '[Service]\nEnvironmentFile=%s\n' "$envfile" > "$dropin"
chmod 0644 "$dropin"
systemctl daemon-reload
if systemctl start tomcat; then
    for tentativa in {1..30}; do
        if curl --noproxy '*' --max-time 2 -fsS -o /dev/null http://127.0.0.1:8082/nfeemissor/login.xhtml; then
            printf 'Aplicação instalada. Backup em %s\n' "$backup"
            exit 0
        fi
        sleep 1
    done
fi

echo "O login não respondeu. Restaurando o deploy anterior." >&2
systemctl stop tomcat || true
mv -- "$webapps/nfeemissor.war" "$backup/falhou.war"
if [[ -e "$webapps/nfeemissor" ]]; then
    mv -- "$webapps/nfeemissor" "$backup/falhou"
fi
if [[ -e "$backup/anterior.war" ]]; then
    mv -- "$backup/anterior.war" "$webapps/nfeemissor.war"
fi
if [[ -e "$backup/anterior" ]]; then
    mv -- "$backup/anterior" "$webapps/nfeemissor"
fi
if [[ -e "$backup/dropin.conf" ]]; then
    mv -- "$backup/dropin.conf" "$dropin"
else
    rm -- "$dropin"
fi
systemctl daemon-reload
systemctl start tomcat
exit 1
