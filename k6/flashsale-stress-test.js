import http from 'k6/http';
import { check, group, sleep } from 'k6';
import { Rate, Trend } from 'k6/metrics';

const server5xxRate = new Rate('server_5xx_rate');
const flashSaleDuration = new Trend('flashsale_reserve_duration_ms');
const webhookDuration = new Trend('webhook_idempotency_duration_ms');

const API_BASE_URL = __ENV.API_BASE_URL || 'http://localhost:8080';
const FLASH_SALE_ID = __ENV.FLASH_SALE_ID || '1';
const PEAK_VUS = Number(__ENV.PEAK_VUS || 500);

export const options = {
  scenarios: {
    flashsale_rush: {
      executor: 'ramping-vus',
      startVUs: 10,
      stages: [
        { duration: '15s', target: Math.max(20, Math.floor(PEAK_VUS / 4)) },
        { duration: '30s', target: PEAK_VUS },
        { duration: '15s', target: 0 },
      ],
      exec: 'flashSaleRush',
    },
    webhook_idempotency_storm: {
      executor: 'constant-vus',
      vus: 20,
      duration: '30s',
      startTime: '10s',
      exec: 'webhookIdempotencyStorm',
    },
  },
  thresholds: {
    http_req_duration: ['p(95)<600'],
    server_5xx_rate: ['rate<0.005'],
  },
};

export function flashSaleRush() {
  group('Storefront Catalog & Flash Sale Rush', () => {
    const catalogRes = http.get(`${API_BASE_URL}/api/v1/products?page=0&size=12`, {
      headers: { Accept: 'application/json' },
    });
    server5xxRate.add(catalogRes.status >= 500);
    check(catalogRes, {
      'catalog status 200 or 429': (r) => r.status === 200 || r.status === 429,
    });

    const activeRes = http.get(`${API_BASE_URL}/api/v1/flash-sales/active`, {
      headers: { Accept: 'application/json' },
    });
    server5xxRate.add(activeRes.status >= 500);

    const idemKey = `k6-fs-${__VU}-${__ITER}-${Date.now()}`;
    const reserveRes = http.post(
      `${API_BASE_URL}/api/v1/flash-sales/${FLASH_SALE_ID}/reserve`,
      JSON.stringify({ quantity: 1 }),
      {
        headers: {
          'Content-Type': 'application/json',
          'X-Idempotency-Key': idemKey,
        },
      }
    );

    flashSaleDuration.add(reserveRes.timings.duration);
    server5xxRate.add(reserveRes.status >= 500);

    check(reserveRes, {
      'no 5xx on flash sale reserve (200/400/401/409/429 allowed)': (r) =>
        r.status < 500,
    });
  });

  sleep(0.2);
}

export function webhookIdempotencyStorm() {
  group('Duplicate Payment Webhook Idempotency', () => {
    const fixedTxId = __ENV.TEST_WEBHOOK_TX_ID || 'K6-VIETQR-IDEM-2026';
    const fixedOrderCode = __ENV.TEST_ORDER_CODE || 'RR-K6-0001';
    const payload = JSON.stringify({
      id: fixedTxId,
      gateway: 'VietQR',
      transferType: 'in',
      transferAmount: 350000,
      content: fixedOrderCode,
      referenceCode: fixedTxId,
      idempotencyKey: `idem-${fixedTxId}`,
    });

    const res = http.post(`${API_BASE_URL}/api/v1/payments/webhooks/vietqr`, payload, {
      headers: {
        'Content-Type': 'application/json',
        'X-Idempotency-Key': `idem-${fixedTxId}`,
      },
    });

    webhookDuration.add(res.timings.duration);
    server5xxRate.add(res.status >= 500);

    check(res, {
      'webhook never returns 5xx': (r) => r.status < 500,
    });
  });

  sleep(0.3);
}

