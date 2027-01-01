#!/usr/bin/env bash
# Fabrique la version publique et la prépare dans une copie locale de noctis-download :
#   NOCTIS_SIGNATURE=…/signature.properties scripts/publier-publique.sh ../noctis-download
# Il reste à relire, puis à faire « git commit » et « git push » dans noctis-download.
# Les anciens APK restent : un téléphone peut avoir lu version.json juste avant la publication.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${NOCTIS_SIGNATURE:?Donnez le chemin de signature.properties}"
cible=$(realpath "$1")
version=$(sed -n 's/^noctis.versionName=//p' gradle.properties)
code=$(sed -n 's/^noctis.versionCode=//p' gradle.properties)
[[ "$version" =~ ^[0-9]+\.[0-9]+(\.[0-9]+)?$ ]] || { echo "$version est un numéro d'essai : trois nombres au plus pour une version publique." >&2; exit 1; }
if [ -f "$cible/version.json" ]; then
    ancien=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["versionCode"])' "$cible/version.json")
    [ "$code" -gt "$ancien" ] || { echo "noctis.versionCode ($code) doit dépasser celui déjà publié ($ancien)." >&2; exit 1; }
fi
# La licence AGPL demande que le code de la version publiée soit celui que l'on peut lire.
[ -z "$(git status --porcelain)" ] || { echo "Il reste des changements non enregistrés." >&2; exit 1; }
git fetch -q origin main
[ "$(git rev-parse HEAD)" = "$(git rev-parse origin/main)" ] || { echo "Ce code n'est pas encore sur GitHub." >&2; exit 1; }

./gradlew :androidApp:assemblePubliqueRelease -q
cp androidApp/build/outputs/apk/publique/release/androidApp-publique-release.apk "$cible/Noctis-$version.apk"
cp "$cible/Noctis-$version.apk" "$cible/Noctis.apk"
python3 scripts/version-json.py "$cible/Noctis-$version.apk" "$cible/version.json"
python3 - "$cible" "$(git rev-parse HEAD)" <<'PY'
import json, sys
folder, commit = sys.argv[1:]
r = json.load(open(f"{folder}/version.json", encoding="utf-8"))
open(f"{folder}/README.md", "w", encoding="utf-8").write(f"""# Noctis

Journal de la vie nocturne et pratique de l'éveil, gratuit et libre, pour Android 8 et suivants.

**[Télécharger Noctis {r['versionName']}](https://github.com/KasupNC/noctis-download/raw/main/Noctis.apk)** ({r['size'] / 1e6:.0f} Mo)

Ouvrez le fichier sur votre téléphone, puis acceptez d'installer une application venant de cette source. Les versions suivantes s'installent depuis l'application, dans « Mises à jour », sans compte ni clé.

## Nouveautés de la {r['versionName']}

""" + "\n".join(f"- {n}" for n in r["notes"]) + f"""

## Code source et vérification

- Code de cette version : https://github.com/KasupNC/noctis-sources/tree/{commit}, sous licence GNU AGPL version 3.
- SHA-256 de `Noctis.apk` : `{r['sha256']}`
- L'application lit `version.json` et l'APK qu'il nomme : ne pas les retirer.

## Contact

Noctis est réalisé par l'équipe Kasup.nc.

- Support technique : support@kasup.nc
- Toute autre question : contact@kasup.nc
""")
PY
cp LICENSE "$cible/"
echo "Noctis $version est prête dans $cible."
