#!/usr/bin/env bash
# Rebuilds dist/DebugStick-1.0.1.litemod from src/.
# Needs: JDK 8, the 1.12.2 notch jar, LiteLoader 1.12.2 jar, MCP stable-39 srgs, LWJGL 2 jar.
set -euo pipefail
cd "$(dirname "$0")"

JDK="${JDK:-C:/Users/a/.jdks/corretto-1.8.0_512/bin}"
MCJAR="${MCJAR:-C:/Users/a/.gradle/caches/minecraft/net/minecraft/minecraft_merged/1.12.2/minecraft_merged-1.12.2.jar}"
LLJAR="${LLJAR:-build/liteloader-orig.jar}"
SRGDIR="${SRGDIR:-C:/Users/a/.gradle/caches/minecraft/de/oceanlabs/mcp/mcp_stable/39/1.12.2/srgs}"
ASM="${ASM:-build/tools/asm.jar}"
LWJGL="${LWJGL:-D:/Minecraft/1.12.2_liteloader_client/.minecraft/libraries/org/lwjgl/lwjgl/lwjgl/2.9.4-nightly-20150209/lwjgl-2.9.4-nightly-20150209.jar}"
GUAVA="${GUAVA:-D:/Minecraft/1.12.2_liteloader_client/.minecraft/libraries/com/google/guava/guava/21.0/guava-21.0.jar}"

mkdir -p build/tools dist
[ -f build/tools/asm.jar ] || cp "$ASM" build/tools/asm.jar
[ -f build/tools/lwjgl.jar ] || cp "$LWJGL" build/tools/lwjgl.jar
[ -f build/tools/guava.jar ] || cp "$GUAVA" build/tools/guava.jar
cp "$SRGDIR/notch-mcp.srg" build/notch-mcp.srg
cp "$SRGDIR/mcp-notch.srg" build/mcp-notch.srg

"$JDK/javac.exe" -encoding UTF-8 -cp "build/tools;build/tools/asm.jar" -d build/tools tools/Remap.java tools/Verify.java

"$JDK/java.exe" -cp "build/tools;build/tools/asm.jar" Remap "$MCJAR" build/mc-mcp.jar build/notch-mcp.srg
"$JDK/java.exe" -cp "build/tools;build/tools/asm.jar" Remap "$LLJAR" build/liteloader-mcp.jar build/notch-mcp.srg "$MCJAR"

find src/main/java -name "*.java" > build/sources.txt
rm -rf build/classes && mkdir -p build/classes
"$JDK/javac.exe" -encoding UTF-8 -source 1.8 -target 1.8 -proc:none -Xlint:none \
  -cp "build/mc-mcp.jar;build/liteloader-mcp.jar;build/tools/lwjgl.jar;build/tools/guava.jar" -d build/classes @build/sources.txt

rm -f build/classes.jar
"$JDK/jar.exe" cf build/classes.jar -C build/classes .
"$JDK/java.exe" -cp "build/tools;build/tools/asm.jar" Remap build/classes.jar build/obf.jar build/mcp-notch.srg build/mc-mcp.jar
"$JDK/java.exe" -cp "build/tools;build/tools/asm.jar" Verify build/obf.jar "$MCJAR" "$LLJAR"

rm -rf build/pkg && mkdir -p build/pkg
cp src/main/resources/litemod.json src/main/resources/mixins.debugstick.json \
   src/main/resources/mixins.debugstick.refmap.json src/main/resources/NOTICE.txt build/pkg/
cp -r src/main/resources/assets build/pkg/
(cd build/pkg && "$JDK/jar.exe" xf ../../build/obf.jar && rm -rf META-INF)

rm -f dist/DebugStick-1.0.1.litemod
"$JDK/jar.exe" cfM dist/DebugStick-1.0.1.litemod -C build/pkg .
"$JDK/java.exe" -cp "build/tools;build/tools/asm.jar" Verify dist/DebugStick-1.0.1.litemod "$MCJAR" "$LLJAR"
