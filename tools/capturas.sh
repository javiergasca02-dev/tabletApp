#!/bin/bash
# Espera a que el flujo «Capturas» termine para el último commit y descarga las imágenes en /tmp/capturas
cd "$(dirname "$0")/.."
SHA=$(git rev-parse HEAD)
REPO=javiergasca02-dev/tabletapp
for i in $(seq 1 90); do
  r=$(curl -s -H "Accept: application/vnd.github.raw" "https://api.github.com/repos/$REPO/contents/estado.txt?ref=capturas" || true)
  case "$r" in *$SHA*) echo "CAPTURAS: $r"; break;; esac
  sleep 15
done
rm -rf /tmp/capturas && git clone -q --depth 1 -b capturas https://github.com/$REPO /tmp/capturas 2>/dev/null
ls -la /tmp/capturas | grep -v "^total"; head -60 /tmp/capturas/errores.txt
