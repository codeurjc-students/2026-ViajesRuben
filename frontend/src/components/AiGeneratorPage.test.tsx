import { act, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { beforeEach, describe, expect, test, vi } from 'vitest';
import { renderRoutes } from '../renderHelpers';
import { createActivity } from '../services/activityService';
import { generateProposals } from '../services/aiProposalService';
import { ApiError, NetworkError } from '../services/apiError';
import { getTrip } from '../services/tripService';
import { ANA, activityOf, tripOf } from '../testHelpers';
import type { Activity, ActivityProposal, ProposalList } from '../types';
import AiGeneratorPage from './AiGeneratorPage';

vi.mock('../services/tripService', () => ({ getTrip: vi.fn() }));
vi.mock('../services/activityService', () => ({ createActivity: vi.fn() }));
vi.mock('../services/aiProposalService', () => ({
  generateProposals: vi.fn(),
  MAX_PREFERENCES_LENGTH: 1000,
}));

const routes = [
  {
    path: '/trips/:tripId/ai-generator',
    element: <AiGeneratorPage />,
    errorElement: <p>Error</p>,
  },
];
const PATH = '/trips/3/ai-generator';

function proposalOf(overrides: Partial<ActivityProposal> = {}): ActivityProposal {
  return {
    name: 'Museo',
    date: '2027-05-02',
    startTime: '10:00:00',
    endTime: '12:30:00',
    location: 'Plaza Mayor',
    description: 'Las pinturas antiguas',
    cost: 12.5,
    category: 'SIGHTSEEING',
    ...overrides,
  };
}

function listOf(...proposals: ActivityProposal[]): ProposalList {
  return { proposals };
}

beforeEach(() => {
  vi.mocked(getTrip)
    .mockReset()
    .mockResolvedValue(
      tripOf({
        id: 3,
        creatorId: ANA.id,
        name: 'Escapada',
        startDate: '2027-05-01',
        endDate: '2027-05-04',
      }),
    );
  vi.mocked(generateProposals).mockReset();
  vi.mocked(createActivity).mockReset().mockResolvedValue(activityOf());
});

async function openAndWrite(text = 'Museos y comida local') {
  const preferences = await screen.findByLabelText('Preferencias del grupo');
  fireEvent.change(preferences, { target: { value: text } });
  return preferences;
}

describe('A1 AiGeneratorPage', () => {
  test('shows the trip and the form of whoever can change the itinerary', async () => {
    renderRoutes(routes, PATH);

    expect(await screen.findByRole('heading', { name: 'Propuestas con IA' })).toBeInTheDocument();
    expect(screen.getByText(/«Escapada» \(Lisboa\)/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Volver al viaje' })).toHaveAttribute(
      'href',
      '/trips/3',
    );
    expect(screen.getByLabelText('Preferencias del grupo')).toBeRequired();
    expect(screen.getByLabelText('Preferencias del grupo')).toHaveAttribute('maxlength', '1000');
    expect(getTrip).toHaveBeenCalledWith(3);
  });

  test('the generate button waits for some preferences', async () => {
    renderRoutes(routes, PATH);
    const button = await screen.findByRole('button', { name: 'Generar propuestas' });
    expect(button).toBeDisabled();

    await openAndWrite('   ');
    expect(button).toBeDisabled();

    await openAndWrite('Museos');
    expect(button).toBeEnabled();
  });

  test('shows the loading state while the AI answers and then the proposals', async () => {
    let answer: (list: ProposalList) => void = () => undefined;
    vi.mocked(generateProposals).mockReturnValue(
      new Promise((resolve) => {
        answer = resolve;
      }),
    );
    renderRoutes(routes, PATH);
    const preferences = await openAndWrite('  Museos y comida local ');

    fireEvent.click(screen.getByRole('button', { name: 'Generar propuestas' }));

    expect(await screen.findByRole('button', { name: 'Generando…' })).toBeDisabled();
    expect(preferences).toBeDisabled();
    expect(generateProposals).toHaveBeenCalledWith(3, 'Museos y comida local');
    answer(listOf(proposalOf()));
    expect(await screen.findByRole('heading', { name: 'Museo' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Generar propuestas' })).toBeEnabled();
    expect(preferences).toBeEnabled();
  });

  test('lists every proposal with its day, schedule, category, place, cost and description', async () => {
    vi.mocked(generateProposals).mockResolvedValue(
      listOf(
        proposalOf(),
        proposalOf({
          name: 'Paseo',
          date: '2027-05-01',
          startTime: null,
          endTime: null,
          location: null,
          description: null,
          cost: null,
          category: null,
        }),
      ),
    );
    renderRoutes(routes, PATH);
    await openAndWrite();

    fireEvent.click(screen.getByRole('button', { name: 'Generar propuestas' }));

    const items = await screen.findAllByRole('listitem');
    expect(items).toHaveLength(2);
    expect(within(items[0]).getByRole('heading', { name: 'Museo' })).toBeInTheDocument();
    expect(items[0]).toHaveTextContent('Día 2');
    expect(items[0]).toHaveTextContent('10:00 – 12:30');
    expect(items[0]).toHaveTextContent('Visita — Plaza Mayor');
    expect(items[0]).toHaveTextContent('12,50');
    expect(items[0]).toHaveTextContent('Las pinturas antiguas');
    expect(items[1]).toHaveTextContent('Día 1');
    expect(items[1]).toHaveTextContent('Todo el día');
    expect(items[1]).not.toHaveTextContent('€');
  });

  test('a proposal with only a start time shows that time and a free one shows 0 euros', async () => {
    vi.mocked(generateProposals).mockResolvedValue(
      listOf(proposalOf({ endTime: null, cost: 0, location: null, category: null })),
    );
    renderRoutes(routes, PATH);
    await openAndWrite();

    fireEvent.click(screen.getByRole('button', { name: 'Generar propuestas' }));

    const item = (await screen.findAllByRole('listitem'))[0];
    expect(item).toHaveTextContent('10:00');
    expect(item).not.toHaveTextContent('–');
    expect(item).toHaveTextContent('0,00');
  });

  test('a new generation replaces the previous proposals', async () => {
    vi.mocked(generateProposals)
      .mockResolvedValueOnce(listOf(proposalOf({ name: 'Primera' })))
      .mockResolvedValueOnce(listOf(proposalOf({ name: 'Segunda' })));
    renderRoutes(routes, PATH);
    await openAndWrite();

    fireEvent.click(screen.getByRole('button', { name: 'Generar propuestas' }));
    await screen.findByRole('heading', { name: 'Primera' });
    fireEvent.click(screen.getByRole('button', { name: 'Generar propuestas' }));

    expect(await screen.findByRole('heading', { name: 'Segunda' })).toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'Primera' })).not.toBeInTheDocument();
  });

  test('a 429 says that the limit of the AI was reached, and keeps the preferences', async () => {
    vi.mocked(generateProposals).mockRejectedValue(new ApiError(429));
    renderRoutes(routes, PATH);
    const preferences = await openAndWrite('Museos');

    fireEvent.click(screen.getByRole('button', { name: 'Generar propuestas' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Se ha alcanzado el límite de uso de la IA. Inténtalo más tarde.',
    );
    expect(preferences).toHaveValue('Museos');
    expect(screen.getByRole('button', { name: 'Generar propuestas' })).toBeEnabled();
  });

  test.each([[new ApiError(503)], [new ApiError(500)], [new ApiError(403)], [new NetworkError()]])(
    'any other failure says that the AI is not available (%#)',
    async (failure) => {
      vi.mocked(generateProposals).mockRejectedValue(failure);
      renderRoutes(routes, PATH);
      await openAndWrite();

      fireEvent.click(screen.getByRole('button', { name: 'Generar propuestas' }));

      expect(await screen.findByRole('alert')).toHaveTextContent(
        'El servicio de IA no está disponible ahora. Inténtalo más tarde.',
      );
      expect(screen.queryByRole('listitem')).not.toBeInTheDocument();
    },
  );

  test('an error is cleared when the next generation starts', async () => {
    vi.mocked(generateProposals)
      .mockRejectedValueOnce(new ApiError(503))
      .mockResolvedValueOnce(listOf(proposalOf()));
    renderRoutes(routes, PATH);
    await openAndWrite();

    fireEvent.click(screen.getByRole('button', { name: 'Generar propuestas' }));
    await screen.findByRole('alert');
    fireEvent.click(screen.getByRole('button', { name: 'Generar propuestas' }));

    await screen.findByRole('heading', { name: 'Museo' });
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  test('a participant, who is not the creator, gets the form', async () => {
    renderRoutes(routes, PATH, { ...ANA, id: ANA.id + 1 });

    expect(await screen.findByLabelText('Preferencias del grupo')).toBeInTheDocument();
  });

  test('the administrator, who only moderates, gets no form', async () => {
    renderRoutes(routes, PATH, { ...ANA, id: ANA.id + 1, role: 'ADMIN' });

    expect(
      await screen.findByText(
        'Solo el creador y los participantes del viaje pueden generar propuestas.',
      ),
    ).toBeInTheDocument();
    expect(screen.queryByLabelText('Preferencias del grupo')).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Generar propuestas' })).not.toBeInTheDocument();
  });

  test('shows a loading message until the trip arrives', async () => {
    renderRoutes(routes, PATH);

    expect(screen.getByText('Cargando viaje…')).toBeInTheDocument();
    await screen.findByLabelText('Preferencias del grupo');
  });

  test.each([403, 404])('a trip that cannot be read (%i) shows the error page', async (status) => {
    vi.mocked(getTrip).mockRejectedValue(new ApiError(status));
    renderRoutes(routes, PATH);

    await waitFor(() => expect(screen.getByText('Error')).toBeInTheDocument());
    expect(generateProposals).not.toHaveBeenCalled();
  });
});

const ADDED = 'Añadida al itinerario';

/** Generates the given proposals and returns their cards. */
async function generateCards(...proposals: ActivityProposal[]) {
  vi.mocked(generateProposals).mockResolvedValue(listOf(...proposals));
  renderRoutes(routes, PATH);
  await openAndWrite();
  fireEvent.click(screen.getByRole('button', { name: 'Generar propuestas' }));
  return screen.findAllByRole('listitem');
}

const button = (card: HTMLElement, name: string) => within(card).getByRole('button', { name });

describe('A1 accepting and rejecting proposals', () => {
  test('nothing is added until the user accepts', async () => {
    const [card] = await generateCards(proposalOf());

    expect(button(card, 'Aceptar')).toBeEnabled();
    expect(button(card, 'Rechazar')).toBeEnabled();
    expect(createActivity).not.toHaveBeenCalled();
  });

  test('accepting creates the activity once, with loading and added states', async () => {
    let created: (activity: Activity) => void = () => undefined;
    vi.mocked(createActivity).mockReturnValue(
      new Promise((resolve) => {
        created = resolve;
      }),
    );
    const [card, other] = await generateCards(proposalOf(), proposalOf({ name: 'Paseo' }));

    fireEvent.click(button(card, 'Aceptar'));

    const saving = button(card, 'Añadiendo…');
    expect(saving).toBeDisabled();
    expect(button(card, 'Rechazar')).toBeDisabled();
    expect(button(other, 'Aceptar')).toBeEnabled();
    fireEvent.click(saving);
    created(activityOf());

    expect(await within(card).findByText(ADDED)).toBeInTheDocument();
    expect(button(card, 'Aceptar')).toBeDisabled();
    expect(button(card, 'Rechazar')).toBeDisabled();
    fireEvent.click(button(card, 'Aceptar'));
    expect(createActivity).toHaveBeenCalledTimes(1);
    expect(createActivity).toHaveBeenCalledWith(3, proposalOf());
    expect(within(other).queryByText(ADDED)).not.toBeInTheDocument();
  });

  test('rejecting removes only that card, with no request', async () => {
    const [card] = await generateCards(proposalOf(), proposalOf({ name: 'Paseo' }));

    fireEvent.click(button(card, 'Rechazar'));

    expect(screen.queryByRole('heading', { name: 'Museo' })).not.toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Paseo' })).toBeInTheDocument();
    expect(createActivity).not.toHaveBeenCalled();
  });

  const INVALID =
    'Esta propuesta ya no es válida para el viaje (por ejemplo, han cambiado las fechas).';
  const NO_ACCESS = 'No tienes permiso para cambiar este viaje o el viaje ya no existe.';
  const GENERIC = 'No se ha podido añadir la actividad. Inténtalo de nuevo.';

  test.each([
    ['400', new ApiError(400), INVALID],
    ['403', new ApiError(403), NO_ACCESS],
    ['404', new ApiError(404), NO_ACCESS],
    ['500', new ApiError(500), GENERIC],
    ['network', new NetworkError(), GENERIC],
  ])('a %s error is shown on its card, which stays available', async (_, failure, message) => {
    vi.mocked(createActivity).mockRejectedValue(failure);
    const [card, other] = await generateCards(proposalOf(), proposalOf({ name: 'Paseo' }));

    fireEvent.click(button(card, 'Aceptar'));

    expect(await within(card).findByRole('alert')).toHaveTextContent(message);
    expect(button(card, 'Aceptar')).toBeEnabled();
    expect(button(card, 'Rechazar')).toBeEnabled();
    expect(within(card).queryByText(ADDED)).not.toBeInTheDocument();
    expect(within(other).queryByRole('alert')).not.toBeInTheDocument();
  });

  test('accepting again after an error clears it and adds the activity', async () => {
    vi.mocked(createActivity)
      .mockRejectedValueOnce(new ApiError(500))
      .mockResolvedValueOnce(activityOf());
    const [card] = await generateCards(proposalOf());

    fireEvent.click(button(card, 'Aceptar'));
    await within(card).findByRole('alert');
    fireEvent.click(button(card, 'Aceptar'));

    expect(await within(card).findByText(ADDED)).toBeInTheDocument();
    expect(within(card).queryByRole('alert')).not.toBeInTheDocument();
  });

  test('generating again replaces the reviewed cards with new ones', async () => {
    const [card] = await generateCards(proposalOf(), proposalOf({ name: 'Paseo' }));
    fireEvent.click(button(card, 'Aceptar'));
    await within(card).findByText(ADDED);

    fireEvent.click(screen.getByRole('button', { name: 'Generar propuestas' }));

    await waitFor(() => expect(screen.queryByText(ADDED)).not.toBeInTheDocument());
    const cards = screen.getAllByRole('listitem');
    expect(cards).toHaveLength(2);
    cards.forEach((item) => expect(button(item, 'Aceptar')).toBeEnabled());
  });

  test('the answer of a replaced card does not change the new one', async () => {
    let created: (activity: Activity) => void = () => undefined;
    vi.mocked(createActivity).mockReturnValue(
      new Promise((resolve) => {
        created = resolve;
      }),
    );
    const [card] = await generateCards(proposalOf());
    fireEvent.click(button(card, 'Aceptar'));

    fireEvent.click(screen.getByRole('button', { name: 'Generar propuestas' }));
    await waitFor(() => expect(screen.queryByText('Añadiendo…')).not.toBeInTheDocument());
    await act(async () => created(activityOf()));

    expect(screen.queryByText(ADDED)).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Aceptar' })).toBeEnabled();
  });
});
