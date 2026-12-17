import { test, expect } from '@playwright/test';

test.describe('Auth page', () => {
    test('renders the password form', async ({ page }) => {
        await page.goto('/auth');
        await expect(page.getByPlaceholder(/enter password/i)).toBeVisible();
        await expect(page.getByRole('button', { name: /submit/i })).toBeVisible();
    });

    test('shows an alert for incorrect password', async ({ page }) => {
        await page.goto('/auth');
        let alertMessage = '';
        page.on('dialog', async dialog => {
            alertMessage = dialog.message();
            await dialog.accept();
        });
        await page.getByPlaceholder(/enter password/i).fill('wrongpassword');
        await page.getByRole('button', { name: /submit/i }).click();
        await expect(page.getByPlaceholder(/enter password/i)).toBeVisible();
        expect(alertMessage).toContain('Incorrect password');
    });

    test('redirects to home on correct password', async ({ page }) => {
        await page.goto('/auth');
        await page.getByPlaceholder(/enter password/i).fill('testpassword');
        await page.getByRole('button', { name: /submit/i }).click();
        await expect(page).toHaveURL('/');
    });

    test('a new tab stays signed in, through an HttpOnly cookie', async ({ page, context }) => {
        await page.goto('/auth');
        await page.getByPlaceholder(/enter password/i).fill('testpassword');
        await page.getByRole('button', { name: /submit/i }).click();
        await expect(page).toHaveURL('/');

        const session = (await context.cookies()).find(c => c.name === 'pv_session');
        expect(session?.httpOnly).toBe(true);
        expect(session?.sameSite).toBe('Lax');

        const newTab = await context.newPage();
        await newTab.goto('/auth');
        await expect(newTab.getByRole('button', { name: /sign out/i })).toBeVisible();
    });

    test('signing out ends the session for every tab', async ({ page, context }) => {
        await page.goto('/auth');
        await page.getByPlaceholder(/enter password/i).fill('testpassword');
        await page.getByRole('button', { name: /submit/i }).click();
        await expect(page).toHaveURL('/');

        await page.goto('/auth');
        await page.getByRole('button', { name: /sign out/i }).click();
        await expect(page.getByPlaceholder(/enter password/i)).toBeVisible();

        const newTab = await context.newPage();
        await newTab.goto('/auth');
        await expect(newTab.getByPlaceholder(/enter password/i)).toBeVisible();
    });
});
