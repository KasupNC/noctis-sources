#!/usr/bin/env bash
# Publie la version publique dans la dernière « Release » de noctis-download :
#   NOCTIS_SIGNATURE=…/signature.properties GH_TOKEN=… scripts/publier-publique.sh [--publier]
# Sans --publier : fabrique et vérifie seulement, dans build/publique.
# Noctis.apk garde toujours le même nom : le site et l'application suivent releases/latest.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${NOCTIS_SIGNATURE:?Donnez le chemin de signature.properties}"
version=$(sed -n 's/^noctis.versionName=//p' gradle.properties)
[[ "$version" =~ ^[0-9]+\.[0-9]+(\.[0-9]+)?$ ]] || { echo "$version est un numéro d'essai : trois nombres au plus pour une version publique." >&2; exit 1; }
sortie=build/publique
rm -rf "$sortie" && mkdir -p "$sortie"
./gradlew :androidApp:assemblePubliqueRelease -q
cp androidApp/build/outputs/apk/publique/release/androidApp-publique-release.apk "$sortie/Noctis.apk"
python3 scripts/version-json.py "$sortie/Noctis.apk" "$sortie/version.json"
echo "Noctis $version est prête dans $sortie."
[ "${1:-}" = --publier ] || exit 0

# La licence AGPL demande que le code de la version publiée soit celui que l'on peut lire.
[ -z "$(git status --porcelain)" ] || { echo "Il reste des changements non enregistrés." >&2; exit 1; }
git fetch -q origin main
[ "$(git rev-parse HEAD)" = "$(git rev-parse origin/main)" ] || { echo "Ce code n'est pas encore sur GitHub." >&2; exit 1; }
git tag -f "v$version" && git push -q origin "v$version"

depot=KasupNC/noctis-download
notes=$(python3 -c 'import json,sys; r=json.load(open(sys.argv[1])); print("\n".join("- "+n for n in r["notes"]) + "\n\nAndroid 8 et suivants. Code source : https://github.com/KasupNC/noctis-sources/tree/v"+r["versionName"]+"\n\nSHA-256 de Noctis.apk : `"+r["sha256"]+"`")' "$sortie/version.json")
# Brouillon d'abord : personne ne voit une version dont il manque un fichier.
id=$(gh api "repos/$depot/releases" -f tag_name="v$version" -f name="Noctis $version" -f body="$notes" -F draft=true --jq .id)
for f in Noctis.apk version.json; do
    curl -sSf -X POST -H "Authorization: Bearer $GH_TOKEN" -H "Content-Type: application/octet-stream" \
        --data-binary "@$sortie/$f" "https://uploads.github.com/repos/$depot/releases/$id/assets?name=$f" -o /dev/null
done
gh api -X PATCH "repos/$depot/releases/$id" -F draft=false -f make_latest=true --jq .html_url
