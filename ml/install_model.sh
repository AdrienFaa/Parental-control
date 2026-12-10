#!/usr/bin/env bash
# Copie le détecteur exporté par ml/export_embedding.py dans l'appli Enfant (fichiers ignorés par Git).
# Usage : ml/install_model.sh [dossier_export]   (défaut : build/ml)
set -euo pipefail
src="${1:-build/ml}"
root="$(cd "$(dirname "$0")/.." && pwd)"
mkdir -p "$root/app-child/src/main/assets/ml" "$root/app-child/src/androidTest/assets/ml"
cp "$src"/{embedder.onnx,tokenizer.bin,anchors.bin} "$root/app-child/src/main/assets/ml/"
cp "$src"/{tokenizer-golden.tsv,anchor-golden.tsv} "$root/app-child/src/androidTest/assets/ml/"
echo "Modèle installé dans app-child/src/main/assets/ml/"
