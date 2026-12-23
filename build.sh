#!/bin/sh
# Compiles against the small stand-in classes in stubs/ (they are not put in the jar).
set -e
cd "$(dirname "$0")"
rm -rf out && mkdir -p out/stubs out/mod
javac --release 8 -d out/stubs $(find stubs -name '*.java')
javac --release 8 -cp out/stubs -d out/mod $(find src -name '*.java')
cp resources/* out/mod/
jar --create --file nitroclient-1.0.4-fabric-1.14.2.jar -C out/mod .
