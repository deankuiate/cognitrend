// k6 run -e BASE=http://localhost:8080 loadtest/k6.js
// Each virtual user registers once, then loops: record a session, fetch the trend.
import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  stages: [
    { duration: '30s', target: 50 },
    { duration: '1m', target: 50 },
    { duration: '10s', target: 0 },
  ],
  thresholds: { http_req_failed: ['rate<0.01'], http_req_duration: ['p(95)<300'] },
};

const BASE = __ENV.BASE || 'http://localhost:8080';
const JSON_H = { 'Content-Type': 'application/json' };

export function setup() { return {}; }

let token;
export default function () {
  if (!token) {
    const name = `load_${__VU}_${Date.now()}`;
    const r = http.post(`${BASE}/api/auth/register`, JSON.stringify({ username: name, password: 'load-test-pass-1' }), { headers: JSON_H });
    token = r.json('token');
  }
  const auth = { headers: { ...JSON_H, Authorization: `Bearer ${token}` } };
  const s = http.post(`${BASE}/api/sessions`, JSON.stringify({
    gameType: 'memory', reactionMs: 800 + Math.random() * 200, accuracy: 0.85,
    completionSec: 80, rtStd: 160,
  }), auth);
  check(s, { 'session 201': (r) => r.status === 201 });
  const t = http.get(`${BASE}/api/trend`, auth);
  check(t, { 'trend 200': (r) => r.status === 200 });
  sleep(0.2);
}
