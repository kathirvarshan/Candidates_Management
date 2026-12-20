#!/bin/bash
# Compiles the application against the jars in lib/ and copies the resources.
# Used until the Maven build is added.
set -e
cd "$(dirname "$0")/.."
rm -rf out/classes
mkdir -p out/classes
find src/main/java -name '*.java' > out/sources.txt
javac -parameters -encoding UTF-8 -d out/classes -cp "lib/*" @out/sources.txt
cp -R src/main/resources/. out/classes/
echo "Build OK"
