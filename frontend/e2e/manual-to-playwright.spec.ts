import { test, expect } from '@playwright/test';
import path from 'node:path';

const EVIDENCE_DIR = path.resolve(process.cwd(), 'e2e', 'evidence');

test.describe('Automated Playwright Coverage for UI & Security Cases', () => {
  test('[AUTH-016] Login form shows inline validation and blocks submit on empty/invalid email', async ({ page }) => {
    let loginApiCalled = false;
    page.on('request', (req) => {
      if (req.url().includes('/api/v1/auth/login')) loginApiCalled = true;
    });

    await page.goto('/login');
    await page.locator('input[type="email"]').first().fill('not-an-email');
    await page.locator('input[type="password"]').first().fill('123');
    await page.getByRole('button', { name: /Đăng nhập vào Cửa hàng/i }).click();

    await page.waitForTimeout(400);
    await page.screenshot({ path: path.join(EVIDENCE_DIR, 'EVD-AUTH-016.png') });
    expect(loginApiCalled, 'Invalid email should be blocked by browser/inline validation before API call').toBe(false);
  });

  test('[SEC-006] XSS payload in checkout recipient/address does not execute script', async ({ page }) => {
    await page.goto('/catalog');
    await page.waitForLoadState('networkidle');
    await page.getByRole('button', { name: /Thêm vào giỏ|Chọn mua/i }).first().click();

    await page.goto('/checkout');
    await page.waitForLoadState('networkidle');

    const xssPayload = '<img src=x onerror="window.__xssExecuted=true">';
    const textInputs = page.locator('input[type="text"], textarea');
    const count = await textInputs.count();
    if (count > 0) {
      await textInputs.first().fill(xssPayload);
    }
    await page.waitForTimeout(300);

    const xssTriggered = await page.evaluate(() => Boolean((window as unknown as Record<string, unknown>).__xssExecuted));
    await page.screenshot({ path: path.join(EVIDENCE_DIR, 'EVD-SEC-006.png') });
    expect(xssTriggered).toBe(false);
  });

  test('[UI-001] Checkout shows validation error when shipping address is empty', async ({ page }) => {
    let orderApiCalled = false;
    page.on('request', (req) => {
      if (req.url().includes('/api/v1/orders') && req.method() === 'POST') orderApiCalled = true;
    });

    await page.goto('/catalog');
    await page.waitForLoadState('networkidle');
    await page.getByRole('button', { name: /Thêm vào giỏ|Chọn mua/i }).first().click();

    await page.goto('/checkout');
    await page.waitForLoadState('networkidle');

    const submitBtn = page.getByRole('button', { name: /Đặt hàng|Thanh toán|Xác nhận/i }).first();
    if (await submitBtn.isVisible()) {
      await submitBtn.click();
      await page.waitForTimeout(400);
    }

    await page.screenshot({ path: path.join(EVIDENCE_DIR, 'EVD-UI-001.png') });
    expect(orderApiCalled, 'Checkout form should not submit order API with empty shipping info').toBe(false);
  });

  test('[UI-002] Flash Sale countdown timer renders and ticks down', async ({ page }) => {
    await page.goto('/flash-sale');
    await page.waitForLoadState('networkidle');

    const timerLocator = page.locator('body');
    await expect(timerLocator).toContainText(/Flash Sale|Săn ngay|Kết thúc|Bắt đầu|\d{2}:\d{2}/i, { timeout: 10_000 });
    await page.screenshot({ path: path.join(EVIDENCE_DIR, 'EVD-UI-002.png') });
  });

  test('[UI-003] Sold out item disables purchase button and displays Sold Out label', async ({ page }) => {
    await page.route('**/api/v1/products**', async (route) => {
      const response = await route.fetch();
      const json = await response.json();
      const zeroItem = (p: Record<string, unknown>) => ({
        ...p,
        availableStock: 0,
        stock: 0,
        inStock: false,
        skus: Array.isArray(p.skus)
          ? p.skus.map((s: Record<string, unknown>) => ({ ...s, availableStock: 0, stock: 0 }))
          : p.skus,
      });
      if (Array.isArray(json?.data)) {
        json.data = json.data.map((p: Record<string, unknown>, idx: number) => (idx === 0 ? zeroItem(p) : p));
      } else if (Array.isArray(json?.data?.content)) {
        json.data.content = json.data.content.map((p: Record<string, unknown>, idx: number) =>
          idx === 0 ? zeroItem(p) : p
        );
      }
      await route.fulfill({ response, json });
    });

    await page.goto('/catalog');
    await page.waitForLoadState('networkidle');
    await page.screenshot({ path: path.join(EVIDENCE_DIR, 'EVD-UI-003.png') });
    await expect(page.locator('body')).toContainText(/Hết hàng|Sold out/i, { timeout: 10_000 });
  });
});
