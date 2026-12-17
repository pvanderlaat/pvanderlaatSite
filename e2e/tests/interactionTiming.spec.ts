import { test, expect, Page } from '@playwright/test';
import { execFileSync } from 'child_process';
import { E2E_TELEMETRY_DIR } from '../playwright.config';

// Element tracking in a real browser, against the built app:
// (a) cards on screen when /projects opens get impressions with path /projects, and a batched
//     click is stored at the moment it happened (the browser's t), not when its batch arrived;
// (b) batches go out about every 5 s while the tab stays visible;
// (c) a project opened from far down the grid opens at the top, so its back button is seen.
// A regular user agent keeps this spec's rows human (most other specs run as HeadlessChrome, a
// bot). It reads as Edge on Windows, so queries can tell this spec's rows from elements.spec.ts,
// which runs in parallel as Chrome on a Mac.
const MINE = "is_bot = 0 AND browser = 'Edge' AND os = 'Windows'";
test.use({
    userAgent: 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0',
    extraHTTPHeaders: { 'Accept-Language': 'en-US' },
    viewport: { width: 1280, height: 800 },
});

function rows(sql: string): string[] {
    return execFileSync('sqlite3', [`${E2E_TELEMETRY_DIR}/telemetry.db`, sql], { encoding: 'utf8' }).split('\n').filter(Boolean);
}

/** Records when each beacon is handed to the browser, and its type (Playwright can't read sendBeacon bodies). */
async function recordSends(page: Page) {
    await page.addInitScript(() => {
        const w = window as unknown as { __sends: { at: number; type: string }[] };
        w.__sends = [];
        const original = navigator.sendBeacon.bind(navigator);
        navigator.sendBeacon = (url: string | URL, data?: BodyInit | null) => {
            const at = Date.now();
            (data as Blob).text().then(t => w.__sends.push({ at, type: JSON.parse(t).type }));
            return original(url, data);
        };
    });
}

const sends = (page: Page) => page.evaluate(() => (window as unknown as { __sends: { at: number; type: string }[] }).__sends);

test('(a) cards on screen at /projects get impressions with path /projects; a batched click keeps its own time', async ({ page }) => {
    test.setTimeout(60_000);
    const since = Date.now() - 1_000;
    await page.goto('/home');
    await expect(page.getByText(/Hello, I'm Phillip/i)).toBeVisible();
    await page.getByRole('link', { name: 'My Work' }).click();
    await expect(page).toHaveURL(/\/projects$/);
    await expect(page.getByRole('heading', { name: 'Portfolio Site', level: 3 })).toBeVisible();
    await page.waitForTimeout(3_000); // no scrolling

    // Cards at least half on screen right now.
    const onScreen: string[] = await page.evaluate(() =>
        Array.from(document.querySelectorAll('[data-log="project-card"]')).filter(el => {
            const r = el.getBoundingClientRect();
            const h = Math.min(r.bottom, innerHeight) - Math.max(r.top, 0);
            const w = Math.min(r.right, innerWidth) - Math.max(r.left, 0);
            return h > 0 && w > 0 && (h * w) / (r.width * r.height) >= 0.5;
        }).map(el => el.getAttribute('data-log-id') ?? ''));
    expect(onScreen.length).toBeGreaterThan(1);
    expect(onScreen.length).toBeLessThan(12); // some cards are below the fold

    const clickedAt = Date.now();
    await page.locator('[data-log="project-open-button"]').first().click();
    await expect(page).toHaveURL(/\/projects\/\d+$/);

    const impressed = () => rows(
        `SELECT DISTINCT item_id FROM interactions WHERE ts >= ${since} AND ${MINE} AND kind = 'impression'`
        + ` AND name = 'project-card' AND path = '/projects' ORDER BY item_id`);
    await expect.poll(impressed, { timeout: 20_000, intervals: [1_000] }).toEqual(expect.arrayContaining(onScreen));
    expect(impressed().every(id => onScreen.includes(id)), `only cards that were on screen: ${impressed()}`).toBe(true);

    const clicks = rows(`SELECT path, ts FROM interactions WHERE ts >= ${since} AND ${MINE} AND kind = 'click' AND name = 'project-open-button'`);
    expect(clicks).toHaveLength(1);
    const [path, ts] = clicks[0].split('|');
    expect(path).toBe('/projects');
    // The click waited for the next 5 s batch, but is stored at the moment it happened.
    expect(Math.abs(Number(ts) - clickedAt)).toBeLessThan(1_000);
});

test('(b) batches go out about every 5 s while the tab stays visible', async ({ page }) => {
    test.setTimeout(60_000);
    await recordSends(page);
    await page.goto('/resume');
    const summary = page.locator('[data-log="resume-summary"]');
    await expect(summary).toBeVisible();
    const start = Date.now();
    while (Date.now() - start < 12_000) {
        await summary.click(); // a tracked click that doesn't navigate
        await page.waitForTimeout(1_000);
    }
    expect(await page.evaluate(() => document.visibilityState)).toBe('visible');
    const batches = (await sends(page)).filter(s => s.type === 'web.interaction').map(s => s.at - start);
    expect(batches.length, `interaction batches at ${JSON.stringify(batches)} ms`).toBeGreaterThanOrEqual(2);
    for (let i = 1; i < batches.length; i++) {
        const gap = batches[i] - batches[i - 1];
        expect(gap, `batches at ${JSON.stringify(batches)} ms`).toBeGreaterThan(4_000);
        expect(gap, `batches at ${JSON.stringify(batches)} ms`).toBeLessThan(6_000);
    }
});

test('(c) a project opened from far down the grid opens at the top, and its back button is seen', async ({ page }) => {
    test.setTimeout(60_000);
    const since = Date.now() - 1_000;
    await page.goto('/projects');
    const last = page.locator('[data-log="project-open-button"]').last();
    await last.scrollIntoViewIfNeeded();
    expect(await page.evaluate(() => scrollY)).toBeGreaterThan(200);
    const id = await last.getAttribute('data-log-id');
    await last.click();
    await expect(page).toHaveURL(new RegExp(`/projects/${id}$`));
    expect(await page.evaluate(() => scrollY)).toBe(0);
    await expect(page.locator('[data-log="project-back-button"]')).toBeInViewport();
    await page.waitForTimeout(1_500);
    await page.locator('[data-log="project-back-button"]').click();
    await expect.poll(() => rows(
        `SELECT kind FROM interactions WHERE ts >= ${since} AND ${MINE} AND name = 'project-back-button'`
        + ` AND item_id = '${id}' AND path = '/projects/${id}' ORDER BY kind`),
    { timeout: 20_000, intervals: [1_000] }).toEqual(['click', 'impression']);
});
