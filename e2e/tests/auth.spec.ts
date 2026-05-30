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
});
