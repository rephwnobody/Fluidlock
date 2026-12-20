#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
javac --release 17 -d "$classes" \
  app/src/main/java/dev/saffet/fluidlock/ElasticPhysics.java tests/ElasticPhysicsTest.java
java -cp "$classes" dev.saffet.fluidlock.ElasticPhysicsTest
