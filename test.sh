#!/bin/bash
set -eu
cd "$(dirname "$0")"
export PATH="$JAVA_HOME/bin:$PATH"
D=$(mktemp -d)
trap 'rm -rf -- "$D"' EXIT
javac --release 8 -encoding UTF-8 -d "$D" src/ElmStream.java src/Skip.java src/RpmProtocol.java src/Trip.java src/Schedule.java src/Maneuver.java tests/*.java
java -ea -cp "$D" local.drive.dashboard.TripTest
java -ea -cp "$D" local.drive.dashboard.RulesTest
java -ea -cp "$D" local.drive.dashboard.RpmTest
java -ea -cp "$D" local.drive.dashboard.SkipTest
java -ea -cp "$D" local.drive.dashboard.ElmTest
