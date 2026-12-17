// @vitest-environment node
import { afterEach, describe, expect, test, vi } from 'vitest';
import { newUser, sendCookie, sessionCookie } from '../integrationHelpers';
import { getMetrics } from './adminMetricsService';
import { generateProposals } from './aiProposalService';
import { createTrip } from './tripService';

// The development administrator (ADMIN_EMAIL / ADMIN_PASSWORD_HASH defaults), as in CI.
const ADMIN_EMAIL = 'admin@tripmate.com';
const ADMIN_PASSWORD = 'admin';

afterEach(() => {
  vi.restoreAllMocks();
});

async function asAdmin() {
  vi.restoreAllMocks();
  sendCookie(await sessionCookie(ADMIN_EMAIL, ADMIN_PASSWORD));
}

describe('I6 adminMetricsService against the REST API', () => {
  test('without a session the totals are a 401', async () => {
    await expect(getMetrics()).rejects.toMatchObject({ status: 401 });
  });

  test('a regular user gets 403', async () => {
    await newUser();

    await expect(getMetrics()).rejects.toMatchObject({ status: 403 });
  });

  test('the administrator reads the four totals as numbers', async () => {
    await asAdmin();

    const metrics = await getMetrics();

    expect(Object.keys(metrics).sort()).toEqual(['activities', 'aiRequests', 'trips', 'users']);
    expect(Number.isInteger(metrics.users)).toBe(true);
    expect(Number.isInteger(metrics.trips)).toBe(true);
    expect(Number.isInteger(metrics.activities)).toBe(true);
    expect(Number.isInteger(metrics.aiRequests)).toBe(true);
  });

  // The integration files run in parallel against the same backend, so other tests add and delete
  // rows meanwhile. Only the users can be compared, as they are never deleted: the exact deltas are
  // checked by AdminMetricsApiE2ETest.
  test('a new user is counted and the other totals stay valid after new data', async () => {
    await asAdmin();
    const before = await getMetrics();

    // A second spy on fetch would call itself, so drop the administrator's cookie first.
    vi.restoreAllMocks();
    await newUser();
    const trip = await createTrip({
      name: `Métricas ${Date.now()}-${Math.floor(Math.random() * 1e6)}`,
      destination: 'Cifras',
      startDate: '2027-05-01',
      endDate: '2027-05-05',
      budget: null,
      description: null,
    });
    await generateProposals(trip.id, 'Museos');
    await asAdmin();
    const after = await getMetrics();

    expect(after.users).toBeGreaterThanOrEqual(before.users + 1);
    for (const total of [after.trips, after.activities, after.aiRequests]) {
      expect(total).toBeTypeOf('number');
      expect(total).toBeGreaterThanOrEqual(0);
    }
  });
});
