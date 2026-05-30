import { test, expect } from '@playwright/test';

test.describe('Project detail page', () => {
    test.beforeEach(async ({ page }) => {
        await page.goto('/projects/1');
    });

    test('renders seeded project title', async ({ page }) => {
        await expect(page.getByText('Portfolio Site')).toBeVisible();
    });

    test('renders project category', async ({ page }) => {
        await expect(page.getByText('Web')).toBeVisible();
    });

    test('renders technology tags', async ({ page }) => {
        await expect(page.getByText('React', { exact: true })).toBeVisible();
        await expect(page.getByText('TypeScript', { exact: true })).toBeVisible();
    });

    test('renders Back to Projects link', async ({ page }) => {
        await expect(page.getByText(/back to projects/i)).toBeVisible();
    });

    test('clicking Back to Projects returns to /projects', async ({ page }) => {
        await page.getByText(/back to projects/i).click();
        await expect(page).toHaveURL(/\/projects$/);
    });
});
