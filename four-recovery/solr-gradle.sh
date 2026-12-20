#!/bin/bash
# Convenience launcher for Solr Gradle builds on this VM.
# Usage: solr-gradle.sh [gradle args...]   (run from ~/workspace/solr)
#
# Notes:
# - The sandbox's network namespace misroutes IPv6-mapped IPv4 loopback
#   (::ffff:127.0.0.1 goes out the external interface), which breaks Gradle
#   daemon IPC and any proxy connection to 127.0.0.1. Forcing the IPv4 stack
#   keeps that traffic on 127.0.0.1.
#   IMPORTANT: Gradle 9.7 drops custom -D flags from org.gradle.jvmargs when
#   forking the daemon (only -X/-XX/--add-exports and -Dfile.encoding survive),
#   so the IPv4 flag must ALSO be set via systemProp.java.net.preferIPv4Stack
#   in ~/.gradle/gradle.properties. JAVA_OPTS covers the client side.
#   Even that is not enough: systemProp arrives too late (the daemon's network
#   stack reads preferIPv4Stack at startup), so the daemon still runs dual-stack
#   and its proxy connection to 127.0.0.1 goes out as ::ffff:127.0.0.1, which the
#   sandbox misroutes externally. JAVA_TOOL_OPTIONS is honored by every JVM at
#   launch, before the network stack initializes, and Gradle cannot filter it,
#   so it is the reliable way to force IPv4 in the daemon (and test workers).
# - Direct use of the egress proxy fails for Gradle's Apache HttpClient
#   ("Connection reset" on the authenticated CONNECT tunnel), so all Gradle
#   HTTP goes through a local logging relay on 127.0.0.1:3129 that forwards
#   to the egress proxy (see ~/workspace/tools/proxy-relay.py). The relay
#   needs no auth from Gradle's point of view.
# - The egress proxy password rotates, so the relay target is read from the
#   environment on every invocation.
set -e
# Disk guard (Nick, 2026-10-07): at or above 85% used on a monitored
# filesystem the queue pauses; Gradle invocations refuse to start until
# cleanup brings usage back below the threshold. Clean tasks are exempt
# (they free space). DISK_GUARD_OFF=1 overrides deliberately.
if [ "${DISK_GUARD_OFF:-0}" != "1" ]; then
  case " $* " in
    *" clean "*|*":clean "*) : ;;
    *)
      if ! "$HOME/workspace/tools/disk-space-guard.sh" >/dev/null 2>&1; then
        echo "solr-gradle: DISK GUARD PAUSE: a monitored filesystem is at or above 85% used; the queue is paused until cleanup brings it below the threshold (readings in ~/workspace/tools/.disk-paused). Set DISK_GUARD_OFF=1 to override deliberately." >&2
        exit 3
      fi
      ;;
  esac
fi
export JAVA_HOME="$HOME/workspace/tools/jdk21/jdk-21.0.12.1+1"
export GRADLE_USER_HOME="$HOME/.gradle"
export PATH="$JAVA_HOME/bin:$HOME/workspace/tools/gradle-9.7.0/bin:$PATH"
export JAVA_OPTS="-Djava.net.preferIPv4Stack=true $JAVA_OPTS"
# See header comment: this is the only reliable way to get preferIPv4Stack
# into the Gradle daemon JVM at startup (Gradle 9.7 filters it out of
# org.gradle.jvmargs, and systemProp arrives too late for the network stack).
export JAVA_TOOL_OPTIONS="-Djava.net.preferIPv4Stack=true $JAVA_TOOL_OPTIONS"

# Make sure the local proxy relay is running (start it if not).
# The relay is started through a launcher with close_fds=True: a plain nohup start
# inherits every open fd of the caller, including the Solr test-queue flock fd, and
# the long-lived relay then holds the queue lock forever, starving later builds.
if ! python3 -c "import socket; socket.create_connection(('127.0.0.1', 3129), timeout=3).close()" 2>/dev/null; then
    RELAY_LOG=/tmp/relay.log python3 - << 'RELAYEOF'
import os, subprocess
log = open(os.environ["RELAY_LOG"], "ab")
subprocess.Popen(
    ["python3", os.path.expanduser("~/workspace/tools/proxy-relay.py")],
    stdout=log,
    stderr=subprocess.STDOUT,
    stdin=subprocess.DEVNULL,
    close_fds=True,
    start_new_session=True,
)
RELAYEOF
    sleep 1
fi

python3 - << 'EOF'
import os
lines = [
    "systemProp.http.proxyHost=127.0.0.1",
    "systemProp.http.proxyPort=3129",
    "systemProp.https.proxyHost=127.0.0.1",
    "systemProp.https.proxyPort=3129",
    "systemProp.http.nonProxyHosts=localhost",
    "systemProp.https.nonProxyHosts=localhost",
    # The egress proxy requires Basic auth on the CONNECT tunnel; the JDK
    # disables Basic for tunneling by default, so allow it explicitly.
    # (Applies to the relay's own upstream connection.)
    "systemProp.jdk.http.auth.tunneling.disabledSchemes=",
    # See header notes: -D in org.gradle.jvmargs is dropped for the daemon,
    # so set the IPv4-stack flag here to reach the daemon JVM.
    "systemProp.java.net.preferIPv4Stack=true",
    "org.gradle.daemon=true",
    # Solr's gradle/develocity.gradle enables the local build cache only when
    # the org.gradle.caching gradle property parses true; despite the comment
    # in that file suggesting a non-CI default of on, in practice the cache
    # stays disabled unless the property is set explicitly (verified
    # 2026-10-03: no build-cache-1 dir and no FROM-CACHE tasks without it;
    # --build-cache or this property turns it on). Setting it here makes
    # every worktree share one local cache under GRADLE_USER_HOME.
    "org.gradle.caching=true",
]
gh = os.path.expanduser("~/.gradle")
os.makedirs(gh, exist_ok=True)
with open(os.path.join(gh, "gradle.properties"), "w") as f:
    f.write("\n".join(lines) + "\n")
EOF

exec gradle "$@"
