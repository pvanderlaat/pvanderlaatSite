import { test, expect } from '@playwright/test';
import { execFileSync } from 'child_process';
import { E2E_TELEMETRY_DIR } from '../playwright.config';

// Telemetry phase 3 done-when, against the seeded project 1: scrolling the projects page and
// opening a project records an impression for each card seen and one click on
// project-open-button with that project's id. Checked in the server's telemetry.db.

// A regular (non-headless) user agent keeps this test's rows human; most other specs run as
// HeadlessChrome and are flagged as bots. Queries also match Chrome on macOS, because
// interactionTiming.spec.ts runs in parallel with human rows of its own (as Edge on Windows).
test.use({
    userAgent: 'Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36',
    extraHTTPHeaders: { 'Accept-Language': 'en-US' },
});

function interactionsSince(since: number): string[] {
    const sql = `SELECT kind || '|' || name || '|' || COALESCE(item_id, '') || '|' || COALESCE(parents, '') || '|' || path
                 FROM interactions WHERE ts >= ${since} AND is_bot = 0 AND browser = 'Chrome' AND os = 'macOS' ORDER BY kind, name`;
    const out = execFileSync('sqlite3', [`${E2E_TELEMETRY_DIR}/telemetry.db`, sql], { encoding: 'utf8' });
    return out.split('\n').filter(Boolean);
}

test('opening a project records card impressions and one open-button click', async ({ page }) => {
    test.setTimeout(45_000);
    const since = Date.now() - 1_000;
    await page.goto('/projects');
    await expect(page.getByRole('heading', { name: 'Portfolio Site', level: 3 })).toBeVisible();
    await page.waitForTimeout(1_500); // card 1 on screen for at least 1 s
    await page.mouse.wheel(0, 400);   // then scroll on to the cards below
    await page.waitForTimeout(1_500);
    await page.getByRole('heading', { name: 'Portfolio Site', level: 3 }).click();
    await expect(page).toHaveURL(/\/projects\/1$/);

    // Impressions are sent when the page view ends; batches go out every 5 s.
    await expect.poll(() => interactionsSince(since), { timeout: 20_000, intervals: [1_000] }).toEqual(expect.arrayContaining([
        'click|project-open-button|1|projects-grid > project-card|/projects',
        'impression|project-card|1|projects-grid|/projects',
        'impression|projects-grid|||/projects',
    ]));
    const clicks = interactionsSince(since).filter(r => r.startsWith('click|project-open-button|1|'));
    expect(clicks).toHaveLength(1);
});
