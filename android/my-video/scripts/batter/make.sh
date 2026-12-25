#!/bin/sh
# Makes the batter for the trailer: gets what he is made with into $1, simulates his clothes, and packs him into public/film.
set -e
cd "$(dirname "$0")/../.."; to="${1:?where to keep the downloads and the cloth}"; mkdir -p "$to"
[ -d "$to/venv" ] || python3.13 -m venv "$to/venv"
. "$to/venv/bin/activate"
[ -d "$to/anny" ] || scripts/batter/setup.sh "$to"
export ANNY="$to/anny" OUT="$to"
SELF=0 python scripts/batter/dress.py trousers
SELF=1 python scripts/batter/dress.py shirt
python scripts/batter/pack.py public/film
