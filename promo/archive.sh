#!/usr/bin/env bash
# Retain only the takes used by this cut. The AVD and test inputs share the work directory.
set -euo pipefail
cd "$(dirname "$0")/../build/promo"
mkdir -p ../../dist/promo
zip -q -0 ../../dist/promo/Kbd-takes.zip permissions.txt \
    {restart,bounds,map,options,ready}.png \
    {anchor,adjust,practice,mash,custom,first,end,alias,number,domain,scrub,incognito,predict,ship,rocket,restore,music}.mp4
