#!/bin/bash
# Sube lo pendiente, espera a que GitHub Actions compile y muestra errores.
# Uso: tools/comprobar.sh "mensaje de commit"
set -e
cd "$(dirname "$0")/.."
git add -A
git diff --cached --quiet || git -c user.name="Claude" -c user.email="noreply@anthropic.com" commit -qm "${1:-cambios}"
git -c push.negotiate=true push -q 2>&1 | grep -v "negotiat" || true
SHA=$(git rev-parse HEAD)
REPO=javiergasca02-dev/tabletapp
for i in $(seq 1 70); do
  sleep 10
  r=$(curl -s -H "Accept: application/vnd.github.raw" "https://api.github.com/repos/$REPO/contents/estado.txt?ref=builds" || true)
  case "$r" in
    *$SHA*) echo "RESULTADO: $r"
      curl -s -H "Accept: application/vnd.github.raw" "https://api.github.com/repos/$REPO/contents/errores.txt?ref=builds" | head -${2:-80}
      exit 0;;
  esac
done
echo "Sin resultado a tiempo"
