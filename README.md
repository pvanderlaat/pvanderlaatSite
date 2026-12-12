Mvn commands for testing
- mvn clean install
- mvn clean spring-boot:run -Dspring-boot.run.arguments="isDev"   → full clean + rebuild frontend + rebuild backend + run, WITHOUT running tests (preferred for local dev)
- mvn package -Dfrontend.skip=true → if you want to rebuild the java binary without rebuilding the frontend (takes a while)
- mvn spring-boot:run -Dspring-boot.run.arguments="isDev"

Docker commands for testing
- docker build --build-arg GIT_SHA=$(git rev-parse HEAD) -t pvandy-site .   (GIT_SHA is optional; it defaults to "unknown")
- docker run -p 127.0.0.1:8080:8080 -v $(pwd)/../pvandy-test.db:/pvandy-test.db -v $(pwd)/../resume:/resume -v $(pwd)/credentials.json:/credentials.json  pvandy-site isDev

Deploy (Raspberry Pi)
- The deploy job in .github/workflows/deploy.yml runs scripts/deploy.sh on the Pi on every push to main.
- It builds pvandy-site:latest (GIT_SHA passed as a build arg), replaces the pvandy-site container and any other container
  publishing port 8080 (others such as cloudflared survive), binds 8080 to 127.0.0.1, restarts unless stopped, mounts ../telemetry
  (created if missing) and /sys/class/thermal read-only, then prunes dangling images and build cache older than 7 days.
- ./scripts/tests/deploy.test.sh   → tests deploy.sh against a fake docker binary (no Docker or Pi needed)

Frontend commands (run from react-app/)
- npx tsc --noEmit          → type-check only, no output files (fast way to catch TS errors)
- npm run build             → full compile + bundle to production JS (outputs to react-app/build/)
- npm start                 → dev server with live reload and on-the-fly type checking
- npm test                  → run Jest tests interactively (watch mode)
- npm run test:ci           → run Jest tests once, non-interactive (used in CI)

Backend unit + integration tests (run from pvanderlaatSite/)
- mvn test -Dfrontend.skip=true          → run all Java tests (unit + Spring integration) without rebuilding the frontend (~7s)
- mvn test                               → run all Java tests AND rebuild the frontend first (slow)

E2E browser tests (run from e2e/)
- Prerequisites: build the JAR first with "mvn package -DskipTests", then seed the DB:
  sqlite3 /tmp/e2e-test.db < seed/seed.sql
- npm ci && npx playwright install --with-deps chromium   → one-time setup
- npx playwright test                    → run all Playwright tests headlessly (server auto-starts)
- npx playwright test --headed           → run with browser visible
- npx playwright show-report             → open last test report in browser

Run all tests at once (run from pvanderlaatSite/)
- ./scripts/run-all-tests.sh   → runs frontend unit, deploy script, backend unit+integration, and E2E tests in sequence and prints a unified pass/fail summary
