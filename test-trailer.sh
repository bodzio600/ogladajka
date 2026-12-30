#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
J=/opt/homebrew/opt/openjdk@17/bin
mkdir -p build/test
"$J/javac" -encoding UTF-8 -d build/test Trailer.java Version.java TrailerTest.java
"$J/java" -Dfile.encoding=UTF-8 -cp build/test pl.ogladajka.TrailerTest "$@"
