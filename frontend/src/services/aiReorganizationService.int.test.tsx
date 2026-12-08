// @vitest-environment node
import { afterEach, describe, expect, test, vi } from 'vitest';
import { newUser } from '../integrationHelpers';
import { createActivity, getActivities } from './activityService';
import { applyReorganization, proposeReorganization } from './aiReorganizationService';
import { createTrip } from './tripService';

afterEach(() => {
  vi.restoreAllMocks();
});

/** A new user, logged in, with a trip whose two activities overlap. */
async function tripWithAnOverlap() {
  await newUser();
  const trip = await createTrip({
    name: 'Roma',
    destination: 'Roma',
    startDate: '2027-07-10',
    endDate: '2027-07-14',
    budget: null,
    description: null,
  });
  for (const [name, startTime, endTime] of [
    ['Museo', '10:00', '12:00'],
    ['Comida', '11:00', '13:00'],
  ]) {
    await createActivity(trip.id, {
      name,
      date: '2027-07-10',
      startTime,
      endTime,
      location: null,
      description: null,
      cost: null,
      category: null,
    });
  }
  return trip;
}

describe('A2 aiReorganizationService against the REST API (fake AI provider)', () => {
  test('without a session proposing is a 401', async () => {
    await expect(proposeReorganization(1)).rejects.toMatchObject({ status: 401 });
  });

  test('proposes the changes and applies them', async () => {
    const trip = await tripWithAnOverlap();

    const { changes } = await proposeReorganization(trip.id);
    expect(changes.map((change) => change.name)).toEqual(['Museo', 'Comida']);
    const applied = await applyReorganization(trip.id, changes);

    expect(applied.map((activity) => [activity.date, activity.startTime])).toEqual([
      ['2027-07-14', '08:00:00'],
      ['2027-07-14', '10:00:00'],
    ]);
    const stored = await getActivities(trip.id);
    expect(stored.content.map((activity) => activity.date)).toEqual(['2027-07-14', '2027-07-14']);
  });

  test('a date outside the trip is a 400 and an unknown activity a 404', async () => {
    const trip = await tripWithAnOverlap();
    const [change] = (await proposeReorganization(trip.id)).changes;

    await expect(
      applyReorganization(trip.id, [{ ...change, date: '2027-08-01' }]),
    ).rejects.toMatchObject({ status: 400 });
    await expect(
      applyReorganization(trip.id, [{ ...change, activityId: change.activityId + 100000 }]),
    ).rejects.toMatchObject({ status: 404 });
  });

  test('a trip without activities is a 409', async () => {
    await newUser();
    const trip = await createTrip({
      name: 'Vacío',
      destination: 'Roma',
      startDate: '2027-07-10',
      endDate: '2027-07-14',
      budget: null,
      description: null,
    });

    await expect(proposeReorganization(trip.id)).rejects.toMatchObject({ status: 409 });
  });

  test('another user gets 403 and an unknown trip is a 404', async () => {
    const trip = await tripWithAnOverlap();
    vi.restoreAllMocks();
    await newUser('Bob');

    await expect(proposeReorganization(trip.id)).rejects.toMatchObject({ status: 403 });
    await expect(proposeReorganization(trip.id + 100000)).rejects.toMatchObject({ status: 404 });
  });
});
