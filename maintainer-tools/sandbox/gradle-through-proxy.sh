#!/bin/sh
# Runs a Gradle build through a proxy that needs a user and password, as an AI assistant's sandbox may:
#   gradle-through-proxy.sh <project folder> <gradle arguments>
# Java sends a proxy's user and password only when given them as system properties, and turns off Basic
# authentication through a tunnel unless told not to. The password is never printed.
set -eu
dir="$1"
shift
proxy="${HTTPS_PROXY:-${https_proxy:-}}"
rest="${proxy#*://}"
credentials="${rest%@*}"
hostport="${rest##*@}"
user="${credentials%%:*}"
password="${credentials#*:}"
host="${hostport%:*}"
port="${hostport##*:}"
port="${port%/}"
properties="-Dhttp.proxyHost=$host -Dhttp.proxyPort=$port -Dhttps.proxyHost=$host -Dhttps.proxyPort=$port"
properties="$properties -Dhttp.proxyUser=$user -Dhttp.proxyPassword=$password"
properties="$properties -Dhttps.proxyUser=$user -Dhttps.proxyPassword=$password"
properties="$properties -Djdk.http.auth.tunneling.disabledSchemes= -Djdk.http.auth.proxying.disabledSchemes="
properties="$properties -Dhttp.nonProxyHosts=localhost|127.0.0.1"
cd "$dir"
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} $properties"
export GRADLE_OPTS="${GRADLE_OPTS:-} $properties"
exec ./gradlew "$@"
