import { fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeAll, describe, expect, test, vi } from 'vitest';
import { newUser } from '../integrationHelpers';
import { renderRoutes } from '../renderHelpers';
import { getActivities } from '../services/activityService';
import { createTrip, deleteTrip, updateTrip } from '../services/tripService';
import type { Trip, TripData, User } from '../types';
import AiGeneratorPage from './AiGeneratorPage';

const routes = [
  {
    path: '/trips/:tripId/ai-generator',
    element: <AiGeneratorPage />,
    errorElement: <p>Error</p>,
  },
];

const ROME: TripData = {
  name: 'Roma',
  destination: 'Roma',
  startDate: '2027-07-10',
  endDate: '2027-07-14',
  budget: null,
  description: null,
};

let user: User;
let trip: Trip;

// A fresh user and trip, so the test never depends on (or changes) the sample data.
beforeAll(async () => {
  user = (await newUser()).user;
  trip = await createTrip(ROME);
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

/** Opens the generator of the trip, generates and returns the cards of the three fake proposals. */
async function generateCards(tripId: number) {
  renderRoutes(routes, `/trips/${tripId}/ai-generator`, user);
  fireEvent.change(await screen.findByLabelText('Preferencias del grupo', {}, { timeout: 5000 }), {
    target: { value: 'Museos y comida local' },
  });
  fireEvent.click(screen.getByRole('button', { name: 'Generar propuestas' }));
  return screen.findAllByRole('listitem', {}, { timeout: 5000 });
}

const button = (card: HTMLElement, name: string) => within(card).getByRole('button', { name });

describe('A1 reviewing proposals against the REST API (fake AI provider)', () => {
  test('only the accepted proposal becomes an activity, and generating again starts over', async () => {
    const own = await createTrip(ROME);
    const [walk, lunch] = await generateCards(own.id);

    fireEvent.click(button(walk, 'Aceptar'));
    expect(
      await within(walk).findByText('Añadida al itinerario', {}, { timeout: 5000 }),
    ).toBeInTheDocument();
    expect(button(walk, 'Aceptar')).toBeDisabled();
    fireEvent.click(button(lunch, 'Rechazar'));
    expect(screen.getAllByRole('listitem')).toHaveLength(2);

    const activities = await getActivities(own.id);
    expect(activities.content).toHaveLength(1);
    expect(activities.content[0]).toMatchObject({
      name: 'Walk through the old town',
      date: '2027-07-10',
      startTime: '10:00:00',
      endTime: '12:00:00',
      location: 'Old town',
      category: 'SIGHTSEEING',
    });

    fireEvent.click(screen.getByRole('button', { name: 'Generar propuestas' }));
    await vi.waitFor(
      () => expect(screen.queryByText('Añadida al itinerario')).not.toBeInTheDocument(),
      { timeout: 5000 },
    );
    const cards = screen.getAllByRole('listitem');
    expect(cards).toHaveLength(3);
    cards.forEach((card) => expect(button(card, 'Aceptar')).toBeEnabled());
  });

  test('a proposal left outside the new dates of the trip is no longer valid (400)', async () => {
    const own = await createTrip(ROME);
    const cards = await generateCards(own.id);
    // The third fake proposal is on day 2.
    await updateTrip(own.id, { ...ROME, endDate: ROME.startDate });

    fireEvent.click(button(cards[2], 'Aceptar'));

    expect(await within(cards[2]).findByRole('alert', {}, { timeout: 5000 })).toHaveTextContent(
      'Esta propuesta ya no es válida para el viaje',
    );
    expect(button(cards[2], 'Aceptar')).toBeEnabled();
    expect((await getActivities(own.id)).content).toHaveLength(0);
  });

  test('a proposal of a trip that no longer exists says so (404)', async () => {
    const own = await createTrip(ROME);
    const [walk] = await generateCards(own.id);
    await deleteTrip(own.id);

    fireEvent.click(button(walk, 'Aceptar'));

    expect(await within(walk).findByRole('alert', {}, { timeout: 5000 })).toHaveTextContent(
      'No tienes permiso para cambiar este viaje o el viaje ya no existe.',
    );
  });
});
