#!/bin/bash
set -eu
cd "$(dirname "$0")"
if [ -n "${JAVA_HOME:-}" ]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
D=$(mktemp -d)
trap 'rm -rf -- "$D"' EXIT
javac --release 8 -encoding UTF-8 -d "$D" src/PlaybackStatus.java src/FixPolicy.java src/Skip.java src/Schedule.java src/Maneuver.java tests/*.java
java -ea -cp "$D" local.drive.dashboard.RulesTest
java -ea -cp "$D" local.drive.dashboard.SkipTest
java -ea -cp "$D" local.drive.dashboard.InputTest
java -ea -cp "$D" local.drive.dashboard.PlaybackStatusTest
