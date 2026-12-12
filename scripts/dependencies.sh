#!/usr/bin/env bash
set -euo pipefail
mkdir -p build/deps
cd build/deps
fetch() {
  local path="$1" hash="$2" file="${1##*/}"
  if [[ ! -f "$file" ]]; then
    curl --fail --location --silent --show-error "https://dl.google.com/dl/android/maven2/androidx/$path" -o "$file.part"
    mv "$file.part" "$file"
  fi
  echo "$hash  $file" | sha256sum --check --quiet
}
fetch autofill/autofill/1.1.0/autofill-1.1.0.aar 67ceb8267c274557c35758ebbe44890a203a5579bd2b084df34d70763c72f80f
fetch core/core/1.6.0/core-1.6.0.aar 875dbec888c91b05521575fd180cc08824d2c4d12b10b0261b4f9d6825214ef1
fetch annotation/annotation/1.2.0/annotation-1.2.0.jar 9029262bddce116e6d02be499e4afdba21f24c239087b76b3b57d7e98b490a36
unzip -p autofill-1.1.0.aar classes.jar > autofill.jar
unzip -p core-1.6.0.aar classes.jar > core.jar
# Autofill only references Preconditions from Core. Avoid unrelated resources and components.
mkdir -p extracted
unzip -oq core.jar androidx/core/util/Preconditions.class -d extracted
jar cf preconditions.jar -C extracted androidx
