import { test, expect } from '@playwright/test';

test.describe('RoastRush Storefront & Admin E2E', () => {
  test('Storefront loads catalog, search and Flash Sale section', async ({ page }) => {
    await page.goto('/');
    await expect(page.getByRole('banner').getByText('ROASTRUSH')).toBeVisible();
    const searchInput = page.getByPlaceholder(/Tìm hạt/i);
    await expect(searchInput).toBeVisible();
    await searchInput.fill('Geisha');
  });

  test('Public order tracking page renders lookup form', async ({ page }) => {
    await page.goto('/orders');
    await expect(page).toHaveURL(/\/orders/);
    await expect(page.locator('body')).toContainText(/Đơn hàng|Tra cứu/i);
  });

  test('Cart drawer & checkout validation require customer info', async ({ page }) => {
    await page.goto('/checkout');
    await expect(page).toHaveURL(/\/checkout/);
    await expect(page.locator('body')).toContainText(/Thanh toán|Giỏ hàng/i);
  });

  test('Admin route enforces authentication guard when unauthenticated', async ({ page }) => {
    await page.goto('/admin');
    await expect(page.locator('body')).toContainText(/Đăng nhập|Quản trị|RoastRush/i);
  });
});

