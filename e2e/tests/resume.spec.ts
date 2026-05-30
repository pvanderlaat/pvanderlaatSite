import { test, expect } from '@playwright/test';

test.describe('Resume page', () => {
    test.beforeEach(async ({ page }) => {
        await page.goto('/resume');
    });

    test('renders Resume heading', async ({ page }) => {
        await expect(page.getByRole('heading', { name: /^resume$/i })).toBeVisible();
    });

    test('renders Summary section', async ({ page }) => {
        await expect(page.getByRole('heading', { name: 'Summary' })).toBeVisible();
        await expect(page.getByText(/full career summary/i)).toBeVisible();
    });

    test('renders Experience section with seeded role and company', async ({ page }) => {
        await expect(page.getByText('Experience')).toBeVisible();
        await expect(page.getByText('Senior Engineer')).toBeVisible();
        await expect(page.getByText('Acme Corp')).toBeVisible();
    });

    test('renders Education section', async ({ page }) => {
        await expect(page.getByText('Education')).toBeVisible();
        await expect(page.getByText('BS Computer Science')).toBeVisible();
        await expect(page.getByText('State University')).toBeVisible();
    });

    test('renders Skills section', async ({ page }) => {
        await expect(page.getByText('Skills')).toBeVisible();
        await expect(page.getByText('TypeScript')).toBeVisible();
    });

    test('shows Download 1-Page PDF button', async ({ page }) => {
        await expect(page.getByText(/download 1-page pdf/i)).toBeVisible();
    });
});
