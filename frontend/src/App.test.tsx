import { cleanup, render, screen } from '@testing-library/react';
import { createMemoryRouter } from 'react-router';
import { RouterProvider } from 'react-router/dom';
import { beforeEach, vi, test, expect } from 'vitest';
import App from './App';
import { routes } from './routes';
import { getActivityLog } from './services/activityLogService';
import {
  getActivities,
  getActivity,
  getTripCost,
  getTripSpending,
} from './services/activityService';
import {
  getInvitationByToken,
  getInvitations,
  getMyInvitations,
} from './services/invitationService';
import { getParticipants } from './services/participantService';
import { getPublicActivities, getPublicTrip, getPublicTrips } from './services/publicTripService';
import { getMetrics } from './services/adminMetricsService';
import { getUsers as getAdminUsers } from './services/adminUserService';
import { getTrips as getAdminTrips } from './services/adminTripService';
import { getTrip, getTrips } from './services/tripService';
import { ApiError, NetworkError } from './services/apiError';
import { getCurrentUser } from './services/authService';
import { getProfile } from './services/userService';
import { AuthContext } from './context/AuthContext';
import type { User } from './types';
import {
  activityOf,
  ANA,
  authValue,
  pageOf,
  publicTripOf,
  receivedInvitationOf,
  spendingOf,
  tripOf,
} from './testHelpers';

vi.mock('./services/tripService', () => ({
  getTrip: vi.fn(),
  getTrips: vi.fn(),
  setPublication: vi.fn(),
  getTripTelegramStatus: vi
    .fn()
    .mockResolvedValue({ available: false, creatorConnected: false, groupLinked: false }),
}));
vi.mock('./services/activityLogService', () => ({ getActivityLog: vi.fn() }));
vi.mock('./services/activityService', () => ({
  getActivities: vi.fn(),
  getActivity: vi.fn(),
  getTripCost: vi.fn(),
  getTripSpending: vi.fn(),
}));
vi.mock('./services/publicTripService', () => ({
  PUBLIC_PAGE_SIZE: 3,
  PUBLIC_LIST_PAGE_SIZE: 10,
  CAROUSEL_MAX_PAGES: 3,
  getPublicTrips: vi.fn(),
  getPublicTrip: vi.fn(),
  getPublicActivities: vi.fn(),
}));
vi.mock('./services/invitationService', () => ({
  getInvitations: vi.fn(),
  getInvitationByToken: vi.fn(),
  getMyInvitations: vi.fn(),
}));
vi.mock('./services/participantService', () => ({ getParticipants: vi.fn() }));
vi.mock('./services/adminTripService', () => ({ getTrips: vi.fn() }));
vi.mock('./services/adminMetricsService', () => ({ getMetrics: vi.fn() }));
vi.mock('./services/adminUserService', () => ({ getUsers: vi.fn() }));
vi.mock('./services/authService', () => ({ getCurrentUser: vi.fn() }));
vi.mock('./services/userService', () => ({
  getProfile: vi.fn(),
  getTelegramStatus: vi.fn().mockResolvedValue({ available: false, connected: false }),
}));

beforeEach(() => {
  vi.mocked(getPublicTrips)
    .mockReset()
    .mockResolvedValue(pageOf([publicTripOf()], { size: 3 }));
  vi.mocked(getPublicTrip).mockReset();
  vi.mocked(getPublicActivities).mockReset().mockResolvedValue(pageOf([]));
  vi.mocked(getActivities).mockReset().mockResolvedValue(pageOf([]));
  vi.mocked(getActivityLog).mockReset().mockResolvedValue(pageOf([]));
  vi.mocked(getInvitations).mockReset().mockResolvedValue(pageOf([]));
  vi.mocked(getParticipants).mockReset().mockResolvedValue(pageOf([]));
  vi.mocked(getInvitationByToken).mockReset();
  vi.mocked(getMyInvitations).mockReset().mockResolvedValue(pageOf([]));
  vi.mocked(getAdminTrips).mockReset().mockResolvedValue(pageOf([]));
  vi.mocked(getAdminUsers).mockReset().mockResolvedValue(pageOf([]));
  vi.mocked(getMetrics)
    .mockReset()
    .mockResolvedValue({ users: 3, trips: 5, activities: 12, aiRequests: 7 });
  vi.mocked(getTripCost).mockReset().mockResolvedValue({ totalCost: 0, remainingBudget: null });
  vi.mocked(getTripSpending).mockReset().mockResolvedValue(spendingOf());
});

function renderAt(path: string, user: User | null = ANA) {
  render(
    <AuthContext.Provider value={authValue(user)}>
      <RouterProvider router={createMemoryRouter(routes, { initialEntries: [path] })} />
    </AuthContext.Provider>,
  );
}

test('B1 the app opens on the public home page inside the layout', async () => {
  vi.mocked(getCurrentUser).mockResolvedValue(null);

  render(<App />);

  expect(await screen.findByRole('link', { name: 'Iniciar sesión' })).toBeInTheDocument();
  expect(
    screen.getByRole('heading', { level: 1, name: 'Planifica tus viajes con TripMate' }),
  ).toBeInTheDocument();
  expect(await screen.findByRole('heading', { name: 'Roma en cinco días' })).toBeInTheDocument();
  expect(screen.getByRole('navigation')).toBeInTheDocument();
  expect(screen.getByRole('contentinfo')).toBeInTheDocument();
});

test('I8 /public shows the public itineraries page without a session', async () => {
  renderAt('/public', null);

  expect(
    await screen.findByRole('heading', { level: 1, name: 'Viajes públicos' }),
  ).toBeInTheDocument();
  expect(screen.getByRole('search')).toBeInTheDocument();
  expect(await screen.findByRole('link', { name: 'Roma en cinco días' })).toHaveAttribute(
    'href',
    '/public/10',
  );
  expect(getPublicTrips).toHaveBeenCalledWith(0, 10, '');
});

test('B1 I7 /public/:id shows the read-only preview of a public trip without a session', async () => {
  vi.mocked(getPublicTrip).mockResolvedValue({
    ...publicTripOf().trip,
    startDate: '2027-05-01',
    endDate: '2027-05-03',
  });
  vi.mocked(getActivities).mockClear();

  renderAt('/public/10', null);

  expect(
    await screen.findByRole('heading', { level: 1, name: 'Roma en cinco días' }),
  ).toBeInTheDocument();
  expect(getPublicTrip).toHaveBeenCalledWith(10);
  expect(await screen.findByRole('heading', { name: 'Itinerario' })).toBeInTheDocument();
  expect(getPublicActivities).toHaveBeenCalledWith(10, '2027-05-01', 0);
  expect(getActivities).not.toHaveBeenCalled();
  expect(screen.queryByRole('link', { name: 'Nueva actividad' })).not.toBeInTheDocument();
  expect(screen.getByRole('contentinfo')).toBeInTheDocument();
});

test('B1 I7 a public trip that does not exist or is not published shows the 404 page', async () => {
  vi.mocked(getPublicTrip).mockRejectedValue(new ApiError(404));

  renderAt('/public/999', null);

  expect(
    await screen.findByRole('heading', { name: 'No encontramos esta página' }),
  ).toBeInTheDocument();
});

test('I7 /public is the placeholder of the public itineraries page until I8', async () => {
  renderAt('/public', null);

  expect(await screen.findByRole('heading', { name: 'Viajes públicos' })).toBeInTheDocument();
});

test('B1 I7 the old /examples/:id URL no longer exists', async () => {
  renderAt('/examples/10', null);

  expect(
    await screen.findByRole('heading', { name: 'No encontramos esta página' }),
  ).toBeInTheDocument();
  expect(getPublicTrip).not.toHaveBeenCalled();
});

test('renders the trip list at /trips with the header and footer', async () => {
  vi.mocked(getTrips).mockResolvedValue(
    pageOf([
      tripOf({
        id: 1,
        name: 'Trip 1',
        destination: 'Lisbon',
        startDate: '2027-05-01',
        endDate: '2027-05-05',
      }),
    ]),
  );

  renderAt('/trips');

  expect(await screen.findByText('Trip 1')).toBeInTheDocument();
  expect(screen.getByRole('navigation')).toBeInTheDocument();
  expect(screen.getByRole('contentinfo')).toBeInTheDocument();
  expect(screen.getByRole('link', { name: 'Mis viajes' })).toHaveAttribute('aria-current', 'page');
});

test('A1 /trips/7/ai-generator shows the AI generator of the trip in the layout', async () => {
  vi.mocked(getTrip).mockResolvedValue(tripOf({ id: 7, creatorId: ANA.id, name: 'Verano' }));

  renderAt('/trips/7/ai-generator');

  expect(await screen.findByRole('heading', { name: 'Propuestas con IA' })).toBeInTheDocument();
  expect(getTrip).toHaveBeenCalledWith(7);
  expect(screen.getByRole('contentinfo')).toBeInTheDocument();
});

test('A2 /trips/7/ai-reorganization shows the AI reorganization of the trip in the layout', async () => {
  vi.mocked(getTrip).mockResolvedValue(tripOf({ id: 7, creatorId: ANA.id, name: 'Verano' }));
  // The conflicts are not mocked: the page shows none when they cannot be read.
  vi.spyOn(globalThis, 'fetch').mockRejectedValue(new Error('offline'));

  renderAt('/trips/7/ai-reorganization');

  expect(await screen.findByRole('heading', { name: 'Reorganizar con IA' })).toBeInTheDocument();
  expect(getTrip).toHaveBeenCalledWith(7);
  expect(screen.getByRole('contentinfo')).toBeInTheDocument();
  vi.mocked(globalThis.fetch).mockRestore();
});

test('an unknown URL shows the 404 page inside the layout', () => {
  renderAt('/no-existe');

  expect(screen.getByRole('heading', { name: 'No encontramos esta página' })).toBeInTheDocument();
  expect(screen.getByRole('navigation')).toBeInTheDocument();
  expect(screen.getByRole('contentinfo')).toBeInTheDocument();
});

test('a server failure while loading trips shows the error page inside the layout', async () => {
  vi.mocked(getTrips).mockRejectedValue(new ApiError(500));

  renderAt('/trips');

  expect(
    await screen.findByRole('heading', { name: 'Algo ha fallado en el servidor' }),
  ).toBeInTheDocument();
  expect(screen.getByRole('contentinfo')).toBeInTheDocument();
});

test('having no connection while loading trips shows the connection error', async () => {
  vi.mocked(getTrips).mockRejectedValue(new NetworkError());

  renderAt('/trips');

  expect(
    await screen.findByRole('heading', { name: 'No hay conexión con el servidor' }),
  ).toBeInTheDocument();
});

test('B2 an anonymous visitor opening a private screen is sent to /login', () => {
  renderAt('/trips', null);

  expect(screen.getByRole('heading', { name: 'Iniciar sesión' })).toBeInTheDocument();
  expect(screen.queryByText('Trip 1')).not.toBeInTheDocument();
});

const ADMIN: User = { ...ANA, id: 9, name: 'Administrator', role: 'ADMIN' };

// `/admin` is the dashboard (I6): it loads the totals, so it has its own test below.
test('B7 /admin/users shows its page to the administrator', () => {
  renderAt('/admin/users', ADMIN);

  expect(screen.getByRole('heading', { name: 'Usuarios', level: 1 })).toBeInTheDocument();
  expect(screen.queryByText('No tienes acceso a esta página')).not.toBeInTheDocument();
  expect(screen.getByRole('link', { name: 'Usuarios' })).toBeInTheDocument();
});

test.each(['/admin', '/admin/users'])('B7 %s shows the 403 page to a regular user', (path) => {
  renderAt(path);

  expect(
    screen.getByRole('heading', { name: 'No tienes acceso a esta página' }),
  ).toBeInTheDocument();
  expect(screen.getByRole('navigation')).toBeInTheDocument();
  expect(screen.queryByRole('link', { name: 'Usuarios' })).not.toBeInTheDocument();
});

test('B7 an anonymous visitor opening /admin/users is sent to /login', () => {
  renderAt('/admin/users', null);

  expect(screen.getByRole('heading', { name: 'Iniciar sesión' })).toBeInTheDocument();
});

test('I6 /admin shows the dashboard with the platform totals to the administrator', async () => {
  renderAt('/admin', ADMIN);

  expect(
    screen.getByRole('heading', { name: 'Panel de administración', level: 1 }),
  ).toBeInTheDocument();
  expect(await screen.findByText('12')).toBeInTheDocument();
  expect(screen.getByRole('link', { name: 'Panel' })).toHaveAttribute('href', '/admin');
  expect(screen.queryByText('No tienes acceso a esta página')).not.toBeInTheDocument();
});

test('I6 /admin shows the 403 page to a regular user and never asks for the totals', () => {
  renderAt('/admin');

  expect(
    screen.getByRole('heading', { name: 'No tienes acceso a esta página' }),
  ).toBeInTheDocument();
  expect(getMetrics).not.toHaveBeenCalled();
});

test('I6 an anonymous visitor opening /admin is sent to /login', () => {
  renderAt('/admin', null);

  expect(screen.getByRole('heading', { name: 'Iniciar sesión' })).toBeInTheDocument();
  expect(getMetrics).not.toHaveBeenCalled();
});

test('B8 /admin/trips shows its page to the administrator', () => {
  renderAt('/admin/trips', ADMIN);

  expect(screen.getByRole('heading', { name: 'Viajes', level: 1 })).toBeInTheDocument();
  expect(screen.queryByText('No tienes acceso a esta página')).not.toBeInTheDocument();
});

test('B8 /admin/trips shows the 403 page to a regular user', () => {
  renderAt('/admin/trips');

  expect(
    screen.getByRole('heading', { name: 'No tienes acceso a esta página' }),
  ).toBeInTheDocument();
});

test('B8 an anonymous visitor opening /admin/trips is sent to /login', () => {
  renderAt('/admin/trips', null);

  expect(screen.getByRole('heading', { name: 'Iniciar sesión' })).toBeInTheDocument();
});

test.each([
  ['/login', 'Iniciar sesión'],
  ['/register', 'Crear cuenta'],
])('B2 %s is public and shows its page', (path, title) => {
  renderAt(path, null);

  expect(screen.getByRole('heading', { name: title })).toBeInTheDocument();
});

test('I2 the link of an invitation email shows the invitation to the logged-in user', async () => {
  vi.mocked(getInvitationByToken).mockResolvedValue(receivedInvitationOf());

  renderAt('/invitations/some-token');

  expect(await screen.findByRole('button', { name: 'Aceptar' })).toBeInTheDocument();
  expect(getInvitationByToken).toHaveBeenCalledWith('some-token');
  expect(screen.getByRole('contentinfo')).toBeInTheDocument();
});

test('I2 an anonymous visitor opening the link of an invitation is sent to /login', () => {
  renderAt('/invitations/some-token', null);

  expect(screen.getByRole('heading', { name: 'Iniciar sesión' })).toBeInTheDocument();
  expect(getInvitationByToken).not.toHaveBeenCalled();
});

test('B3 /profile shows the profile page of the logged-in user in the layout', async () => {
  vi.mocked(getProfile).mockResolvedValue(ANA);

  renderAt('/profile');

  expect(await screen.findByText('ana@example.com')).toBeInTheDocument();
  expect(screen.getByRole('heading', { name: 'Mi perfil' })).toBeInTheDocument();
  expect(getProfile).toHaveBeenCalledWith(ANA.id);
  expect(screen.getByRole('contentinfo')).toBeInTheDocument();
});

test('B3 an anonymous visitor opening /profile is sent to /login', () => {
  renderAt('/profile', null);

  expect(screen.getByRole('heading', { name: 'Iniciar sesión' })).toBeInTheDocument();
  expect(getProfile).not.toHaveBeenCalled();
});

test('B4 /trips/new shows the creation form in the layout', () => {
  renderAt('/trips/new');

  expect(screen.getByRole('heading', { name: 'Nuevo viaje' })).toBeInTheDocument();
  expect(screen.getByRole('button', { name: 'Crear viaje' })).toBeInTheDocument();
  expect(screen.getByRole('contentinfo')).toBeInTheDocument();
});

test('B4 /trips/:id shows the trip detail and /trips/:id/edit its form', async () => {
  vi.mocked(getTrip).mockResolvedValue(tripOf({ id: 7, creatorId: ANA.id, name: 'Verano' }));

  renderAt('/trips/7');
  expect(await screen.findByRole('heading', { name: 'Verano' })).toBeInTheDocument();
  expect(getTrip).toHaveBeenCalledWith(7);
  cleanup();

  renderAt('/trips/7/edit');
  expect(await screen.findByLabelText('Nombre del viaje')).toHaveValue('Verano');
  expect(screen.getByRole('heading', { name: 'Editar viaje' })).toBeInTheDocument();
});

test("B4 another user's trip shows the no-access page inside the layout", async () => {
  vi.mocked(getTrip).mockRejectedValue(new ApiError(403));

  renderAt('/trips/7');

  expect(
    await screen.findByRole('heading', { name: 'No tienes acceso a esta página' }),
  ).toBeInTheDocument();
  expect(screen.getByRole('contentinfo')).toBeInTheDocument();
});

test('B4 a trip that does not exist shows the 404 page', async () => {
  vi.mocked(getTrip).mockRejectedValue(new ApiError(404));

  renderAt('/trips/999');

  expect(
    await screen.findByRole('heading', { name: 'No encontramos esta página' }),
  ).toBeInTheDocument();
});

test('B4 anonymous visitors are sent to /login from every trip screen without any request', () => {
  vi.mocked(getTrips).mockClear();
  vi.mocked(getTrip).mockClear();
  for (const path of ['/trips/new', '/trips/7', '/trips/7/edit']) {
    renderAt(path, null);
    expect(screen.getByRole('heading', { name: 'Iniciar sesión' })).toBeInTheDocument();
    cleanup();
  }

  expect(getTrips).not.toHaveBeenCalled();
  expect(getTrip).not.toHaveBeenCalled();
});

test('B4 the public home page for an anonymous visitor never asks for the private trips', async () => {
  vi.mocked(getTrips).mockClear();
  vi.mocked(getCurrentUser).mockResolvedValue(null);
  const fetchSpy = vi.spyOn(globalThis, 'fetch');

  render(<App />);

  expect(
    await screen.findByRole('heading', { level: 1, name: 'Planifica tus viajes con TripMate' }),
  ).toBeInTheDocument();
  expect(screen.getByRole('link', { name: 'Iniciar sesión' })).toBeInTheDocument();
  expect(getTrips).not.toHaveBeenCalled();
  expect(fetchSpy.mock.calls.filter(([url]) => String(url).includes('/api/v1/trips'))).toHaveLength(
    0,
  );
  fetchSpy.mockRestore();
});

test('B5 /trips/:id shows the itinerary of the trip', async () => {
  vi.mocked(getTrip).mockResolvedValue(tripOf({ id: 7, creatorId: ANA.id, name: 'Verano' }));
  vi.mocked(getActivities).mockResolvedValue(pageOf([activityOf({ name: 'Museo' })]));

  renderAt('/trips/7?day=2027-05-02');

  expect(await screen.findByRole('heading', { name: 'Itinerario' })).toBeInTheDocument();
  expect(await screen.findByRole('heading', { name: 'Museo' })).toBeInTheDocument();
  expect(getActivities).toHaveBeenCalledWith(7, '2027-05-02', 0);
});

test('B5 /trips/:id/activities/new shows the activity form in the layout', async () => {
  vi.mocked(getTrip).mockResolvedValue(tripOf({ id: 7, creatorId: ANA.id }));

  renderAt('/trips/7/activities/new');

  expect(await screen.findByRole('heading', { name: 'Nueva actividad' })).toBeInTheDocument();
  expect(await screen.findByRole('button', { name: 'Crear actividad' })).toBeInTheDocument();
  expect(screen.getByRole('contentinfo')).toBeInTheDocument();
});

test('B5 /trips/:id/activities/:id/edit shows the form of that activity', async () => {
  vi.mocked(getTrip).mockResolvedValue(tripOf({ id: 7, creatorId: ANA.id }));
  vi.mocked(getActivity).mockResolvedValue(activityOf({ id: 4, tripId: 7, name: 'Museo' }));

  renderAt('/trips/7/activities/4/edit');

  expect(await screen.findByLabelText('Nombre de la actividad')).toHaveValue('Museo');
  expect(screen.getByRole('heading', { name: 'Editar actividad' })).toBeInTheDocument();
  expect(getActivity).toHaveBeenCalledWith(7, 4);
});
