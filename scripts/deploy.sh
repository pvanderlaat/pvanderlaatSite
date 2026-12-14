#!/bin/bash
# Deploys the site container on the Raspberry Pi (telemetry design, phase 1).
# Called by the deploy job in .github/workflows/deploy.yml from the repo checkout.
#
# - Replaces only the pvandy-site container; other containers (cloudflared) survive.
# - Binds port 8080 to 127.0.0.1 so it is reachable only by the host's tunnel.
# - Mounts the telemetry folder.
# - Frees port 8080 if any other container holds it.
# - Prunes dangling images and build cache older than a week.
#
# Environment:
#   GIT_SHA  commit being deployed (defaults to GITHUB_SHA); required
#   PARENT   folder holding pvandy.db, resume/, telemetry/ (defaults to the Pi's layout)

set -euo pipefail

GIT_SHA="${GIT_SHA:-${GITHUB_SHA:-}}"
if [ -z "$GIT_SHA" ]; then
    echo "deploy.sh: GIT_SHA (or GITHUB_SHA) must be set" >&2
    exit 1
fi

PARENT="${PARENT:-$(pwd)/../../../../pvanderlaatSiteParent}"
IMAGE=pvandy-site
CONTAINER=pvandy-site
LEGACY_IMAGE=my-spring-app

echo "Deploying $IMAGE:latest at $GIT_SHA (parent folder: $PARENT)"

mkdir -p "$PARENT/telemetry"

docker build --build-arg GIT_SHA="$GIT_SHA" -t "$IMAGE:latest" .

# One-time migration: before phase 1 the app ran as an unnamed container from the
# my-spring-app image, holding port 8080. Remove it so the new container can bind.
legacy_ids="$(docker ps -aq --filter "ancestor=$LEGACY_IMAGE" || true)"
if [ -n "$legacy_ids" ]; then
    echo "Removing legacy $LEGACY_IMAGE container(s): $legacy_ids"
    # shellcheck disable=SC2086 # one id per word
    docker rm -f $legacy_ids
fi

# Stop gracefully first: SIGTERM lets the app flush its telemetry queue (rm -f alone sends SIGKILL).
docker stop -t 15 "$CONTAINER" || true
docker rm -f "$CONTAINER" || true

# Frees port 8080 if any other container holds it.
docker ps -q --filter publish=8080 | xargs -r docker rm -f

docker run -d --name "$CONTAINER" --restart unless-stopped \
    -p 127.0.0.1:8080:8080 \
    -e JAVA_TOOL_OPTIONS="-Xmx512m" \
    -v "$PARENT/pvandy.db:/pvandy.db" \
    -v "$PARENT/resume:/resume" \
    -v "$PARENT/pvanderlaatSite/credentials.json:/credentials.json" \
    -v "$PARENT/telemetry:/telemetry" \
    "$IMAGE:latest"

docker image prune -f   # removes only untagged images (the previous :latest build)
docker builder prune -f --filter until=168h
