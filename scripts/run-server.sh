#!/usr/bin/env bash
set -euo pipefail

# Launch a local Paper 1.21 server with the built plugin symlinked into plugins/.
# Intended to be invoked via `nix run .#server` but works standalone in the dev shell.

PAPER_MC_VERSION="${PAPER_MC_VERSION:-1.21.4}"
PAPER_API="https://api.papermc.io/v2/projects/paper/versions/${PAPER_MC_VERSION}"

# When invoked via `nix run .#server`, this script lives in /nix/store (read-only).
# Run all build/runtime operations in the user's working directory instead.
ROOT="${RANDOMIZER_ROOT:-$PWD}"
if [[ ! -f "${ROOT}/pom.xml" ]]; then
  echo "[run-server] ERROR: run this from the project root (no pom.xml found at ${ROOT})." >&2
  echo "[run-server]        cd into the randomizer-plugin checkout and retry, or set RANDOMIZER_ROOT." >&2
  exit 1
fi
RUN_DIR="${ROOT}/run"
PLUGINS_DIR="${RUN_DIR}/plugins"
PAPER_JAR="${RUN_DIR}/paper-${PAPER_MC_VERSION}.jar"

mkdir -p "${PLUGINS_DIR}"

echo "[run-server] Building plugin with Maven..."
(cd "${ROOT}" && mvn -q -DskipTests package)

PLUGIN_JAR="$(find "${ROOT}/target" -maxdepth 1 -name 'randomizer-plugin-*.jar' ! -name '*-sources.jar' ! -name 'original-*' | head -n1)"
if [[ -z "${PLUGIN_JAR}" ]]; then
  echo "[run-server] ERROR: could not locate built plugin JAR in target/" >&2
  exit 1
fi
echo "[run-server] Plugin JAR: ${PLUGIN_JAR}"

if [[ ! -f "${PAPER_JAR}" ]]; then
  echo "[run-server] Fetching Paper ${PAPER_MC_VERSION} build info..."
  BUILD="$(curl -fsSL "${PAPER_API}" | jq -r '.builds[-1]')"
  FILENAME="paper-${PAPER_MC_VERSION}-${BUILD}.jar"
  URL="${PAPER_API}/builds/${BUILD}/downloads/${FILENAME}"
  echo "[run-server] Downloading ${URL}"
  curl -fSL -o "${PAPER_JAR}" "${URL}"
fi

# (Re)install plugin as a symlink so rebuilds are picked up on next launch.
ln -sfn "${PLUGIN_JAR}" "${PLUGINS_DIR}/randomizer-plugin.jar"

# Accept EULA for local testing (user is explicitly opting in by running this script).
echo "eula=true" > "${RUN_DIR}/eula.txt"

# Minimal server.properties if missing.
if [[ ! -f "${RUN_DIR}/server.properties" ]]; then
  cat > "${RUN_DIR}/server.properties" <<EOF
online-mode=false
motd=Randomizer Dev Server
max-players=8
spawn-protection=0
EOF
fi

echo "[run-server] Launching Paper..."
cd "${RUN_DIR}"
exec java -Xms1G -Xmx2G -jar "${PAPER_JAR}" --nogui
