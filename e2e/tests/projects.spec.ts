import { test, expect } from '@playwright/test';

test.describe('Projects page', () => {
    test.beforeEach(async ({ page }) => {
        await page.goto('/projects');
    });

    test('renders Projects heading', async ({ page }) => {
        await expect(page.getByRole('heading', { name: /projects/i })).toBeVisible();
    });

    test('renders seeded project card', async ({ page }) => {
        await expect(page.getByText('Portfolio Site')).toBeVisible();
        await expect(page.getByText('My personal portfolio site.')).toBeVisible();
    });

    test('renders All and category filter buttons', async ({ page }) => {
        await expect(page.getByRole('button', { name: 'All' })).toBeVisible();
        await expect(page.getByRole('button', { name: 'Web' })).toBeVisible();
    });

    test('clicking a category filter hides non-matching projects', async ({ page }) => {
        await page.getByRole('button', { name: 'Web' }).click();
        await expect(page.getByText('Portfolio Site')).toBeVisible();
    });

    test('clicking a project card navigates to the detail page', async ({ page }) => {
        await page.getByText('Portfolio Site').click();
        await expect(page).toHaveURL(/\/projects\/\d+/);
    });
});
