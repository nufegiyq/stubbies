#!/bin/bash
# Builds the stubby creepers: the plugin, the Geyser extension and both packs. Needs Python 3 with Pillow, and Java 25 or newer (javac and jar).
# Usage: bash build.sh /path/to/your/paper-server
# That server must have been started once with Geyser installed, so its libraries are there to build against.
set -e
S=$(cd "${1:?the folder of your Paper server}" && pwd); cd "$(dirname "$0")"
G=$(ls "$S"/plugins/Geyser-*.jar | head -1); CP="$(find -L "$S/libraries" "$S/versions" -name '*.jar' | tr '\n' ':')$G"
B=${JAVA_HOME:+$JAVA_HOME/bin/}; "${B}javac" -version > /dev/null 2>&1 || { echo "Java not found. Set JAVA_HOME to a Java 25 or newer."; exit 1; }
rm -rf plug/out ext/out; mkdir -p plug/out ext/out
python3 export.py        # writes both packs from models/
"${B}javac" -nowarn -d plug/out -cp "$CP" plug/src/stubbies/*.java
cp plug/plugin.yml plug/config.yml rig.txt stubbies-java.zip plug/out/
"${B}jar" cf Stubbies.jar -C plug/out .
"${B}javac" -nowarn -d ext/out -cp "$CP" ext/src/stubbies/*.java
cp ext/extension.yml looks.txt ext/out/
"${B}jar" cf StubbiesBedrock.jar -C ext/out .
echo "Done: Stubbies.jar, StubbiesBedrock.jar, stubbies.mcpack, stubbies-java.zip"
