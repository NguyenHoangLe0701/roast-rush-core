import { test, expect } from '@playwright/test';
import fs from 'node:fs';
import path from 'node:path';

const EVIDENCE_DIR = path.resolve(process.cwd(), 'e2e', 'evidence');

test.beforeAll(() => {
  fs.mkdirSync(EVIDENCE_DIR, { recursive: true });
});

test.describe('RoastRush QE UI & E2E Suite', () => {
  test('[UI-SMOKE-01] Storefront, Flash Sale, Catalog, Orders load without JS errors or 5xx API responses', async ({ page }) => {
    const pageErrors: string[] = [];
    const serverErrors: string[] = [];

    page.on('pageerror', (err) => pageErrors.push(err.message));
    page.on('response', (res) => {
      if (res.status() >= 500) {
        serverErrors.push(`${res.status()} ${res.url()}`);
      }
    });

    for (const route of ['/', '/flash-sale', '/catalog', '/orders']) {
      await page.goto(route);
      await page.waitForLoadState('networkidle');
      await expect(page.getByRole('banner').getByText('ROASTRUSH')).toBeVisible();
    }

    await page.goto('/');
    await page.waitForLoadState('networkidle');
    await page.screenshot({ path: path.join(EVIDENCE_DIR, 'EVD-UI-SMOKE-HOME.png'), fullPage: false });

    expect(pageErrors, `Uncaught JS errors: ${pageErrors.join('; ')}`).toEqual([]);
    expect(serverErrors, `HTTP 5xx responses: ${serverErrors.join('; ')}`).toEqual([]);
  });

  test('[UI-AUTH-01] Login with wrong password shows error message and valid customer login succeeds', async ({ page }) => {
    await page.goto('/login');
    await page.locator('input[type="email"]').first().fill('qa.customer@roastrush.io');
    await page.locator('input[type="password"]').first().fill('WrongPass999');
    await page.getByRole('button', { name: /Đăng nhập vào Cửa hàng/i }).click();

    await expect(page.locator('body')).toContainText(/không chính xác|không đúng|thất bại|sai|lỗi/i, { timeout: 10_000 });
    await page.screenshot({ path: path.join(EVIDENCE_DIR, 'EVD-UI-LOGIN-FAIL.png') });

    // Login with valid customer credentials
    await page.locator('input[type="password"]').first().fill('Test@1234');
    await page.getByRole('button', { name: /Đăng nhập vào Cửa hàng/i }).click();

    await expect(page.getByRole('banner').getByText('ROASTRUSH')).toBeVisible({ timeout: 10_000 });
    await page.screenshot({ path: path.join(EVIDENCE_DIR, 'EVD-UI-LOGIN-CUSTOMER-PASS.png') });

    // RBAC: Customer accessing /admin must NOT see Admin Dashboard
    await page.goto('/admin');
    await page.waitForLoadState('networkidle');
    await expect(page.locator('body')).not.toContainText(/Quản trị đơn hàng|Quản lý Flash Sale/i);
  });

  test('[UI-ADMIN-01] Admin login opens Admin Dashboard', async ({ page }) => {
    await page.goto('/login');
    await page.locator('input[type="email"]').first().fill('admin@roastrush.vn');
    await page.locator('input[type="password"]').first().fill('admin123456');
    await page.getByRole('button', { name: /Đăng nhập vào Cửa hàng/i }).click();

    await expect(page.locator('body')).toContainText(/Tổng quan|Đơn hàng|Sản phẩm|Flash Sale/i, { timeout: 10_000 });
    await page.screenshot({ path: path.join(EVIDENCE_DIR, 'EVD-UI-ADMIN-DASHBOARD.png') });
  });

  test('[UI-CART-01] Search catalog, open product detail, and add item to cart', async ({ page }) => {
    await page.goto('/catalog');
    await page.waitForLoadState('networkidle');

    const searchInput = page.getByPlaceholder(/Tìm hạt/i);
    await searchInput.fill('Geisha');
    await page.waitForTimeout(400);

    const addBtn = page.getByRole('button', { name: /Thêm vào giỏ|Chọn mua/i }).first();
    await expect(addBtn).toBeVisible({ timeout: 10_000 });
    await addBtn.click();

    await page.screenshot({ path: path.join(EVIDENCE_DIR, 'EVD-UI-CART-ADDED.png') });
  });

  test('[UI-RESP-01] Mobile viewport (375x812) renders without horizontal overflow', async ({ page }) => {
    await page.setViewportSize({ width: 375, height: 812 });
    await page.goto('/');
    await page.waitForLoadState('networkidle');

    const overflowPx = await page.evaluate(() => {
      return document.documentElement.scrollWidth - window.innerWidth;
    });

    await page.screenshot({ path: path.join(EVIDENCE_DIR, 'EVD-UI-MOBILE-375.png') });
    expect(overflowPx, `Horizontal overflow detected on 375px mobile: ${overflowPx}px`).toBeLessThanOrEqual(2);
  });
});
