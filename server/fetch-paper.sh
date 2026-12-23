#!/usr/bin/env bash
# Скачивает последнюю стабильную сборку Paper нужной версии: fetch-paper.sh 26.3 paper.jar
set -euo pipefail
version=${1:-26.3}
out=${2:-paper.jar}
agent="td-minecraft/0.1 (https://github.com/StasBokhan/td-minecraft)"
builds=$(curl -fsS --retry 3 -H "User-Agent: $agent" "https://fill.papermc.io/v3/projects/paper/versions/$version/builds")
url=$(jq -r 'first(.[] | select(.channel == "STABLE") | .downloads."server:default".url) // empty' <<<"$builds")
[ -n "$url" ] || { echo "Нет стабильной сборки Paper $version" >&2; exit 1; }
echo "Paper: $url"
curl -fsS --retry 3 -H "User-Agent: $agent" -o "$out" "$url"
