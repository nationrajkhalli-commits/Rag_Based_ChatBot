#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

if [[ -z "${JAVA_HOME:-}" && -x "$HOME/.sdkman/candidates/java/current/bin/java" ]]; then
  export JAVA_HOME="$HOME/.sdkman/candidates/java/current"
fi
if [[ -n "${JAVA_HOME:-}" ]]; then
  export PATH="$JAVA_HOME/bin:$PATH"
fi

RAG_ROOT="$(cd "$(dirname "$0")" && pwd)"
export RAG_ROOT
# shellcheck disable=SC1091
source "$RAG_ROOT/scripts/java-trust.sh"

echo "Using $(java -version 2>&1 | head -n 1)"
echo "JAVA_HOME=${JAVA_HOME:-<not set>}"
exec mvn spring-boot:run
