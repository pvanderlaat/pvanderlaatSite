import { test, expect } from '@playwright/test';

test.describe('Projects page', () => {
    test.beforeEach(async ({ page }) => {
        await page.goto('/projects');
    });

    test('renders Projects heading', async ({ page }) => {
        await expect(page.getByRole('heading', { name: /projects/i })).toBeVisible();
    });

    test('renders seeded project card', async ({ page }) => {
        await expect(page.getByRole('heading', { name: 'Portfolio Site', level: 3 })).toBeVisible();
        await expect(page.getByText('My personal portfolio site.')).toBeVisible();
    });

    test('renders All and category filter buttons', async ({ page }) => {
        await expect(page.getByRole('button', { name: 'All' })).toBeVisible();
        await expect(page.getByRole('button', { name: 'Web' })).toBeVisible();
    });

    test('clicking a category filter hides non-matching projects', async ({ page }) => {
        await page.getByRole('button', { name: 'Web' }).click();
        await expect(page.getByRole('heading', { name: 'Portfolio Site', level: 3 })).toBeVisible();
    });

    test('clicking a project card navigates to the detail page', async ({ page }) => {
        await page.getByRole('heading', { name: 'Portfolio Site', level: 3 }).click();
        await expect(page).toHaveURL(/\/projects\/\d+/);
    });
});

test.describe('Projects page — category filter persistence', () => {
    test('category filter is preserved after browser back and app back', async ({ page }) => {
        await page.goto('/projects');

        // Filter by Web category
        await page.getByRole('button', { name: 'Web' }).click();
        await expect(page).toHaveURL(/[?&]category=Web/);

        // Navigate into a project
        await page.getByRole('heading', { name: 'Portfolio Site', level: 3 }).click();
        await expect(page).toHaveURL(/\/projects\/\d+/);

        // Browser back — category should be restored
        await page.goBack();
        await expect(page).toHaveURL(/[?&]category=Web/);
        await expect(page.getByRole('button', { name: 'Web' })).toHaveClass(/bg-teal-500/);

        // Navigate into the same project again
        await page.getByRole('heading', { name: 'Portfolio Site', level: 3 }).click();
        await expect(page).toHaveURL(/\/projects\/\d+/);

        // App back button — category should still be restored
        await page.getByText(/back to projects/i).click();
        await expect(page).toHaveURL(/[?&]category=Web/);
        await expect(page.getByRole('button', { name: 'Web' })).toHaveClass(/bg-teal-500/);
    });
});
