#!/usr/bin/env bash
#
# Builds, tests and installs the shared messaging library
# (nl.pitstop:pitstop-infrastructure-messaging) into your local Maven repository (~/.m2),
# so services built on your machine (IDE, `mvn package`) can resolve it.
# Docker builds do not need this: they get the library from pitstop-java-sdk-base:1.0.
#
# Usage:   scripts/install-messaging-lib.sh [extra Maven arguments]
#   e.g.   scripts/install-messaging-lib.sh -DskipTests
#
# The library targets Java 25, so the build must run on JDK 25. The JDK is picked as follows:
#   1. JAVA_HOME, if it is set and points to a JDK 25;
#   2. on macOS: `/usr/libexec/java_home -v 25`;
#   3. otherwise the script stops with an error (set JAVA_HOME to a JDK 25).
# Run it again after every change to infrastructure-messaging.
set -euo pipefail

cd "$(dirname "$0")/.."

required_major=25

# Prints the major version of the java binary in the given JDK home (e.g. "25"), or nothing.
java_major_version() {
    local jdk_home="$1"
    [[ -x "$jdk_home/bin/java" ]] || return 0
    # `java -XshowSettings:properties` prints e.g. "    java.specification.version = 25".
    "$jdk_home/bin/java" -XshowSettings:properties -version 2>&1 \
        | sed -n 's/^ *java\.specification\.version = //p'
}

jdk_home=""
if [[ -n "${JAVA_HOME:-}" && "$(java_major_version "$JAVA_HOME")" == "$required_major" ]]; then
    jdk_home="$JAVA_HOME"
elif [[ -x /usr/libexec/java_home ]] && /usr/libexec/java_home -v "$required_major" > /dev/null 2>&1; then
    jdk_home="$(/usr/libexec/java_home -v "$required_major")"
    if [[ -n "${JAVA_HOME:-}" ]]; then
        echo "JAVA_HOME ($JAVA_HOME) is not a JDK $required_major; using $jdk_home instead."
    fi
fi

if [[ -z "$jdk_home" ]]; then
    echo "ERROR: no JDK $required_major found. Install JDK $required_major (e.g. Eclipse Temurin)" >&2
    echo "       and set JAVA_HOME to it." >&2
    exit 1
fi

if ! command -v mvn > /dev/null 2>&1; then
    echo "ERROR: Maven (mvn) not found on the PATH. Install Maven 3.9+." >&2
    exit 1
fi

echo "Using JDK: $jdk_home"
JAVA_HOME="$jdk_home" mvn -B -f infrastructure-messaging/pom.xml install "$@"
