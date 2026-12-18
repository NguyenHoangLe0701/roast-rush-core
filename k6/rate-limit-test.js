import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';

// SEC-008: Verify API Gateway distributed rate limit (20 requests / 60s on POST /api/v1/orders/reserve)
const allowedBeforeLimit = new Counter('sec008_allowed_before_limit');
const blocked429 = new Counter('sec008_blocked_429_rate_limited');

const API_BASE_URL = __ENV.API_BASE_URL || 'http://localhost:18080';

export const options = {
  vus: 5,
  iterations: 80,
  thresholds: {
    sec008_blocked_429_rate_limited: ['count>=55'],
  },
};

export default function () {
  const res = http.post(
    `${API_BASE_URL}/api/v1/orders/reserve`,
    JSON.stringify({ quantity: 1 }),
    { headers: { 'Content-Type': 'application/json' } }
  );

  if (res.status === 429) {
    blocked429.add(1);
  } else {
    allowedBeforeLimit.add(1);
  }

  check(res, {
    'status is 429 or allowed (<500)': (r) => r.status === 429 || r.status < 500,
  });
}

