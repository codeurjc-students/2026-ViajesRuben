import { fireEvent, screen } from '@testing-library/react';
import { afterEach, beforeAll, describe, expect, test, vi } from 'vitest';
import { newUser } from '../integrationHelpers';
import { renderRoutes } from '../renderHelpers';
import { createTrip } from '../services/tripService';
import type { Trip, User } from '../types';
import AiGeneratorPage from './AiGeneratorPage';

const routes = [
  {
    path: '/trips/:tripId/ai-generator',
    element: <AiGeneratorPage />,
    errorElement: <p>Error</p>,
  },
];

let user: User;
let trip: Trip;

// A fresh user and trip, so the test never depends on (or changes) the sample data.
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
});

afterEach(() => {
  // newUser() installs the fetch spy once; it must stay for the whole file.
  vi.clearAllMocks();
});

describe('A1 AiGeneratorPage against the REST API (fake AI provider)', () => {
  test('generates and lists the proposals of the fake provider', async () => {
    renderRoutes(routes, `/trips/${trip.id}/ai-generator`, user);
    fireEvent.change(
      await screen.findByLabelText('Preferencias del grupo', {}, { timeout: 5000 }),
      {
        target: { value: 'Museos y comida local' },
      },
    );

    fireEvent.click(screen.getByRole('button', { name: 'Generar propuestas' }));

    expect(
      await screen.findByRole('heading', { name: 'Walk through the old town' }, { timeout: 5000 }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { name: 'Lunch at a local restaurant' }),
    ).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Museum visit' })).toBeInTheDocument();
    const items = screen.getAllByRole('listitem');
    expect(items).toHaveLength(3);
    expect(items[0]).toHaveTextContent('Día 1');
    expect(items[2]).toHaveTextContent('Día 2');
    expect(items[2]).toHaveTextContent('12,50');
  });
});
