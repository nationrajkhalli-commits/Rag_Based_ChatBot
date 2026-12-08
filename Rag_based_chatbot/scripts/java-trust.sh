#!/usr/bin/env bash
# Java trusts the JDK cacerts file. curl trusts the macOS certificate store.
# On this network Maven Central is presented with a Zscaler certificate, so
# Java refuses the connection until that chain is added. This writes a local
# trust store under .truststore/ and points the JVM at it. Nothing here is committed.
#
# Safe to source from bash or zsh, from the project directory:
#   source scripts/java-trust.sh

if [ -n "${RAG_ROOT:-}" ]; then
  ROOT="$RAG_ROOT"
elif [ -f "./pom.xml" ] && [ -f "./scripts/java-trust.sh" ]; then
  ROOT="$PWD"
else
  echo "Run source scripts/java-trust.sh from the rag-based-chatbot directory." >&2
  return 1 2>/dev/null || exit 1
fi

if [ -z "${JAVA_HOME:-}" ] && [ -x "$HOME/.sdkman/candidates/java/current/bin/java" ]; then
  JAVA_HOME="$HOME/.sdkman/candidates/java/current"
  export JAVA_HOME
fi
if [ -n "${JAVA_HOME:-}" ]; then
  export PATH="$JAVA_HOME/bin:$PATH"
fi

CACERTS=""
if [ -n "${JAVA_HOME:-}" ] && [ -f "$JAVA_HOME/lib/security/cacerts" ]; then
  CACERTS="$JAVA_HOME/lib/security/cacerts"
elif [ -n "${JAVA_HOME:-}" ] && [ -f "$JAVA_HOME/jre/lib/security/cacerts" ]; then
  CACERTS="$JAVA_HOME/jre/lib/security/cacerts"
fi

mkdir -p "$ROOT/.truststore"
LOCAL_CACERTS="$ROOT/.truststore/cacerts"

if [ -n "$CACERTS" ]; then
  cp "$CACERTS" "$LOCAL_CACERTS"
  python3 - "$ROOT/.truststore" << 'PY'
import os, subprocess, sys
dest = sys.argv[1]
proc = subprocess.run(
    ["openssl", "s_client", "-showcerts", "-connect", "repo.maven.apache.org:443", "-servername", "repo.maven.apache.org"],
    input=b"",
    stdout=subprocess.PIPE,
    stderr=subprocess.DEVNULL,
)
text = proc.stdout.decode("latin1")
certs = []
current = []
inside = False
for line in text.splitlines():
    if "BEGIN CERTIFICATE" in line:
        inside = True
        current = [line]
    elif "END CERTIFICATE" in line and inside:
        current.append(line)
        certs.append("\n".join(current) + "\n")
        inside = False
    elif inside:
        current.append(line)
for index, cert in enumerate(certs, 1):
    path = os.path.join(dest, "chain-%s.pem" % index)
    with open(path, "w") as handle:
        handle.write(cert)
print("Imported TLS chain certificates:", len(certs))
PY
  find "$ROOT/.truststore" -name 'chain-*.pem' | while IFS= read -r pem; do
    alias_name="local-proxy-$(basename "$pem" .pem)"
    keytool -importcert -noprompt -alias "$alias_name" \
      -keystore "$LOCAL_CACERTS" -storepass changeit -file "$pem" >/dev/null 2>&1 || true
    rm -f "$pem"
  done
fi

if [ -f "$LOCAL_CACERTS" ]; then
  JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Djavax.net.ssl.trustStore=$LOCAL_CACERTS -Djavax.net.ssl.trustStorePassword=changeit"
  export JAVA_TOOL_OPTIONS
  echo "Java trust store: $LOCAL_CACERTS"
fi
