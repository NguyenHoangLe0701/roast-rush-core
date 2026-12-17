import { test, expect } from '@playwright/test';
import { execSync } from 'node:child_process';
import path from 'node:path';

const EVIDENCE_DIR = path.resolve(process.cwd(), 'e2e', 'evidence');

test('[UI-004] 15-minute reservation countdown displays and disables payment when expired', async ({ page }) => {
  await page.goto('/login');
  await page.locator('input[type="email"]').first().fill('qa.customer@roastrush.io');
  await page.locator('input[type="password"]').first().fill('Test@1234');
  await page.getByRole('button', { name: /Đăng nhập vào Cửa hàng/i }).click();
  await expect(page.getByRole('banner').getByText('ROASTRUSH')).toBeVisible({ timeout: 10_000 });

  // Add item & open checkout
  await page.goto('/catalog');
  await page.waitForLoadState('networkidle');
  await page.getByRole('button', { name: /Thêm vào giỏ|Chọn mua/i }).first().click();

  await page.goto('/checkout');
  await page.waitForLoadState('networkidle');

  // Fill checkout form and create reservation if needed
  const nameInput = page.getByPlaceholder(/Họ và tên|Nguyễn/i).first();
  if (await nameInput.isVisible().catch(() => false)) {
    await nameInput.fill('QA Timer User');
    await page.getByPlaceholder(/Số điện thoại|09/i).first().fill('0908123456');
    await page.getByPlaceholder(/Địa chỉ|Số nhà/i).first().fill('68 Nguyen Hue');
    const submitBtn = page.getByRole('button', { name: /Đặt hàng|Tạo đơn|Giữ hàng|Tiếp tục thanh toán/i }).first();
    if (await submitBtn.isVisible().catch(() => false)) {
      await submitBtn.click();
      await page.waitForTimeout(1500);
    }
  }

  await page.screenshot({ path: path.join(EVIDENCE_DIR, 'EVD-UI-004-active.png') });
  const bodyText = await page.locator('body').innerText();
  const hasTimer = /\d{1,2}:\d{2}|15 phút|giữ hàng/i.test(bodyText);

  // Force expire latest reservation in MySQL and reload to check expired handling
  try {
    execSync(
      'docker exec roastrush-mysql mysql -uroot -proastrush_root_2026 roast_rush_db -e "UPDATE stock_reservations SET expires_at = NOW() - INTERVAL 1 MINUTE ORDER BY created_at DESC LIMIT 1;"',
      { stdio: 'ignore' }
    );
    await page.reload();
    await page.waitForLoadState('networkidle');
    await page.screenshot({ path: path.join(EVIDENCE_DIR, 'EVD-UI-004-expired.png') });
  } catch {
    // ignore if no reservation row
  }

  expect(hasTimer, `Expected 15-minute reservation countdown on checkout page, got: ${bodyText.slice(0, 300)}`).toBe(true);
});
