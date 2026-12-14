#!/bin/bash
# Tests for scripts/deploy.sh. Runs it against a fake `docker` on PATH that logs every
# call, so no Docker daemon, Pi or Cloudflare is needed.
# Run from pvanderlaatSite/: ./scripts/tests/deploy.test.sh

set -u

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
DEPLOY="$SCRIPT_DIR/../deploy.sh"
FAILURES=0
TESTS=0

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

# Fake docker: appends each call to $DOCKER_LOG; `ps --filter publish=8080` prints
# $FAKE_PUBLISHED and any other `ps` prints $FAKE_PS, so tests can simulate host state.
mkdir -p "$WORK/bin"
cat > "$WORK/bin/docker" <<'EOF'
#!/bin/bash
echo "docker $*" >> "$DOCKER_LOG"
case "$1" in
    ps)
        if [[ " $* " == *" publish=8080 "* ]]; then
            [ -n "${FAKE_PUBLISHED:-}" ] && printf '%s\n' $FAKE_PUBLISHED
        else
            [ -n "${FAKE_PS:-}" ] && printf '%s\n' $FAKE_PS
        fi ;;
esac
exit 0
EOF
chmod +x "$WORK/bin/docker"

# run_deploy <name> [VAR=value ...]: runs deploy.sh in a fresh sandbox.
run_deploy() {
    CASE="$WORK/$1"; shift
    mkdir -p "$CASE/parent"
    export DOCKER_LOG="$CASE/docker.log"
    : > "$DOCKER_LOG"
    (cd "$CASE" && env PATH="$WORK/bin:$PATH" PARENT="$CASE/parent" "$@" bash "$DEPLOY") \
        > "$CASE/out.log" 2>&1
    RC=$?
}

check() { # check <description> <command...>
    TESTS=$((TESTS + 1))
    local desc="$1"; shift
    if "$@"; then echo "  ✓ $desc"; else echo "  ✗ $desc"; FAILURES=$((FAILURES + 1)); fi
}
logged()     { grep -qF -- "$1" "$DOCKER_LOG"; }
not_logged() { ! grep -qF -- "$1" "$DOCKER_LOG"; }
line_of()    { grep -nF -- "$1" "$DOCKER_LOG" | head -1 | cut -d: -f1; }
before()     { local a b; a=$(line_of "$1"); b=$(line_of "$2"); [ -n "$a" ] && [ -n "$b" ] && [ "$a" -lt "$b" ]; }

echo "deploy.sh: normal deploy"
run_deploy normal GIT_SHA=abc123
check "exits 0" [ "$RC" -eq 0 ]
check "creates the telemetry folder" [ -d "$CASE/parent/telemetry" ]
check "builds with the git SHA build arg, tagged only latest" \
    logged "docker build --build-arg GIT_SHA=abc123 -t pvandy-site:latest ."
check "does not tag the image with the SHA" not_logged "pvandy-site:abc123"
check "stops pvandy-site gracefully with a 15 s timeout" logged "docker stop -t 15 pvandy-site"
check "stops pvandy-site before removing it" before "docker stop -t 15 pvandy-site" "docker rm -f pvandy-site"
check "builds before stopping the running container" before "docker build" "docker stop -t 15 pvandy-site"
check "never stops any other container" [ "$(grep -c '^docker stop ' "$DOCKER_LOG")" -eq 1 ]
check "removes only the pvandy-site container" logged "docker rm -f pvandy-site"
check "never removes every container" not_logged "ps -aq)"
check "never runs system prune" not_logged "system prune"
check "binds port 8080 to localhost only" logged "-p 127.0.0.1:8080:8080"
check "does not bind 8080 on all interfaces" not_logged "-p 8080:8080"
check "names the container and sets the restart policy" \
    logged "docker run -d --name pvandy-site --restart unless-stopped"
check "caps the heap" logged "JAVA_TOOL_OPTIONS=-Xmx512m"
check "mounts the database" logged "-v $CASE/parent/pvandy.db:/pvandy.db"
check "mounts resume" logged "-v $CASE/parent/resume:/resume"
check "mounts credentials" logged "-v $CASE/parent/pvanderlaatSite/credentials.json:/credentials.json"
check "mounts the telemetry folder" logged "-v $CASE/parent/telemetry:/telemetry"
check "runs the latest image" logged "/telemetry pvandy-site:latest"
check "builds before removing the running container" \
    before "docker build" "docker rm -f pvandy-site"
check "never removes images by tag" not_logged "docker rmi"
check "looks for containers publishing 8080" logged "docker ps -q --filter publish=8080"
check "prunes only untagged images" logged "docker image prune -f"
check "never prunes all images" not_logged "prune -a"
check "prunes build cache older than a week" logged "docker builder prune -f --filter until=168h"
check "prunes images only after the new container starts" \
    before "docker run -d" "docker image prune -f"
check "prunes build cache after pruning images" \
    before "docker image prune -f" "docker builder prune"

echo "deploy.sh: first deploy after the legacy unnamed container"
run_deploy legacy GIT_SHA=abc123 FAKE_PS="deadbeef cafef00d"
check "exits 0" [ "$RC" -eq 0 ]
check "looks only for my-spring-app containers" logged "docker ps -aq --filter ancestor=my-spring-app"
check "removes the legacy containers" logged "docker rm -f deadbeef cafef00d"
check "removes legacy containers before starting the new one" \
    before "docker rm -f deadbeef" "docker run -d"

echo "deploy.sh: another container holds port 8080"
run_deploy published GIT_SHA=abc123 FAKE_PUBLISHED="0badc0de"
check "exits 0" [ "$RC" -eq 0 ]
check "removes the container publishing 8080" logged "docker rm -f 0badc0de"
check "frees 8080 after building" before "docker build" "docker rm -f 0badc0de"
check "frees 8080 before starting the new container" before "docker rm -f 0badc0de" "docker run -d"

echo "deploy.sh: no legacy container"
run_deploy nolegacy GIT_SHA=abc123
check "exits 0" [ "$RC" -eq 0 ]
check "only removes pvandy-site" [ "$(grep -c '^docker rm ' "$DOCKER_LOG")" -eq 1 ]

echo "deploy.sh: falls back to GITHUB_SHA"
run_deploy ghsha GITHUB_SHA=fff999
check "exits 0" [ "$RC" -eq 0 ]
check "uses GITHUB_SHA as the build arg" logged "--build-arg GIT_SHA=fff999"

echo "deploy.sh: missing SHA"
run_deploy nosha GIT_SHA= GITHUB_SHA=
check "fails" [ "$RC" -ne 0 ]
check "touches nothing" [ ! -s "$DOCKER_LOG" ]

echo "deploy.sh: workflow wiring"
WORKFLOW="$SCRIPT_DIR/../../.github/workflows/deploy.yml"
check "deploy.yml runs scripts/deploy.sh" grep -qF "run: ./scripts/deploy.sh" "$WORKFLOW"
check "deploy.yml passes the commit SHA" grep -qF 'GIT_SHA: ${{ github.sha }}' "$WORKFLOW"
check "deploy.yml has no blanket container removal" bash -c "! grep -qF 'docker ps -aq)' '$WORKFLOW'"
check "deploy.yml has no system prune" bash -c "! grep -qF 'system prune' '$WORKFLOW'"
check "deploy.sh is executable" [ -x "$DEPLOY" ]

DOCKERFILE="$SCRIPT_DIR/../../Dockerfile"
check "Dockerfile declares the GIT_SHA build arg" grep -qE '^ARG GIT_SHA' "$DOCKERFILE"
check "Dockerfile exposes GIT_SHA at runtime" grep -qF 'ENV GIT_SHA=$GIT_SHA' "$DOCKERFILE"

echo ""
echo "$((TESTS - FAILURES))/$TESTS passed"
[ "$FAILURES" -eq 0 ]
