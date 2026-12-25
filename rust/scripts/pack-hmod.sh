#!/usr/bin/env bash
# Packs Nitro Client (Rust edition) into one .hmod per supported Horizon nightly.
# A native .hmod is source: the Horizon launcher compiles it on the player's PC against the
# pinned build, and one package fits exactly one nightly, so each pin gets its own file.
# Usage: rust/scripts/pack-hmod.sh [output-dir]      (needs: bash, zip, sed)
set -euo pipefail

here="$(cd "$(dirname "$0")/.." && pwd)/nitroclient"
out="${1:-$here/../dist}"
mkdir -p "$out"
out="$(cd "$out" && pwd)"
version="$(sed -n 's/^version = "\(.*\)"/\1/p' "$here/horizon-mod.toml" | head -1)"
mixins="4b21053b491513f3991272cca1898e39889de06c"

# short-name  game  full Horizon commit
pins=(
  "c666da0 26.3   c666da0ce8ba97d5542e9d321d40f9df10455e29"
  "4d72ee1 26.4.1 4d72ee15124290ff73153c4e6ae696e730b69484"
  "fe2aeab 26.4.1 fe2aeab55844548807f4d4569ef6d4eae54906b1"
)

for pin in "${pins[@]}"; do
  read -r short game sha <<<"$pin"
  stage="$(mktemp -d)"
  cp -r "$here/Cargo.toml" "$here/src" "$here/assets" "$stage/"
  sed -e "s/^game = .*/game = \"$game\"/" \
      -e "s/^horizon = .*/horizon = \"$sha\"/" \
      -e "s/^mixins = .*/mixins = \"$mixins\"/" \
      "$here/horizon-mod.toml" > "$stage/horizon-mod.toml"
  file="$out/nitroclient-rust-$version-mc$game-nightly-$short.hmod"
  rm -f "$file"
  (cd "$stage" && zip -qr -X "$file" horizon-mod.toml Cargo.toml src assets)
  rm -rf "$stage"
  echo "$file"
done
