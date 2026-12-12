# Sourced by build and test scripts from the checkout root.
export TMPDIR="$PWD/build/tmp"
mkdir -p "$TMPDIR"
if [[ -z "${JAVA_HOME:-}" ]] && ! command -v javac >/dev/null; then
  for candidate in /nix/store/*-openjdk-17.*; do
    if [[ -x "$candidate/bin/javac" ]]; then export JAVA_HOME="$candidate"; break; fi
  done
fi
if [[ -n "${JAVA_HOME:-}" ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$TMPDIR -XX:-UsePerfData"
export ANDROID_HOME="${ANDROID_HOME:-/data/android-sdk}"
export ANDROID_USER_HOME="$PWD/build/android-home"
tools="$ANDROID_HOME/build-tools/35.0.0"
platform="$ANDROID_HOME/platforms/android-35/android.jar"
