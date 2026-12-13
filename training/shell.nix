{ pkgs ? import <nixpkgs> {} }:
pkgs.mkShell {
  packages = with pkgs; [ jdk17_headless python3 pkg-config libzim libxml2 ];
  shellHook = ''
    export TMPDIR="$PWD/build/tmp"
    mkdir -p "$TMPDIR"
  '';
}
