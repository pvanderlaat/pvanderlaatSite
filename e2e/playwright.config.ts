import { defineConfig, devices } from '@playwright/test';

const dbPath = process.env.DB_PATH || '/tmp/e2e-test.db';

export default defineConfig({
    testDir: './tests',
    timeout: 30_000,
    retries: process.env.CI ? 2 : 0,
    reporter: process.env.CI ? 'github' : 'list',

    use: {
        baseURL: 'http://localhost:8080',
        trace: 'on-first-retry',
    },

    projects: [
        {
            name: 'chromium',
            use: { ...devices['Desktop Chrome'] },
        },
    ],

    webServer: {
        command: `DB_PATH=${dbPath} java -jar ../target/pvandy-rest-service.jar isDev`,
        url: 'http://localhost:8080',
        reuseExistingServer: !process.env.CI,
        timeout: 120_000,
    },
});
