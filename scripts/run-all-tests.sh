#!/bin/bash
# Runs all test suites and prints a unified summary.
# Run from the pvanderlaatSite/ directory: ./scripts/run-all-tests.sh

set -o pipefail

PASS="\033[0;32m✓\033[0m"
FAIL="\033[0;31m✗\033[0m"

FRONTEND_RC=0
BACKEND_RC=0
E2E_RC=0
SCRIPTS_RC=0

# ── 1. Frontend unit tests ────────────────────────────────────────────────────
echo ""
echo "══════════════════════════════════════════════"
echo " Frontend unit tests"
echo "══════════════════════════════════════════════"
(cd react-app && npm run test:ci)
FRONTEND_RC=$?

# ── 2. Deploy script tests ───────────────────────────────────────────────────
echo ""
echo "══════════════════════════════════════════════"
echo " Deploy script tests"
echo "══════════════════════════════════════════════"
./scripts/tests/deploy.test.sh
SCRIPTS_RC=$?

# ── 3. Backend unit + integration tests ──────────────────────────────────────
echo ""
echo "══════════════════════════════════════════════"
echo " Backend unit + integration tests"
echo "══════════════════════════════════════════════"
mvn test -Dfrontend.skip=true
BACKEND_RC=$?

# ── 4. E2E browser tests ──────────────────────────────────────────────────────
echo ""
echo "══════════════════════════════════════════════"
echo " E2E browser tests"
echo "══════════════════════════════════════════════"

echo "Building JAR..."
mvn package -DskipTests -Dfrontend.skip=true -q
JAR_RC=$?

if [ $JAR_RC -ne 0 ]; then
    echo "JAR build failed — skipping E2E tests."
    E2E_RC=1
else
    echo "Seeding E2E database..."
    sqlite3 /tmp/e2e-test.db < e2e/seed/seed.sql

    (cd e2e && npx playwright test)
    E2E_RC=$?
fi

# ── Summary ───────────────────────────────────────────────────────────────────
echo ""
echo "══════════════════════════════════════════════"
echo " TEST SUMMARY"
echo "══════════════════════════════════════════════"
[ $FRONTEND_RC -eq 0 ] && echo -e " $PASS  Frontend unit tests" \
                        || echo -e " $FAIL  Frontend unit tests"
[ $SCRIPTS_RC -eq 0 ]  && echo -e " $PASS  Deploy script tests" \
                        || echo -e " $FAIL  Deploy script tests"
[ $BACKEND_RC -eq 0 ]  && echo -e " $PASS  Backend unit + integration tests" \
                        || echo -e " $FAIL  Backend unit + integration tests"
[ $E2E_RC -eq 0 ]      && echo -e " $PASS  E2E browser tests" \
                        || echo -e " $FAIL  E2E browser tests"
echo ""

[ $FRONTEND_RC -ne 0 ] || [ $SCRIPTS_RC -ne 0 ] || [ $BACKEND_RC -ne 0 ] || [ $E2E_RC -ne 0 ] && exit 1
exit 0
