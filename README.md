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
  (created if missing), then prunes dangling images and build cache older than 7 days.
- ./scripts/tests/deploy.test.sh   → tests deploy.sh against a fake docker binary (no Docker or Pi needed)

Telemetry (phase 2: visitor analytics)
- telemetry.db lives in /telemetry in production and in ../telemetry in dev (override with -DTELEMETRY_DIR=... or the
  TELEMETRY_DIR env var). The folder is created if missing; if it can't be opened, telemetry is disabled and the site still works.
- Without Cloudflare in front (local dev), events have no geo fields and ip_source=peer.
- Public stats: /stats (GET /api/stats/summary). Admin: /admin/telemetry (sign in at /auth first). The session is an HttpOnly cookie, shared by every tab; it ends after 2 hours idle or 24 hours in all, on restart, or when you sign out at /auth.
- Element tracking (phase 3): add data-log="name" (and data-log-id="item") to any element to record its impressions
  (>= 50% on screen for >= 1 s, once per page view) and clicks. Names must match ^[a-z0-9-]{1,48}$, ids <= 32 characters.
  Top-level tagged elements (no tagged ancestor) are treated as page sections for the scroll-depth view.
- Event time: page views and interaction items carry `t`, the browser's epoch ms when they happened. The server stores it as
  `ts` when it is within the last 15 minutes and at most 60 s ahead; otherwise it uses the arrival time.
- All rollup hours and days are UTC. Rollups run at 20 past each hour (an hour is rolled up once 16 minutes have passed since
  it ended, so late events with a browser time still count); raw rows are pruned nightly at 03:30 UTC after 90 days.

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
