#!/usr/bin/env bash
set -euo pipefail

if [[ $EUID != 0 || $# -ne 2 ]]; then
    echo "Uso: sudo $0 JAR_COM_DEPENDENCIAS DIRETORIO_DOS_XSD" >&2
    exit 2
fi

base=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
destino=/opt/nfeemissor
jar=$(realpath -- "$1")
schemas=$(realpath -- "$2")

id tomcat >/dev/null
test -x /usr/bin/java
test -s "$jar"
test -f "$schemas/enviNFe_v4.00.xsd"

install -d -o root -g tomcat -m 0750 "$destino" "$destino/schemas"
install -d -o tomcat -g tomcat -m 0750 "$destino/home" "$destino/xml"
install -d -o root -g tomcat -m 0750 "$destino/certificados"

if [[ ! -e "$destino/NFeEmissor.json" ]]; then
    install -o root -g tomcat -m 0640 "$base/NFeEmissor.json.example" "$destino/NFeEmissor.json"
fi

while IFS= read -r -d '' xsd; do
    install -o root -g tomcat -m 0640 "$xsd" "$destino/schemas/"
done < <(find "$schemas" -maxdepth 1 -type f -name '*.xsd' -print0)

temporario=$(mktemp "$destino/.emissor.XXXXXX")
trap 'rm -f -- "$temporario"' EXIT
install -o root -g tomcat -m 0640 "$jar" "$temporario"
mv -fT -- "$temporario" "$destino/nfeemissor.jar"
install -m 0644 "$base/nfeemissor.service" /etc/systemd/system/nfeemissor.service
systemctl daemon-reload

echo "Emissor instalado. Confira $destino/NFeEmissor.json e o certificado antes de iniciar."
echo "Primeira instalação: sudo systemctl enable --now nfeemissor"
echo "Atualização: sudo systemctl restart nfeemissor"
