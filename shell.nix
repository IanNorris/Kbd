{ pkgs ? import <nixpkgs> {} }:
pkgs.mkShell {
  packages = with pkgs; [ jdk17_headless unzip zip curl python3 ];
  shellHook = ''
    export ANDROID_HOME="''${ANDROID_HOME:-/data/android-sdk}"
    export TMPDIR="$PWD/build/tmp"
    mkdir -p "$TMPDIR"
  '';
}
