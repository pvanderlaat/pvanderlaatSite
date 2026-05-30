import { test, expect } from '@playwright/test';

test.describe('Home page', () => {
    test('renders greeting with name', async ({ page }) => {
        await page.goto('/');
        await expect(page.getByText(/Hello, I'm Phillip/i)).toBeVisible();
    });

    test('renders title', async ({ page }) => {
        await page.goto('/');
        await expect(page.getByText('Software Engineer')).toBeVisible();
    });

    test('navigation bar has Home, Resume, and Projects links', async ({ page }) => {
        await page.goto('/');
        await expect(page.getByRole('link', { name: /home/i }).first()).toBeVisible();
        await expect(page.getByRole('link', { name: /resume/i }).first()).toBeVisible();
        await expect(page.getByRole('link', { name: /projects/i }).first()).toBeVisible();
    });

    test('clicking My Work navigates to /projects', async ({ page }) => {
        await page.goto('/');
        await page.getByRole('link', { name: /my work/i }).click();
        await expect(page).toHaveURL(/\/projects/);
        await expect(page.getByRole('heading', { name: /projects/i })).toBeVisible();
    });
});
