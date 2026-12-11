import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { beforeEach, describe, expect, test, vi } from 'vitest';
import { renderRoutes } from '../renderHelpers';
import { getActivityLog } from '../services/activityLogService';
import {
  createActivity,
  deleteActivity,
  getActivities,
  getTripCost,
  getTripSpending,
} from '../services/activityService';
import { ApiError } from '../services/apiError';
import { getConflicts } from '../services/conflictService';
import { getInvitations } from '../services/invitationService';
import { getParticipants, removeParticipant } from '../services/participantService';
import {
  deleteTrip,
  getTrip,
  getTripTelegramStatus,
  setPublication,
} from '../services/tripService';
import {
  activityOf,
  ANA,
  conflictsOf,
  logEntryOf,
  pageOf,
  participantOf,
  spendingOf,
  tripOf,
} from '../testHelpers';
import type { User } from '../types';
import ActivityFormPage from './ActivityFormPage';
import TripDetailPage from './TripDetailPage';

vi.mock('../services/tripService', () => ({
  deleteTrip: vi.fn(),
  getTrip: vi.fn(),
  setPublication: vi.fn(),
  getTripTelegramStatus: vi.fn(),
  createTripTelegramLink: vi.fn(),
}));
vi.mock('../services/activityLogService', () => ({ getActivityLog: vi.fn() }));
vi.mock('../services/activityService', () => ({
  getActivities: vi.fn(),
  createActivity: vi.fn(),
  applyActivityImage: vi.fn(),
  deleteActivity: vi.fn(),
  getTripCost: vi.fn(),
  getTripSpending: vi.fn(),
}));
vi.mock('../services/conflictService', () => ({ getConflicts: vi.fn() }));
vi.mock('../services/invitationService', () => ({
  getInvitations: vi.fn(),
  createInvitation: vi.fn(),
}));
vi.mock('../services/participantService', () => ({
  getParticipants: vi.fn(),
  removeParticipant: vi.fn(),
}));

const routes = [
  { path: '/trips', element: <p>Lista de viajes</p> },
  { path: '/admin/trips', element: <p>Moderación de viajes</p> },
  { path: '/trips/:tripId', element: <TripDetailPage />, errorElement: <p>Página de error</p> },
];

const trip = tripOf({
  id: 5,
  creatorId: ANA.id,
  name: 'Verano en Roma',
  destination: 'Roma',
  startDate: '2027-07-10',
  endDate: '2027-07-17',
  budget: 1200.5,
  description: 'Ruinas y pasta.',
  coverImageId: 'abc-123',
});

beforeEach(() => {
  vi.mocked(deleteTrip).mockReset();
  vi.mocked(getTrip).mockReset();
  vi.mocked(setPublication).mockReset();
  vi.mocked(getActivities).mockReset().mockResolvedValue(pageOf([]));
  vi.mocked(deleteActivity).mockReset();
  vi.mocked(getActivityLog).mockReset().mockResolvedValue(pageOf([]));
  vi.mocked(getTripCost).mockReset().mockResolvedValue({ totalCost: 0, remainingBudget: null });
  vi.mocked(getTripSpending).mockReset().mockResolvedValue(spendingOf());
  vi.mocked(getConflicts).mockReset().mockResolvedValue(conflictsOf());
  vi.mocked(getInvitations).mockReset().mockResolvedValue(pageOf([]));
  vi.mocked(getParticipants).mockReset().mockResolvedValue(pageOf([]));
  vi.mocked(removeParticipant).mockReset();
  vi.mocked(getTripTelegramStatus)
    .mockReset()
    .mockResolvedValue({ available: true, creatorConnected: true, groupLinked: false });
});

describe('B4 TripDetailPage', () => {
  test('shows a loading text and then the data of the trip with its cover', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    renderRoutes(routes, '/trips/5');

    expect(screen.getByRole('status')).toHaveTextContent('Cargando viaje…');
    expect(await screen.findByRole('heading', { name: 'Verano en Roma' })).toBeInTheDocument();
    expect(screen.getByText('Roma')).toBeInTheDocument();
    expect(screen.getByText('10 jul 2027 – 17 jul 2027')).toBeInTheDocument();
    expect(screen.getByText(/1200,50|1\.200,50/)).toBeInTheDocument();
    expect(screen.getByText('Ruinas y pasta.')).toBeInTheDocument();
    expect(screen.getByAltText('Portada de Verano en Roma')).toHaveAttribute(
      'src',
      '/api/v1/images/abc-123',
    );
    expect(getTrip).toHaveBeenCalledWith(5);
  });

  test('leaves out the budget and the description when the trip has none', async () => {
    vi.mocked(getTrip).mockResolvedValue({
      ...trip,
      budget: null,
      description: null,
      coverImageId: null,
    });
    renderRoutes(routes, '/trips/5');

    await screen.findByRole('heading', { name: 'Verano en Roma' });

    expect(screen.queryByText('Presupuesto')).not.toBeInTheDocument();
    expect(screen.queryByText('Ruinas y pasta.')).not.toBeInTheDocument();
    expect(screen.queryByAltText(/Portada de/)).not.toBeInTheDocument();
  });

  test('offers "Editar" and "Eliminar" to the creator', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    renderRoutes(routes, '/trips/5');

    expect(await screen.findByRole('link', { name: 'Editar' })).toHaveAttribute(
      'href',
      '/trips/5/edit',
    );
    expect(screen.getByRole('button', { name: 'Eliminar' })).toBeInTheDocument();
  });

  test('hides both actions from anyone else', async () => {
    vi.mocked(getTrip).mockResolvedValue({ ...trip, creatorId: ANA.id + 1 });
    renderRoutes(routes, '/trips/5');

    await screen.findByRole('heading', { name: 'Verano en Roma' });

    expect(screen.queryByRole('link', { name: 'Editar' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Eliminar' })).not.toBeInTheDocument();
  });

  test('deleting asks first, keeps the trip when cancelled and goes back to the list when confirmed', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(deleteTrip).mockResolvedValue(undefined);
    const router = renderRoutes(routes, '/trips/5');
    fireEvent.click(await screen.findByRole('button', { name: 'Eliminar' }));
    expect(screen.getByRole('dialog', { name: 'Eliminar viaje' })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Cancelar' }));
    expect(deleteTrip).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('button', { name: 'Eliminar' }));
    fireEvent.click(screen.getByRole('button', { name: 'Eliminar viaje' }));

    await waitFor(() => expect(router.state.location.pathname).toBe('/trips'));
    expect(deleteTrip).toHaveBeenCalledWith(5);
    expect(await screen.findByText('Lista de viajes')).toBeInTheDocument();
  });

  test('a trip that cannot be loaded goes to the route error page', async () => {
    vi.mocked(getTrip).mockRejectedValue(new ApiError(403));
    renderRoutes(routes, '/trips/5');

    expect(await screen.findByText('Página de error')).toBeInTheDocument();
  });

  test('an id that is not a number is a missing trip and calls nothing', async () => {
    renderRoutes(routes, '/trips/abc');

    expect(await screen.findByText('Página de error')).toBeInTheDocument();
    expect(getTrip).not.toHaveBeenCalled();
  });

  test('links back to the list', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    renderRoutes(routes, '/trips/5');

    expect(await screen.findByRole('link', { name: 'Volver a Mis viajes' })).toHaveAttribute(
      'href',
      '/trips',
    );
  });

  test('B5 shows the itinerary below the summary, starting on the first day', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    renderRoutes(routes, '/trips/5');

    expect(await screen.findByRole('heading', { name: 'Itinerario' })).toBeInTheDocument();
    expect(screen.getAllByRole('tab')).toHaveLength(8);
    expect(
      await screen.findByText('No hay actividades este día', { exact: false }),
    ).toBeInTheDocument();
    expect(getActivities).toHaveBeenCalledWith(5, '2027-07-10', 0);
    expect(screen.getByRole('link', { name: 'Nueva actividad' })).toHaveAttribute(
      'href',
      '/trips/5/activities/new?day=2027-07-10',
    );
  });

  test('B5 deleting the trip warns that its activities go with it', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    renderRoutes(routes, '/trips/5');
    fireEvent.click(await screen.findByRole('button', { name: 'Eliminar' }));

    expect(screen.getByRole('dialog', { name: 'Eliminar viaje' })).toHaveTextContent(
      'con su portada y sus actividades',
    );
  });

  test('B6 shows no warning when the trip has no conflicts', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    renderRoutes(routes, '/trips/5');

    await screen.findByRole('heading', { name: 'Itinerario' });

    expect(getConflicts).toHaveBeenCalledWith(5);
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  test('B6 shows the warning above the itinerary, with an edit link for the creator', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(getConflicts).mockResolvedValue(
      conflictsOf({
        outsideDates: [{ activityId: 8, name: 'Museo', date: '2027-07-20' }],
        budget: { totalCost: 2000, budget: 1200.5 },
      }),
    );
    renderRoutes(routes, '/trips/5');

    const alert = await screen.findByRole('alert');

    expect(alert).toHaveTextContent('Conflictos en el itinerario');
    expect(alert).toHaveTextContent('«Museo» está fuera de las fechas del viaje');
    expect(alert).toHaveTextContent('supera el presupuesto');
    expect(screen.getByRole('link', { name: 'Editar «Museo»' })).toHaveAttribute(
      'href',
      '/trips/5/activities/8/edit',
    );
    const itinerary = screen.getByRole('heading', { name: 'Itinerario' });
    expect(
      alert.compareDocumentPosition(itinerary) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy();
  });

  test('B6 I4 a participant gets the edit link of a conflicting activity too', async () => {
    vi.mocked(getTrip).mockResolvedValue({ ...trip, creatorId: ANA.id + 1 });
    vi.mocked(getConflicts).mockResolvedValue(
      conflictsOf({ outsideDates: [{ activityId: 8, name: 'Museo', date: '2027-07-20' }] }),
    );
    renderRoutes(routes, '/trips/5');

    await screen.findByRole('alert');

    expect(screen.getByRole('link', { name: 'Editar «Museo»' })).toHaveAttribute(
      'href',
      '/trips/5/activities/8/edit',
    );
  });

  test('B6 gives no edit link to the administrator reviewing the trip', async () => {
    vi.mocked(getTrip).mockResolvedValue({ ...trip, creatorId: ANA.id + 1 });
    vi.mocked(getConflicts).mockResolvedValue(
      conflictsOf({ outsideDates: [{ activityId: 8, name: 'Museo', date: '2027-07-20' }] }),
    );
    renderRoutes(routes, '/trips/5', { ...ANA, id: 9, name: 'Administrator', role: 'ADMIN' });

    await screen.findByRole('alert');

    expect(screen.getByRole('alert')).toHaveTextContent('«Museo» está fuera');
    expect(screen.queryByRole('link', { name: 'Editar «Museo»' })).not.toBeInTheDocument();
  });

  test('B6 a failure loading the conflicts shows no warning and keeps the page', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(getConflicts).mockRejectedValue(new ApiError(500));
    renderRoutes(routes, '/trips/5');

    expect(await screen.findByRole('heading', { name: 'Itinerario' })).toBeInTheDocument();
    await waitFor(() => expect(getConflicts).toHaveBeenCalled());
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  test('B6 deleting an activity asks for the conflicts again and the warning goes away', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(getActivities).mockResolvedValue(
      pageOf([activityOf({ id: 3, tripId: 5, name: 'Museo', date: '2027-07-10' })]),
    );
    vi.mocked(deleteActivity).mockResolvedValue(undefined);
    vi.mocked(getConflicts)
      .mockResolvedValueOnce(conflictsOf({ budget: { totalCost: 2000, budget: 1200.5 } }))
      .mockResolvedValue(conflictsOf());
    renderRoutes(routes, '/trips/5');
    await screen.findByRole('alert');

    fireEvent.click(await screen.findByRole('button', { name: 'Eliminar Museo' }));
    fireEvent.click(screen.getByRole('button', { name: 'Eliminar actividad' }));

    await waitFor(() => expect(screen.queryByRole('alert')).not.toBeInTheDocument());
    expect(deleteActivity).toHaveBeenCalledWith(5, 3);
    expect(getConflicts).toHaveBeenCalledTimes(2);
  });

  test('shows the remaining budget below the budget', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(getTripCost).mockResolvedValue({ totalCost: 450.25, remainingBudget: 750.25 });
    renderRoutes(routes, '/trips/5');

    const label = await screen.findByText('Presupuesto restante');

    expect(getTripCost).toHaveBeenCalledWith(5);
    // The budget (dt and dd) comes right before the remaining budget.
    expect(label.previousElementSibling).toHaveTextContent(/1200,50|1\.200,50/);
    expect(label.previousElementSibling?.previousElementSibling).toHaveTextContent('Presupuesto');
    expect(label.nextElementSibling).toHaveTextContent(/750,25/);
    expect(label.nextElementSibling).not.toHaveClass('text-danger');
  });

  test('shows a negative remaining budget in red when the activities cost more', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(getTripCost).mockResolvedValue({ totalCost: 1300.5, remainingBudget: -100 });
    renderRoutes(routes, '/trips/5');

    const label = await screen.findByText('Presupuesto restante');

    expect(label.nextElementSibling).toHaveTextContent(/-100,00/);
    expect(label.nextElementSibling).toHaveClass('text-danger');
  });

  test('shows no remaining budget for a trip without budget', async () => {
    vi.mocked(getTrip).mockResolvedValue({ ...trip, budget: null });
    vi.mocked(getTripCost).mockResolvedValue({ totalCost: 40, remainingBudget: null });
    renderRoutes(routes, '/trips/5');

    await screen.findByRole('heading', { name: 'Itinerario' });
    await waitFor(() => expect(getTripCost).toHaveBeenCalled());

    expect(screen.queryByText('Presupuesto restante')).not.toBeInTheDocument();
  });

  test('a failure loading the cost keeps the page without the remaining budget', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(getTripCost).mockRejectedValue(new ApiError(500));
    renderRoutes(routes, '/trips/5');

    expect(await screen.findByRole('heading', { name: 'Itinerario' })).toBeInTheDocument();
    await waitFor(() => expect(getTripCost).toHaveBeenCalled());
    expect(screen.queryByText('Presupuesto restante')).not.toBeInTheDocument();
    expect(screen.getByText('Presupuesto')).toBeInTheDocument();
  });

  test('deleting an activity asks for the cost again and updates the remaining budget', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(getActivities).mockResolvedValue(
      pageOf([activityOf({ id: 3, tripId: 5, name: 'Museo', date: '2027-07-10' })]),
    );
    vi.mocked(deleteActivity).mockResolvedValue(undefined);
    vi.mocked(getTripCost)
      .mockResolvedValueOnce({ totalCost: 200, remainingBudget: 1000.5 })
      .mockResolvedValue({ totalCost: 0, remainingBudget: 1200.5 });
    renderRoutes(routes, '/trips/5');
    const label = await screen.findByText('Presupuesto restante');
    expect(label.nextElementSibling).toHaveTextContent(/1000,50|1\.000,50/);

    fireEvent.click(await screen.findByRole('button', { name: 'Eliminar Museo' }));
    fireEvent.click(screen.getByRole('button', { name: 'Eliminar actividad' }));

    await waitFor(() =>
      expect(screen.getByText('Presupuesto restante').nextElementSibling).toHaveTextContent(
        /1200,50|1\.200,50/,
      ),
    );
    expect(getTripCost).toHaveBeenCalledTimes(2);
  });
});

describe('I1 TripDetailPage invitations', () => {
  const ADMIN: User = { ...ANA, id: 9, name: 'Administrator', role: 'ADMIN' };

  test('shows the invitations of the trip to its creator', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    renderRoutes(routes, '/trips/5');

    expect(await screen.findByRole('heading', { name: 'Invitaciones' })).toBeInTheDocument();
    expect(await screen.findByText(/Aún no has invitado a nadie/)).toBeInTheDocument();
    expect(getInvitations).toHaveBeenCalledWith(5, 0);
  });

  test('I2 a participant sees the trip with no way to change the trip itself or to invite', async () => {
    vi.mocked(getTrip).mockResolvedValue({ ...trip, creatorId: ANA.id + 1, published: false });
    vi.mocked(getActivities).mockResolvedValue(
      pageOf([activityOf({ id: 8, name: 'Museo', date: trip.startDate })]),
    );
    renderRoutes(routes, '/trips/5');

    expect(await screen.findByRole('heading', { name: 'Verano en Roma' })).toBeInTheDocument();
    expect(await screen.findByText('Museo')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Volver a Mis viajes' })).toHaveAttribute(
      'href',
      '/trips',
    );
    // The buttons of the trip itself; the activity buttons are named after their activity.
    for (const name of ['Editar', 'Eliminar', 'Publicar', 'Despublicar', 'Eliminar viaje']) {
      expect(screen.queryByRole('button', { name })).not.toBeInTheDocument();
      expect(screen.queryByRole('link', { name })).not.toBeInTheDocument();
    }
    expect(screen.queryByRole('heading', { name: 'Invitaciones' })).not.toBeInTheDocument();
    expect(getInvitations).not.toHaveBeenCalled();
  });

  test('I4 a participant plans the itinerary: adds activities and edits or deletes any of them', async () => {
    vi.mocked(getTrip).mockResolvedValue({ ...trip, creatorId: ANA.id + 1 });
    vi.mocked(getActivities).mockResolvedValue(
      pageOf([
        activityOf({
          id: 8,
          tripId: 5,
          name: 'Museo',
          date: trip.startDate,
          authorId: ANA.id + 1,
          authorName: 'Bob',
        }),
      ]),
    );
    renderRoutes(routes, '/trips/5');

    expect(await screen.findByText('Museo')).toBeInTheDocument();

    expect(screen.getByRole('link', { name: 'Nueva actividad' })).toHaveAttribute(
      'href',
      '/trips/5/activities/new?day=2027-07-10',
    );
    expect(screen.getByRole('link', { name: 'Editar Museo' })).toHaveAttribute(
      'href',
      '/trips/5/activities/8/edit',
    );
    expect(screen.getByRole('button', { name: 'Eliminar Museo' })).toBeInTheDocument();
    expect(screen.getByText('Añadida por Bob')).toBeInTheDocument();
  });

  test('I4 a participant deletes an activity of someone else and the cost and conflicts are asked again', async () => {
    vi.mocked(getTrip).mockResolvedValue({ ...trip, creatorId: ANA.id + 1 });
    vi.mocked(getActivities).mockResolvedValue(
      pageOf([activityOf({ id: 3, tripId: 5, name: 'Museo', date: '2027-07-10' })]),
    );
    vi.mocked(deleteActivity).mockResolvedValue(undefined);
    renderRoutes(routes, '/trips/5');

    fireEvent.click(await screen.findByRole('button', { name: 'Eliminar Museo' }));
    fireEvent.click(screen.getByRole('button', { name: 'Eliminar actividad' }));

    await waitFor(() => expect(deleteActivity).toHaveBeenCalledWith(5, 3));
    await waitFor(() => expect(getConflicts).toHaveBeenCalledTimes(2));
    expect(getTripCost).toHaveBeenCalledTimes(2);
  });

  test('does not show them, nor ask for them, to anyone else', async () => {
    vi.mocked(getTrip).mockResolvedValue({ ...trip, creatorId: ANA.id + 1 });
    renderRoutes(routes, '/trips/5');

    await screen.findByRole('heading', { name: 'Verano en Roma' });

    expect(screen.queryByRole('heading', { name: 'Invitaciones' })).not.toBeInTheDocument();
    expect(getInvitations).not.toHaveBeenCalled();
  });

  test('does not show them to the administrator reviewing the trip', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    renderRoutes(routes, '/trips/5', ADMIN);

    await screen.findByRole('heading', { name: 'Verano en Roma' });

    expect(screen.queryByRole('heading', { name: 'Invitaciones' })).not.toBeInTheDocument();
    expect(getInvitations).not.toHaveBeenCalled();
  });
});

describe('I3 TripDetailPage participants', () => {
  const ADMIN: User = { ...ANA, id: 9, name: 'Administrator', role: 'ADMIN' };

  test('shows the participants of the trip to its creator, who can remove them', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(getParticipants).mockResolvedValue(
      pageOf([participantOf({ name: 'Bob', email: 'bob@example.com' })]),
    );
    renderRoutes(routes, '/trips/5');

    expect(await screen.findByRole('heading', { name: 'Participantes' })).toBeInTheDocument();
    expect(await screen.findByText('bob@example.com')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Quitar a Bob' })).toBeInTheDocument();
    expect(getParticipants).toHaveBeenCalledWith(5, 0);
  });

  test('shows the participants to a participant, with no way to remove anyone', async () => {
    vi.mocked(getTrip).mockResolvedValue({ ...trip, creatorId: ANA.id + 1 });
    vi.mocked(getParticipants).mockResolvedValue(
      pageOf([participantOf({ userId: ANA.id, name: 'Ana' }), participantOf({ name: 'Bob' })]),
    );
    renderRoutes(routes, '/trips/5');

    expect(await screen.findByRole('heading', { name: 'Participantes' })).toBeInTheDocument();
    expect(await screen.findByText('Bob')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Quitar/ })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Salir del viaje' })).toBeInTheDocument();
    expect(getParticipants).toHaveBeenCalledWith(5, 0);
  });

  test('the creator can neither leave their own trip nor see the button for it', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    renderRoutes(routes, '/trips/5');

    await screen.findByRole('heading', { name: 'Participantes' });

    expect(screen.queryByRole('button', { name: 'Salir del viaje' })).not.toBeInTheDocument();
  });

  test('a participant who leaves goes back to "Mis viajes" with a notice about the trip', async () => {
    vi.mocked(getTrip).mockResolvedValue({ ...trip, creatorId: ANA.id + 1 });
    vi.mocked(removeParticipant).mockResolvedValue(undefined);
    const router = renderRoutes(routes, '/trips/5');

    fireEvent.click(await screen.findByRole('button', { name: 'Salir del viaje' }));
    const dialog = await screen.findByRole('dialog');
    fireEvent.click(within(dialog).getByRole('button', { name: 'Salir del viaje' }));

    expect(await screen.findByText('Lista de viajes')).toBeInTheDocument();
    expect(removeParticipant).toHaveBeenCalledWith(5, ANA.id);
    expect(router.state.location.state).toEqual({ notice: 'Has salido de «Verano en Roma».' });
  });

  test('shows nothing new to the administrator reviewing the trip, nor asks for it', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    renderRoutes(routes, '/trips/5', ADMIN);

    await screen.findByRole('heading', { name: 'Verano en Roma' });

    expect(screen.queryByRole('heading', { name: 'Participantes' })).not.toBeInTheDocument();
    expect(getParticipants).not.toHaveBeenCalled();
  });
});

describe('I4 TripDetailPage change log', () => {
  const ADMIN: User = { ...ANA, id: 9, name: 'Administrator', role: 'ADMIN' };

  test('shows the change log below the itinerary to the creator', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(getActivityLog).mockResolvedValue(
      pageOf([logEntryOf({ userName: 'Laura', action: 'UPDATED', activityName: 'Museo' })]),
    );
    renderRoutes(routes, '/trips/5');

    const heading = await screen.findByRole('heading', { name: 'Historial de cambios' });

    const region = screen.getByRole('region', { name: 'Historial de cambios' });
    expect(await within(region).findByRole('listitem')).toHaveTextContent('Laura editó «Museo»');
    expect(getActivityLog).toHaveBeenCalledWith(5, 0);
    const itinerary = screen.getByRole('heading', { name: 'Itinerario' });
    expect(
      itinerary.compareDocumentPosition(heading) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy();
  });

  test('shows it to a participant', async () => {
    vi.mocked(getTrip).mockResolvedValue({ ...trip, creatorId: ANA.id + 1 });
    renderRoutes(routes, '/trips/5');

    expect(
      await screen.findByRole('heading', { name: 'Historial de cambios' }),
    ).toBeInTheDocument();
    expect(await screen.findByText('Aún no hay cambios')).toBeInTheDocument();
    expect(getActivityLog).toHaveBeenCalledWith(5, 0);
  });

  test('shows it to the administrator reviewing the trip', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    renderRoutes(routes, '/trips/5', ADMIN);

    expect(
      await screen.findByRole('heading', { name: 'Historial de cambios' }),
    ).toBeInTheDocument();
    expect(getActivityLog).toHaveBeenCalledWith(5, 0);
  });

  test('does not ask for it before the trip is known', async () => {
    vi.mocked(getTrip).mockRejectedValue(new ApiError(403));
    renderRoutes(routes, '/trips/5');

    await screen.findByText('Página de error');

    expect(getActivityLog).not.toHaveBeenCalled();
  });

  test('deleting an activity here reads the log again, so the deletion shows up', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(getActivities).mockResolvedValue(
      pageOf([activityOf({ id: 3, tripId: 5, name: 'Museo', date: '2027-07-10' })]),
    );
    vi.mocked(deleteActivity).mockResolvedValue(undefined);
    vi.mocked(getActivityLog)
      .mockResolvedValueOnce(pageOf([]))
      .mockResolvedValue(
        pageOf([logEntryOf({ userName: 'Ana', action: 'DELETED', activityName: 'Museo' })]),
      );
    renderRoutes(routes, '/trips/5');
    await screen.findByText('Aún no hay cambios');

    fireEvent.click(await screen.findByRole('button', { name: 'Eliminar Museo' }));
    fireEvent.click(screen.getByRole('button', { name: 'Eliminar actividad' }));

    // The log remounts, so its section is looked up again each time.
    await waitFor(() =>
      expect(
        within(screen.getByRole('region', { name: 'Historial de cambios' })).getByRole('listitem'),
      ).toHaveTextContent('Ana eliminó «Museo»'),
    );
    expect(getActivityLog).toHaveBeenCalledTimes(2);
  });
});

describe('B8 TripDetailPage as the administrator', () => {
  const ADMIN: User = { ...ANA, id: 9, name: 'Administrator', role: 'ADMIN' };
  const othersTrip = { ...trip, creatorId: ANA.id };

  beforeEach(() => {
    vi.mocked(getActivities)
      .mockReset()
      .mockResolvedValue(pageOf([activityOf({ id: 1, tripId: 5, name: 'Coliseo' })]));
  });

  test("shows another user's trip read-only: no edit buttons, only a delete button", async () => {
    vi.mocked(getTrip).mockResolvedValue(othersTrip);
    renderRoutes(routes, '/trips/5', ADMIN);

    expect(await screen.findByRole('heading', { name: 'Verano en Roma' })).toBeInTheDocument();
    expect(await screen.findByText('Coliseo')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Eliminar viaje' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Eliminar' })).not.toBeInTheDocument();
    const startsWithEditar = (name: string) => name.startsWith('Editar');
    expect(screen.queryByRole('link', { name: startsWithEditar })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: startsWithEditar })).not.toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Nueva actividad' })).not.toBeInTheDocument();
  });

  test('links back to the moderation list', async () => {
    vi.mocked(getTrip).mockResolvedValue(othersTrip);
    renderRoutes(routes, '/trips/5', ADMIN);

    expect(await screen.findByRole('link', { name: 'Volver a Viajes' })).toHaveAttribute(
      'href',
      '/admin/trips',
    );
  });

  test('deleting asks first and then goes back to /admin/trips', async () => {
    vi.mocked(getTrip).mockResolvedValue(othersTrip);
    vi.mocked(deleteTrip).mockResolvedValue(undefined);
    const router = renderRoutes(routes, '/trips/5', ADMIN);
    fireEvent.click(await screen.findByRole('button', { name: 'Eliminar viaje' }));
    fireEvent.click(screen.getByRole('button', { name: 'Cancelar' }));
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(deleteTrip).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('button', { name: 'Eliminar viaje' }));
    const dialog = screen.getByRole('dialog', { name: 'Eliminar viaje' });
    fireEvent.click(within(dialog).getByRole('button', { name: 'Eliminar viaje' }));

    await waitFor(() => expect(router.state.location.pathname).toBe('/admin/trips'));
    expect(deleteTrip).toHaveBeenCalledWith(5);
    expect(await screen.findByText('Moderación de viajes')).toBeInTheDocument();
  });

  test("the administrator's own trip keeps the creator's buttons and the usual way back", async () => {
    vi.mocked(getTrip).mockResolvedValue({ ...trip, creatorId: ADMIN.id });
    renderRoutes(routes, '/trips/5', ADMIN);

    expect(await screen.findByRole('link', { name: 'Editar' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Eliminar' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Volver a Mis viajes' })).toBeInTheDocument();
  });

  // --- publication (I7) ---

  test('I7 the creator publishes the trip: the badge appears and the button becomes "Despublicar"', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(setPublication).mockResolvedValue({
      ...trip,
      published: true,
      publishedAt: '2027-01-01T10:00:00Z',
    });
    renderRoutes(routes, '/trips/5');
    await screen.findByRole('heading', { name: 'Verano en Roma' });
    expect(screen.queryByText('Público')).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Publicar' }));

    expect(await screen.findByText('Público')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Despublicar' })).toBeEnabled();
    expect(setPublication).toHaveBeenCalledWith(5, true);
  });

  test('I7 the creator unpublishes a published trip: the badge goes away', async () => {
    vi.mocked(getTrip).mockResolvedValue({
      ...trip,
      published: true,
      publishedAt: '2027-01-01T10:00:00Z',
    });
    vi.mocked(setPublication).mockResolvedValue(trip);
    renderRoutes(routes, '/trips/5');
    expect(await screen.findByText('Público')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Despublicar' }));

    await waitFor(() => expect(screen.queryByText('Público')).not.toBeInTheDocument());
    expect(screen.getByRole('button', { name: 'Publicar' })).toBeInTheDocument();
    expect(setPublication).toHaveBeenCalledWith(5, false);
  });

  test('I7 the button is disabled while the change is saved', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(setPublication).mockReturnValue(new Promise(() => {}));
    renderRoutes(routes, '/trips/5');
    fireEvent.click(await screen.findByRole('button', { name: 'Publicar' }));

    await waitFor(() => expect(screen.getByRole('button', { name: 'Publicar' })).toBeDisabled());
  });

  test('I7 a failed change says so, keeps the state and lets the creator try again', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(setPublication).mockRejectedValue(new ApiError(500));
    renderRoutes(routes, '/trips/5');
    fireEvent.click(await screen.findByRole('button', { name: 'Publicar' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'No se pudo cambiar la visibilidad del viaje. Inténtalo de nuevo.',
    );
    expect(screen.queryByText('Público')).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Publicar' })).toBeEnabled();
  });

  test("I7 the administrator reviewing another user's trip cannot publish it, but sees the badge", async () => {
    vi.mocked(getTrip).mockResolvedValue({
      ...trip,
      published: true,
      publishedAt: '2027-01-01T10:00:00Z',
    });
    renderRoutes(routes, '/trips/5', ADMIN);

    expect(await screen.findByText('Público')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Despublicar' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Publicar' })).not.toBeInTheDocument();
  });

  test('I9 shows the notice left by the page that sent the user here, and lets them dismiss it', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    renderRoutes(routes, '/trips/5', ANA, {
      notice: 'Itinerario copiado en tus viajes. Ya puedes editarlo.',
    });

    const notice = await screen.findByRole('alert');
    expect(notice).toHaveTextContent('Itinerario copiado en tus viajes. Ya puedes editarlo.');
    expect(await screen.findByRole('heading', { name: 'Verano en Roma' })).toBeInTheDocument();

    fireEvent.click(within(notice).getByRole('button', { name: /cerrar|close/i }));

    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  test('I9 shows no notice when the user arrives without one', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    renderRoutes(routes, '/trips/5');

    await screen.findByRole('heading', { name: 'Verano en Roma' });

    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });
});

describe('I5 TripDetailPage spending charts', () => {
  const ADMIN: User = { ...ANA, id: 9, name: 'Administrator', role: 'ADMIN' };
  const withCosts = spendingOf({
    budget: 1200.5,
    totalCost: 30,
    byCategory: [{ category: 'FOOD', total: 30 }],
  });

  test('the creator sees the "Gastos" section with the spending of the trip', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(getTripSpending).mockResolvedValue(withCosts);
    renderRoutes(routes, '/trips/5');

    expect(await screen.findByRole('heading', { name: 'Gastos' })).toBeInTheDocument();
    expect(
      await screen.findByText('Gasto por categoría', { selector: 'figcaption' }),
    ).toBeVisible();
    expect(getTripSpending).toHaveBeenCalledWith(5);
  });

  test('a participant sees it too', async () => {
    vi.mocked(getTrip).mockResolvedValue({ ...trip, creatorId: ANA.id + 1 });
    vi.mocked(getTripSpending).mockResolvedValue(withCosts);
    renderRoutes(routes, '/trips/5');

    expect(await screen.findByRole('heading', { name: 'Gastos' })).toBeInTheDocument();
    expect(
      await screen.findByText('Gasto por categoría', { selector: 'figcaption' }),
    ).toBeVisible();
  });

  test('the administrator reviewing the trip neither sees it nor asks for it', async () => {
    vi.mocked(getTrip).mockResolvedValue({ ...trip, creatorId: ANA.id + 1 });
    renderRoutes(routes, '/trips/5', ADMIN);

    await screen.findByRole('heading', { name: 'Verano en Roma' });

    expect(screen.queryByRole('heading', { name: 'Gastos' })).not.toBeInTheDocument();
    expect(getTripSpending).not.toHaveBeenCalled();
  });

  test('says so when the spending cannot be loaded', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(getTripSpending).mockRejectedValue(new ApiError(500));
    renderRoutes(routes, '/trips/5');

    expect(await screen.findByText('No se pudieron cargar los gastos.')).toBeInTheDocument();
  });

  test('deleting an activity asks for the spending again and shows the new figures', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(getActivities).mockResolvedValue(
      pageOf([activityOf({ id: 3, tripId: 5, name: 'Museo', date: '2027-07-10' })]),
    );
    vi.mocked(deleteActivity).mockResolvedValue(undefined);
    vi.mocked(getTripSpending)
      .mockResolvedValueOnce(withCosts)
      .mockResolvedValue(spendingOf({ budget: 1200.5 }));
    renderRoutes(routes, '/trips/5');
    await screen.findByText('Gasto por categoría', { selector: 'figcaption' });

    fireEvent.click(await screen.findByRole('button', { name: 'Eliminar Museo' }));
    fireEvent.click(screen.getByRole('button', { name: 'Eliminar actividad' }));

    expect(
      await screen.findByText(
        'Aún no hay gastos. Añade un coste a una actividad para ver los gráficos.',
      ),
    ).toBeInTheDocument();
    expect(getTripSpending).toHaveBeenCalledTimes(2);
  });
});

describe('A2 TripDetailPage link to the AI reorganization', () => {
  const LINK = { name: 'Reorganizar con IA' };
  const museum = activityOf({ id: 3, tripId: 5, name: 'Museo', date: '2027-07-10' });

  beforeEach(() => {
    vi.mocked(createActivity).mockReset();
    vi.mocked(getTrip).mockResolvedValue(trip);
    vi.mocked(getActivities).mockResolvedValue(pageOf([museum]));
  });

  test('the creator of a trip with activities has it', async () => {
    renderRoutes(routes, '/trips/5');

    expect(await screen.findByRole('link', LINK)).toHaveAttribute(
      'href',
      '/trips/5/ai-reorganization',
    );
  });

  test.each<[string, User]>([
    ['a participant', { ...ANA, id: ANA.id + 1 }],
    ['the administrator', { ...ANA, id: 9, role: 'ADMIN' }],
  ])('%s does not have it', async (_, user) => {
    renderRoutes(routes, '/trips/5', user);
    await screen.findByText('Museo');

    expect(screen.queryByRole('link', LINK)).not.toBeInTheDocument();
  });

  test('it appears after the first activity is created', async () => {
    vi.mocked(getActivities).mockResolvedValue(pageOf([]));
    vi.mocked(createActivity).mockImplementation(() => {
      vi.mocked(getActivities).mockResolvedValue(pageOf([museum]));
      return Promise.resolve(museum);
    });
    renderRoutes(
      [...routes, { path: '/trips/:tripId/activities/new', element: <ActivityFormPage /> }],
      '/trips/5',
    );
    await screen.findByText('No hay actividades este día', { exact: false });
    expect(screen.queryByRole('link', LINK)).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('link', { name: 'Nueva actividad' }));
    fireEvent.change(await screen.findByLabelText('Nombre de la actividad'), {
      target: { value: 'Museo' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Crear actividad' }));

    expect(await screen.findByRole('link', LINK)).toBeInTheDocument();
    expect(createActivity).toHaveBeenCalledOnce();
  });

  test('it disappears when the last activity is deleted', async () => {
    vi.mocked(deleteActivity).mockImplementation(() => {
      vi.mocked(getActivities).mockResolvedValue(pageOf([]));
      return Promise.resolve();
    });
    renderRoutes(routes, '/trips/5');
    await screen.findByRole('link', LINK);

    fireEvent.click(await screen.findByRole('button', { name: 'Eliminar Museo' }));
    fireEvent.click(screen.getByRole('button', { name: 'Eliminar actividad' }));

    await waitFor(() => expect(screen.queryByRole('link', LINK)).not.toBeInTheDocument());
  });
});

describe('A4 TripDetailPage', () => {
  const telegramHeading = { name: 'Telegram', level: 2 };

  test('the creator sees the Telegram block of the trip', async () => {
    vi.mocked(getTrip).mockResolvedValue(trip);
    renderRoutes(routes, '/trips/5');

    expect(await screen.findByRole('heading', telegramHeading)).toBeInTheDocument();
    expect(getTripTelegramStatus).toHaveBeenCalledWith(5);
  });

  test.each<[string, User]>([
    ['a participant', ANA],
    ['the administrator', { ...ANA, role: 'ADMIN' }],
  ])('%s does not see the Telegram block', async (_who, user) => {
    vi.mocked(getTrip).mockResolvedValue({ ...trip, creatorId: ANA.id + 1 });
    renderRoutes(routes, '/trips/5', user);

    await screen.findByRole('heading', { name: 'Verano en Roma' });
    expect(screen.queryByRole('heading', telegramHeading)).not.toBeInTheDocument();
    expect(getTripTelegramStatus).not.toHaveBeenCalled();
  });
});
