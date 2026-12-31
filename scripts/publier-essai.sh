#!/usr/bin/env bash
# Fabrique la version d'essai et la prépare dans une copie locale de noctis-test :
#   NOCTIS_SIGNATURE=…/signature.properties scripts/publier-essai.sh ../noctis-test
# Il reste à relire, puis à faire « git commit » et « git push » dans noctis-test.
# L'application lit version.json : l'APK et lui doivent toujours partir ensemble.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${NOCTIS_SIGNATURE:?Donnez le chemin de signature.properties : sans la même clé, aucun téléphone n\'accepte la mise à jour}"
cible=$(realpath "$1")
version=$(sed -n 's/^noctis.versionName=//p' gradle.properties)
code=$(sed -n 's/^noctis.versionCode=//p' gradle.properties)
if [ -f "$cible/version.json" ]; then
    ancien=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["versionCode"])' "$cible/version.json")
    [ "$code" -gt "$ancien" ] || { echo "noctis.versionCode ($code) doit dépasser celui déjà publié ($ancien)." >&2; exit 1; }
fi
./gradlew :androidApp:assembleEssaiRelease -q
rm -f "$cible"/Noctis-*-essai.apk
cp androidApp/build/outputs/apk/essai/release/androidApp-essai-release.apk "$cible/Noctis-$version-essai.apk"
python3 scripts/version-json.py "$cible/Noctis-$version-essai.apk" "$cible/version.json"
cp NOTES-DE-VERSION.md "$cible/"
echo "Noctis $version est prête dans $cible."
