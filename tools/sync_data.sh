#!/usr/bin/env bash
# Copies the text of the Quran from the site's project (../quran-web/data) into the app, unchanged: the files carry Tanzil's copyright block.
set -euo pipefail
cd "$(dirname "$0")/.."
from="${1:-../quran-web/data}"
cp "$from"/{arabic,indonesia,english,latin,latin-id}.md "$from"/surahs.json app/src/main/assets/quran/
chmod 644 app/src/main/assets/quran/*
