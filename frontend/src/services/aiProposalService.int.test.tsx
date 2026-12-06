// @vitest-environment node
import { afterEach, describe, expect, test, vi } from 'vitest';
import { newUser } from '../integrationHelpers';
import { generateProposals } from './aiProposalService';
import { createTrip } from './tripService';

const tripData = {
  name: 'Roma',
  destination: 'Roma',
  startDate: '2027-07-10',
  endDate: '2027-07-14',
  budget: null,
  description: null,
};

afterEach(() => {
  vi.restoreAllMocks();
});

describe('A1 aiProposalService against the REST API (fake AI provider)', () => {
  test('without a session it is a 401', async () => {
    await expect(generateProposals(1, 'Museos')).rejects.toMatchObject({ status: 401 });
  });

  test('the creator gets the proposals, with dates inside the trip', async () => {
    await newUser();
    const trip = await createTrip(tripData);

    const { proposals } = await generateProposals(trip.id, 'Museos y comida local');

    expect(proposals.length).toBeGreaterThanOrEqual(2);
    expect(proposals[0]).toMatchObject({
      name: 'Walk through the old town',
      date: '2027-07-10',
      startTime: '10:00:00',
      endTime: '12:00:00',
      category: 'SIGHTSEEING',
    });
    for (const proposal of proposals) {
      expect(proposal.date >= tripData.startDate && proposal.date <= tripData.endDate).toBe(true);
    }
  });

  test('blank preferences are a 400', async () => {
    await newUser();
    const trip = await createTrip(tripData);

    await expect(generateProposals(trip.id, '   ')).rejects.toMatchObject({ status: 400 });
  });

  test('a trip that does not exist is a 404', async () => {
    await newUser();

    await expect(generateProposals(2_000_000_000, 'Museos')).rejects.toMatchObject({
      status: 404,
    });
  });

  test('someone who is not in the trip gets a 403', async () => {
    await newUser();
    const trip = await createTrip(tripData);
    vi.restoreAllMocks();
    await newUser('Bob');

    await expect(generateProposals(trip.id, 'Museos')).rejects.toMatchObject({ status: 403 });
  });
});
