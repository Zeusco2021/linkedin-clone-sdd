/**
 * k6 Load Test — LinkedIn Clone
 * Simulates 1,000+ concurrent users across 7 scenarios.
 * Peak VUs: login(200) + feed(300) + post(150) + search(200) + profile(150) + messaging(100) + jobs(100) = 1,200
 *
 * Run:
 *   BASE_URL=https://api.linkedin-clone.com k6 run k6-load-test.js
 */

import http from 'k6/http';
import { check, sleep } from 'k6';
import { SharedArray } from 'k6/data';
import { randomItem } from 'https://jslib.k6.io/k6-utils/1.4.0/index.js';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

// ── Options ───────────────────────────────────────────────────────────────────
export const options = {
  scenarios: {
    login: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '5m', target: 200 },
        { duration: '10m', target: 200 },
        { duration: '5m', target: 0 },
      ],
      exec: 'loginScenario',
    },
    view_feed: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '5m', target: 300 },
        { duration: '10m', target: 300 },
        { duration: '5m', target: 0 },
      ],
      exec: 'viewFeedScenario',
    },
    create_post: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '5m', target: 150 },
        { duration: '10m', target: 150 },
        { duration: '5m', target: 0 },
      ],
      exec: 'createPostScenario',
    },
    search: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '5m', target: 200 },
        { duration: '10m', target: 200 },
        { duration: '5m', target: 0 },
      ],
      exec: 'searchScenario',
    },
    view_profile: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '5m', target: 150 },
        { duration: '10m', target: 150 },
        { duration: '5m', target: 0 },
      ],
      exec: 'viewProfileScenario',
    },
    messaging: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '5m', target: 100 },
        { duration: '10m', target: 100 },
        { duration: '5m', target: 0 },
      ],
      exec: 'messagingScenario',
    },
    job_search: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '5m', target: 100 },
        { duration: '10m', target: 100 },
        { duration: '5m', target: 0 },
      ],
      exec: 'jobSearchScenario',
    },
  },

  thresholds: {
    http_req_duration: ['p(99)<2000'],   // p99 < 2 seconds
    http_req_failed: ['rate<0.01'],       // error rate < 1%
  },
};

// ── Shared test data ──────────────────────────────────────────────────────────
const SEARCH_TERMS = ['engineer', 'product manager', 'designer', 'java', 'react'];
const USER_IDS     = Array.from({ length: 100 }, (_, i) => i + 1);

// ── Helper ────────────────────────────────────────────────────────────────────
function getAuthToken() {
  const res = http.post(
    `${BASE_URL}/auth/login`,
    JSON.stringify({ email: 'loadtest@example.com', password: 'LoadTest123!' }),
    { headers: { 'Content-Type': 'application/json' } }
  );
  check(res, { 'login 200': (r) => r.status === 200 });
  try {
    return res.json('accessToken') || '';
  } catch {
    return '';
  }
}

function authHeaders(token) {
  return {
    headers: {
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json',
    },
  };
}

// ── Scenarios ─────────────────────────────────────────────────────────────────
export function loginScenario() {
  const res = http.post(
    `${BASE_URL}/auth/login`,
    JSON.stringify({ email: 'loadtest@example.com', password: 'LoadTest123!' }),
    { headers: { 'Content-Type': 'application/json' } }
  );
  check(res, {
    'login status 200': (r) => r.status === 200,
    'has accessToken':  (r) => r.json('accessToken') !== undefined,
  });
  sleep(1);
}

export function viewFeedScenario() {
  const token = getAuthToken();
  if (!token) return;

  const res = http.get(`${BASE_URL}/feed?page=0&size=20`, authHeaders(token));
  check(res, {
    'feed status 200':    (r) => r.status === 200,
    'feed has content':   (r) => r.body.length > 0,
  });
  sleep(2);
}

export function createPostScenario() {
  const token = getAuthToken();
  if (!token) return;

  const res = http.post(
    `${BASE_URL}/posts`,
    JSON.stringify({
      content: `Load test post at ${new Date().toISOString()}`,
      visibility: 'PUBLIC',
    }),
    {
      ...authHeaders(token),
      headers: {
        ...authHeaders(token).headers,
        'Idempotency-Key': `lt-${Date.now()}-${Math.random()}`,
      },
    }
  );
  check(res, { 'create post 201': (r) => r.status === 201 });
  sleep(3);
}

export function searchScenario() {
  const token = getAuthToken();
  if (!token) return;

  const term = randomItem(SEARCH_TERMS);
  const res  = http.get(
    `${BASE_URL}/search?q=${encodeURIComponent(term)}&type=users`,
    authHeaders(token)
  );
  check(res, { 'search status 200': (r) => r.status === 200 });
  sleep(1);
}

export function viewProfileScenario() {
  const token  = getAuthToken();
  if (!token) return;

  const userId = randomItem(USER_IDS);
  const res    = http.get(`${BASE_URL}/users/${userId}`, authHeaders(token));
  check(res, { 'profile status 200': (r) => r.status === 200 });
  sleep(1);
}

export function messagingScenario() {
  const token = getAuthToken();
  if (!token) return;

  // List conversations
  const listRes = http.get(`${BASE_URL}/conversations`, authHeaders(token));
  check(listRes, { 'conversations status 200': (r) => r.status === 200 });

  // If conversations exist, fetch messages from the first one
  try {
    const conversations = listRes.json('content');
    if (conversations && conversations.length > 0) {
      const convId = conversations[0].id;
      const msgRes = http.get(
        `${BASE_URL}/conversations/${convId}/messages?size=20`,
        authHeaders(token)
      );
      check(msgRes, { 'messages status 200': (r) => r.status === 200 });
    }
  } catch {
    // ignore parse errors
  }
  sleep(2);
}

export function jobSearchScenario() {
  const token = getAuthToken();
  if (!token) return;

  const term = randomItem(SEARCH_TERMS);
  const jobRes = http.get(
    `${BASE_URL}/jobs?title=${encodeURIComponent(term)}&size=20`,
    authHeaders(token)
  );
  check(jobRes, { 'jobs status 200': (r) => r.status === 200 });

  // Also hit recommendations endpoint
  const recRes = http.get(`${BASE_URL}/jobs/recommendations`, authHeaders(token));
  check(recRes, { 'recommendations status 200': (r) => r.status === 200 });
  sleep(1);
}
