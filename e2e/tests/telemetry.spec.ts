import { test, expect, Page } from '@playwright/test';

// Playwright can't read a sendBeacon body, so wrap sendBeacon to keep a copy of each body
// (the real beacon is still sent).
async function recordBeacons(page: Page) {
    await page.addInitScript(() => {
        const w = window as unknown as { __beacons: string[] };
        w.__beacons = [];
        const original = navigator.sendBeacon.bind(navigator);
        navigator.sendBeacon = (url, data) => {
            if (data instanceof Blob) data.text().then(t => w.__beacons.push(t));
            return original(url, data);
        };
    });
}

/** Page view beacons only; interaction batches (phase 3) share the endpoint. */
const beaconBodies = (page: Page) =>
    page.evaluate(() => (window as unknown as { __beacons: string[] }).__beacons.map(b => JSON.parse(b))
        .filter((b: { type: string }) => b.type === 'web.pageview'));

// Telemetry phase 2, run in dev mode: no Cloudflare headers, telemetry.db in /tmp/e2e-telemetry.
test.describe('Telemetry', () => {
    test('a page load sends a page view beacon that the server accepts', async ({ page }) => {
        await recordBeacons(page);
        const beacon = page.waitForResponse(r => r.url().endsWith('/api/t/e') && r.request().method() === 'POST');
        await page.goto('/');
        expect((await beacon).status()).toBe(204);
        await expect.poll(() => beaconBodies(page)).toEqual([expect.objectContaining({ type: 'web.pageview', path: '/' })]);
    });

    test('a client-side route change sends another page view', async ({ page }) => {
        await recordBeacons(page);
        await page.goto('/');
        await expect(page.getByText(/Hello, I'm Phillip/i)).toBeVisible();
        await page.getByRole('link', { name: /resume/i }).first().click();
        await expect.poll(async () => (await beaconBodies(page)).map(b => b.path)).toEqual(['/', '/resume']);
    });

    test('sends nothing when Global Privacy Control is on', async ({ page }) => {
        await page.addInitScript(() => Object.defineProperty(navigator, 'globalPrivacyControl', { value: true }));
        let beacons = 0;
        page.on('request', r => { if (r.url().endsWith('/api/t/e')) beacons++; });
        await page.goto('/');
        await expect(page.getByText(/Hello, I'm Phillip/i)).toBeVisible();
        await page.waitForTimeout(500);
        expect(beacons).toBe(0);
    });

    test('the public /stats page renders', async ({ page }) => {
        await page.goto('/stats');
        await expect(page.getByRole('heading', { name: 'Site stats' })).toBeVisible();
        await expect(page.getByRole('region', { name: 'Top pages' })).toBeVisible();
    });

    test('/admin/telemetry without a token sends you to /auth', async ({ page }) => {
        await page.goto('/admin/telemetry');
        await expect(page).toHaveURL(/\/auth$/);
    });
});
