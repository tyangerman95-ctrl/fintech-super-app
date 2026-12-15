import http from 'k6/http';
import { check, fail } from 'k6';
import exec from 'k6/execution';
import { Rate } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const KEYCLOAK_URL = __ENV.KEYCLOAK_URL || 'http://localhost:8180';
const KEYCLOAK_ADMIN = __ENV.KEYCLOAK_ADMIN || 'admin';
const KEYCLOAK_ADMIN_PASSWORD = __ENV.KEYCLOAK_ADMIN_PASSWORD || 'admin';
const USERS = parseInt(__ENV.USERS || '200', 10);
const RATES = (__ENV.RATES || '25,50,100,150,200').split(',').map((rate) => parseInt(rate, 10));
const STEP_SECONDS = parseInt(__ENV.STEP_SECONDS || '60', 10);
const PAUSE_SECONDS = 10;
const MAX_VUS = parseInt(__ENV.MAX_VUS || '200', 10);
const RUN_NAME = __ENV.RUN_NAME || 'run';
const REALM = 'fintech';
const CLIENT_ID = 'fintech-dev';
const TOP_UP = 100000000;
const TOKEN_REFRESH_MARGIN_MS = 60000;

const transferCompleted = new Rate('transfer_completed');

const scenarioName = (rate) => `rate_${rate}`;

const scenarios = Object.fromEntries(RATES.map((rate, step) => [scenarioName(rate), {
  executor: 'constant-arrival-rate',
  exec: 'transfer',
  rate,
  timeUnit: '1s',
  duration: `${STEP_SECONDS}s`,
  startTime: `${step * (STEP_SECONDS + PAUSE_SECONDS)}s`,
  gracefulStop: '5s',
  preAllocatedVUs: Math.min(Math.max(10, rate), MAX_VUS),
  maxVUs: Math.min(rate * 4, MAX_VUS),
}]));

const thresholds = { 'http_req_failed{name:transfer}': ['rate<0.01'], transfer_completed: ['rate>0.99'] };
for (const rate of RATES) {
  const tags = `name:transfer,scenario:${scenarioName(rate)}`;
  thresholds[`http_req_duration{${tags}}`] = ['p(95)<500'];
  thresholds[`http_reqs{${tags}}`] = ['count>=0'];
  thresholds[`http_req_failed{${tags}}`] = ['rate<0.01'];
  thresholds[`dropped_iterations{scenario:${scenarioName(rate)}}`] = ['count>=0'];
}

export const options = {
  setupTimeout: '10m',
  teardownTimeout: '5m',
  scenarios,
  thresholds,
  summaryTrendStats: ['avg', 'med', 'p(95)', 'p(99)', 'max'],
};

function json(body) {
  return { headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) };
}

function form(fields) {
  return Object.entries(fields).map(([key, value]) => `${key}=${encodeURIComponent(value)}`).join('&');
}

function tokenRequest(fields, name) {
  const response = http.post(`${KEYCLOAK_URL}/realms/${REALM}/protocol/openid-connect/token`, form(fields), {
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    tags: { name },
  });
  if (response.status !== 200) {
    fail(`${name} failed with status ${response.status}`);
  }
  const body = response.json();
  return {
    access: body.access_token,
    refresh: body.refresh_token,
    expiresAt: Date.now() + body.expires_in * 1000 - TOKEN_REFRESH_MARGIN_MS,
  };
}

function adminSession() {
  let token = null;
  let expiresAt = 0;
  return () => {
    if (Date.now() >= expiresAt) {
      const response = http.post(`${KEYCLOAK_URL}/realms/master/protocol/openid-connect/token`, form({
        grant_type: 'password', client_id: 'admin-cli', username: KEYCLOAK_ADMIN, password: KEYCLOAK_ADMIN_PASSWORD,
      }), { headers: { 'Content-Type': 'application/x-www-form-urlencoded' }, tags: { name: 'setup-admin-token' } });
      if (response.status !== 200) {
        fail(`Keycloak admin login failed with status ${response.status}`);
      }
      token = response.json('access_token');
      expiresAt = Date.now() + response.json('expires_in') * 1000 - 15000;
    }
    return { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' };
  };
}

function randomDigits(length) {
  let digits = '';
  for (let i = 0; i < length; i++) {
    digits += Math.floor(Math.random() * 10);
  }
  return digits;
}

function bank(method, path, token, body, name) {
  const params = {
    headers: {
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json',
      'Idempotency-Key': crypto.randomUUID(),
    },
    tags: { name },
  };
  return http.request(method, `${BASE_URL}/api/bank${path}`, body === null ? null : JSON.stringify(body), params);
}

function expect(response, status, step) {
  if (response.status !== status) {
    fail(`${step} failed with status ${response.status}`);
  }
  return response.json();
}

function createUser(admin, runId, index) {
  const username = `load-${runId}-${index}`;
  const password = `${crypto.randomUUID()}-Aa1!`;
  const response = http.post(`${KEYCLOAK_URL}/admin/realms/${REALM}/users`, JSON.stringify({
    username,
    email: `${username}@load.test`,
    emailVerified: true,
    firstName: 'Load',
    lastName: `User${index}`,
    enabled: true,
    credentials: [{ type: 'password', value: password, temporary: false }],
  }), { headers: admin(), tags: { name: 'setup-create-user' } });
  if (response.status !== 201) {
    fail(`Creating Keycloak user failed with status ${response.status}`);
  }
  return { id: response.headers.Location.split('/').pop(), username, password };
}

function onboard(token, index) {
  for (let attempt = 0; attempt < 5; attempt++) {
    const phone = `+77${randomDigits(9)}`;
    const response = bank('POST', '/v1/clients', token,
      { phone, firstName: 'Load', lastName: `User${index}` }, 'setup-onboard');
    if (response.status === 201) {
      return phone;
    }
    if (response.status !== 409) {
      fail(`Onboarding failed with status ${response.status}`);
    }
  }
  fail('Could not find a free phone number');
}

export function setup() {
  const runId = `${Date.now().toString(36)}`;
  const admin = adminSession();
  const users = [];
  for (let index = 0; index < USERS; index++) {
    const account = createUser(admin, runId, index);
    const token = tokenRequest({
      grant_type: 'password', client_id: CLIENT_ID, username: account.username, password: account.password,
    }, 'setup-user-token');
    const phone = onboard(token.access, index);
    const opened = expect(bank('POST', '/v1/accounts', token.access, { currency: 'KZT' }, 'setup-open-account'),
      201, 'Opening an account');
    expect(bank('POST', `/v1/accounts/${opened.id}/top-ups`, token.access, { amount: TOP_UP }, 'setup-top-up'),
      201, 'Top-up');
    users.push({ keycloakId: account.id, phone, accountId: opened.id, token });
  }
  console.log(`Run ${runId}: ${users.length} users onboarded, each with ${TOP_UP / 100} KZT`);
  return { runId, users };
}

let session = null;

function senderOf(data) {
  if (session === null) {
    const index = (exec.vu.idInTest - 1) % data.users.length;
    session = { index, user: data.users[index], token: data.users[index].token };
  }
  if (Date.now() >= session.token.expiresAt) {
    session.token = tokenRequest({
      grant_type: 'refresh_token', client_id: CLIENT_ID, refresh_token: session.token.refresh,
    }, 'refresh-token');
  }
  return session;
}

export function transfer(data) {
  const sender = senderOf(data);
  let recipient = Math.floor(Math.random() * (data.users.length - 1));
  if (recipient >= sender.index) {
    recipient += 1;
  }
  const response = bank('POST', '/v1/transfers', sender.token.access, {
    fromAccountId: sender.user.accountId,
    phone: data.users[recipient].phone,
    amount: 100 + Math.floor(Math.random() * 9900),
  }, 'transfer');
  const completed = response.status === 201 && response.json('status') === 'COMPLETED';
  transferCompleted.add(completed);
  check(response, { 'transfer created': (r) => r.status === 201, 'transfer completed': () => completed });
}

export function teardown(data) {
  const admin = adminSession();
  for (const user of data.users) {
    http.del(`${KEYCLOAK_URL}/admin/realms/${REALM}/users/${user.keycloakId}`, null,
      { headers: admin(), tags: { name: 'teardown-delete-user' } });
  }
  console.log(`Run ${data.runId}: ${data.users.length} Keycloak users deleted`);
}

function value(metrics, name, stat) {
  const metric = metrics[name];
  return metric ? metric.values[stat] : undefined;
}

export function handleSummary(data) {
  const steps = RATES.map((rate) => {
    const tags = `name:transfer,scenario:${scenarioName(rate)}`;
    const duration = `http_req_duration{${tags}}`;
    const count = value(data.metrics, `http_reqs{${tags}}`, 'count') || 0;
    return {
      targetRate: rate,
      achievedRate: Math.round((count / STEP_SECONDS) * 10) / 10,
      requests: count,
      dropped: value(data.metrics, `dropped_iterations{scenario:${scenarioName(rate)}}`, 'count') || 0,
      failedShare: value(data.metrics, `http_req_failed{${tags}}`, 'rate') || 0,
      p50: value(data.metrics, duration, 'med'),
      p95: value(data.metrics, duration, 'p(95)'),
      p99: value(data.metrics, duration, 'p(99)'),
      max: value(data.metrics, duration, 'max'),
    };
  });
  const ms = (v) => (v === undefined ? '-' : `${Math.round(v)} ms`);
  const lines = [
    `Transfer by phone, run "${RUN_NAME}"`,
    'target rps | achieved rps | dropped | failed | p50 | p95 | p99 | max',
    ...steps.map((s) => [s.targetRate, s.achievedRate, s.dropped, `${(s.failedShare * 100).toFixed(2)}%`,
      ms(s.p50), ms(s.p95), ms(s.p99), ms(s.max)].join(' | ')),
    `completed transfers: ${((value(data.metrics, 'transfer_completed', 'rate') || 0) * 100).toFixed(2)}%`,
  ];
  const text = `${lines.join('\n')}\n`;
  return {
    stdout: text,
    [`/results/${RUN_NAME}.json`]: JSON.stringify({ run: RUN_NAME, finishedAt: new Date().toISOString(), steps }, null, 2),
    [`/results/${RUN_NAME}.txt`]: text,
  };
}
