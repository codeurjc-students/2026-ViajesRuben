import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { beforeEach, describe, expect, test, vi } from 'vitest';
import { renderRoutes } from '../renderHelpers';
import { applyReorganization, proposeReorganization } from '../services/aiReorganizationService';
import { ApiError, NetworkError } from '../services/apiError';
import { getConflicts } from '../services/conflictService';
import { getTrip } from '../services/tripService';
import { ANA, conflictsOf, tripOf } from '../testHelpers';
import type { ScheduleChange, User } from '../types';
import AiReorganizationPage from './AiReorganizationPage';

vi.mock('../services/tripService', () => ({ getTrip: vi.fn() }));
vi.mock('../services/conflictService', () => ({ getConflicts: vi.fn() }));
vi.mock('../services/aiReorganizationService', () => ({
  proposeReorganization: vi.fn(),
  applyReorganization: vi.fn(),
}));

const routes = [
  {
    path: '/trips/:tripId/ai-reorganization',
    element: <AiReorganizationPage />,
    errorElement: <p>Error</p>,
  },
];
const PATH = '/trips/3/ai-reorganization';
const trip = tripOf({
  id: 3,
  creatorId: ANA.id,
  name: 'Verano',
  startDate: '2027-07-10',
  endDate: '2027-07-14',
});
const CHANGE: ScheduleChange = {
  activityId: 8,
  name: 'Comida',
  currentDate: '2027-07-10',
  currentStartTime: '11:30:00',
  currentEndTime: '13:00:00',
  date: '2027-07-11',
  startTime: '14:00:00',
  endTime: null,
};
const OVERLAP = {
  date: '2027-07-10',
  firstId: 7,
  firstName: 'Visita',
  firstStart: '10:00:00',
  firstEnd: '12:00:00',
  secondId: 8,
  secondName: 'Comida',
  secondStart: '11:30:00',
  secondEnd: '13:00:00',
};
const BUDGET_NOTE =
  'La reorganización solo cambia fechas y horas: no corrige el exceso de presupuesto.';

beforeEach(() => {
  vi.mocked(getTrip).mockReset().mockResolvedValue(trip);
  vi.mocked(getConflicts)
    .mockReset()
    .mockResolvedValue(conflictsOf({ overlaps: [OVERLAP] }));
  vi.mocked(proposeReorganization)
    .mockReset()
    .mockResolvedValue({ changes: [CHANGE] });
  vi.mocked(applyReorganization).mockReset().mockResolvedValue([]);
});

async function propose() {
  renderRoutes(routes, PATH);
  fireEvent.click(await screen.findByRole('button', { name: 'Proponer reorganización' }));
}

const button = (name: string) => screen.getByRole('button', { name });

describe('A2 AiReorganizationPage', () => {
  test('shows a loading text and then the current conflicts without edit links', async () => {
    vi.mocked(getConflicts).mockResolvedValue(
      conflictsOf({
        overlaps: [OVERLAP],
        outsideDates: [{ activityId: 9, name: 'Cena', date: '2027-08-01' }],
      }),
    );

    renderRoutes(routes, PATH);

    expect(screen.getByText('Cargando viaje…')).toBeInTheDocument();
    expect(await screen.findByText(/se solapan el/)).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Reorganizar con IA' })).toBeInTheDocument();
    expect(screen.getByText(/«Cena»/)).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Editar «Cena»' })).not.toBeInTheDocument();
    expect(screen.queryByText(BUDGET_NOTE)).not.toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Volver al viaje' })).toHaveAttribute(
      'href',
      '/trips/3',
    );
    expect(getTrip).toHaveBeenCalledWith(3);
    expect(proposeReorganization).not.toHaveBeenCalled();
  });

  test('says that costs are not changed when there is a budget conflict', async () => {
    vi.mocked(getConflicts).mockResolvedValue(
      conflictsOf({ budget: { totalCost: 90, budget: 50 } }),
    );

    renderRoutes(routes, PATH);

    expect(await screen.findByText(BUDGET_NOTE)).toBeInTheDocument();
  });

  test('disables the button while the AI is proposing', async () => {
    vi.mocked(proposeReorganization).mockReturnValue(new Promise(() => {}));

    await propose();

    expect(button('Proponiendo…')).toBeDisabled();
  });

  test('lists each change with its date and times before and after', async () => {
    await propose();

    const heading = await screen.findByRole('heading', { name: 'Comida' });
    const card = heading.closest('li')!;
    const [before, after] = within(card).getAllByRole('definition');
    expect(before).toHaveTextContent('sáb, 10 jul · 11:30 – 13:00');
    expect(after).toHaveTextContent('dom, 11 jul · 14:00');
    expect(proposeReorganization).toHaveBeenCalledWith(3);
    expect(applyReorganization).not.toHaveBeenCalled();
  });

  test('an activity without times is written as all day', async () => {
    vi.mocked(proposeReorganization).mockResolvedValue({
      changes: [{ ...CHANGE, startTime: null }],
    });

    await propose();

    expect(await screen.findByText('dom, 11 jul · Todo el día')).toBeInTheDocument();
  });

  test('accepting applies every change in one request and links back to the trip', async () => {
    await propose();

    fireEvent.click(await screen.findByRole('button', { name: 'Aceptar' }));

    expect(await screen.findByText('Reorganización aplicada.')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Ver el itinerario' })).toHaveAttribute(
      'href',
      '/trips/3',
    );
    expect(applyReorganization).toHaveBeenCalledExactlyOnceWith(3, [CHANGE]);
    expect(screen.queryByRole('button', { name: 'Aceptar' })).not.toBeInTheDocument();
    // The conflicts are read again, from an effect that may run after the message is shown.
    await waitFor(() => expect(getConflicts).toHaveBeenCalledTimes(2));
  });

  test('disables both buttons while applying', async () => {
    vi.mocked(applyReorganization).mockReturnValue(new Promise(() => {}));
    await propose();

    fireEvent.click(await screen.findByRole('button', { name: 'Aceptar' }));

    expect(button('Aplicando…')).toBeDisabled();
    expect(button('Rechazar')).toBeDisabled();
    expect(button('Proponer reorganización')).toBeDisabled();
  });

  test('rejecting discards the proposal without any request', async () => {
    await propose();

    fireEvent.click(await screen.findByRole('button', { name: 'Rechazar' }));

    expect(screen.queryByRole('heading', { name: 'Cambios propuestos' })).not.toBeInTheDocument();
    expect(applyReorganization).not.toHaveBeenCalled();
  });

  test('an empty proposal says that the AI proposes no changes', async () => {
    vi.mocked(proposeReorganization).mockResolvedValue({ changes: [] });

    await propose();

    expect(await screen.findByText('La IA no propone cambios')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Aceptar' })).not.toBeInTheDocument();
  });

  test.each([
    [new ApiError(429), 'Se ha alcanzado el límite de uso de la IA. Inténtalo más tarde.'],
    [new ApiError(409), 'El viaje no tiene actividades que reorganizar.'],
    [new ApiError(503), 'El servicio de IA no está disponible ahora. Inténtalo más tarde.'],
    [new NetworkError(), 'El servicio de IA no está disponible ahora. Inténtalo más tarde.'],
  ])('explains a failed proposal (%s)', async (failure, message) => {
    vi.mocked(proposeReorganization).mockRejectedValue(failure);

    await propose();

    expect(await screen.findByText(message)).toBeInTheDocument();
    expect(button('Proponer reorganización')).toBeEnabled();
  });

  test.each([
    [new ApiError(400), 'El itinerario o el viaje han cambiado. Pide una nueva propuesta.'],
    [new ApiError(403), 'No tienes permiso para cambiar este viaje o el viaje ya no existe.'],
    [new ApiError(404), 'No tienes permiso para cambiar este viaje o el viaje ya no existe.'],
    [new NetworkError(), 'No se ha podido aplicar la reorganización. Inténtalo de nuevo.'],
  ])('explains a failed accept and keeps the proposal (%s)', async (failure, message) => {
    vi.mocked(applyReorganization).mockRejectedValue(failure);
    await propose();

    fireEvent.click(await screen.findByRole('button', { name: 'Aceptar' }));

    expect(await screen.findByText(message)).toBeInTheDocument();
    expect(button('Aceptar')).toBeEnabled();
    expect(screen.queryByText('Reorganización aplicada.')).not.toBeInTheDocument();
  });

  test.each<[string, User]>([
    ['a participant', { ...ANA, id: ANA.id + 1 }],
    ['the administrator', { ...ANA, id: 9, role: 'ADMIN' }],
  ])('%s only reads that the creator may reorganize', async (_, user) => {
    renderRoutes(routes, PATH, user);

    expect(
      await screen.findByText('Solo el creador del viaje puede reorganizar el itinerario.'),
    ).toBeInTheDocument();
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
    expect(getConflicts).not.toHaveBeenCalled();
  });

  test('hands a trip that cannot be loaded to the route error page', async () => {
    vi.mocked(getTrip).mockRejectedValue(new ApiError(404));

    renderRoutes(routes, PATH);

    expect(await screen.findByText('Error')).toBeInTheDocument();
  });
});
