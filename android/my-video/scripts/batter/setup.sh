#!/bin/sh
# Gets what the batter is made with into $1: Blender's engine for the cloth, and Anny's MakeHuman body (CC0 data).
# On a Mac: python3.13 -m venv, activate it, then run this.
set -e
if [ "$(uname)" = Linux ]; then sudo apt-get -qq update && sudo apt-get -qq install -y libxi6 libxxf86vm1 libxfixes3 libxrender1 libxkbcommon0 libsm6 libice6 libgl1 libegl1 >/dev/null; fi
pip install -q bpy==5.3.1 scipy==1.18.1
pip download -q --no-deps --only-binary=:all: -d "$1/wheel" anny==0.6.2
echo "bad70bdc2be0dfa9880d60129c3a1339678f08f493184f637dc2825c3e27b8d2  $1/wheel/anny-0.6.2-py3-none-any.whl" | shasum -a 256 -c
unzip -q -o "$1/wheel/anny-0.6.2-py3-none-any.whl" 'anny/data/mpfb2/*' -d "$1/anny"
