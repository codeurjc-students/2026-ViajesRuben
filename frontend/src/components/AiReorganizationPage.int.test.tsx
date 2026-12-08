import { fireEvent, screen } from '@testing-library/react';
import { beforeAll, describe, expect, test } from 'vitest';
import { newUser } from '../integrationHelpers';
import { renderRoutes } from '../renderHelpers';
import { createActivity, getActivities } from '../services/activityService';
import { createTrip } from '../services/tripService';
import type { Trip, User } from '../types';
import AiReorganizationPage from './AiReorganizationPage';

const routes = [
  {
    path: '/trips/:tripId/ai-reorganization',
    element: <AiReorganizationPage />,
    errorElement: <p>Error</p>,
  },
];

let user: User;
let trip: Trip;

// A fresh user and trip with two overlapping activities, so the sample data is never touched.
beforeAll(async () => {
  user = (await newUser()).user;
  trip = await createTrip({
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
});

describe('A2 AiReorganizationPage against the REST API (fake AI provider)', () => {
  test('shows the overlap, proposes, applies and the overlap disappears', async () => {
    renderRoutes(routes, `/trips/${trip.id}/ai-reorganization`, user);
    expect(await screen.findByText(/se solapan el/, {}, { timeout: 5000 })).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Proponer reorganización' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Aceptar' }, { timeout: 5000 }));

    expect(
      await screen.findByText('Reorganización aplicada.', {}, { timeout: 5000 }),
    ).toBeInTheDocument();
    await expect.poll(() => screen.queryByText(/se solapan el/), { timeout: 5000 }).toBeNull();
    const stored = await getActivities(trip.id);
    expect(stored.content.map((activity) => activity.date)).toEqual(['2027-07-14', '2027-07-14']);
  });
});
