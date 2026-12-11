import { fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest';
import { ApiError } from '../services/apiError';
import { createTripTelegramLink, getTripTelegramStatus } from '../services/tripService';
import type { TripTelegramStatus } from '../types';
import TripTelegramSection from './TripTelegramSection';

vi.mock('../services/tripService', () => ({
  getTripTelegramStatus: vi.fn(),
  createTripTelegramLink: vi.fn(),
}));

const URL = 'https://t.me/tripmate_bot?startgroup=a-code&admin=invite_users';
const READY: TripTelegramStatus = { available: true, creatorConnected: true, groupLinked: false };
const LINKED: TripTelegramStatus = { ...READY, groupLinked: true };

function renderSection(status: TripTelegramStatus = READY) {
  vi.mocked(getTripTelegramStatus).mockResolvedValue(status);
  render(
    <MemoryRouter>
      <TripTelegramSection tripId={5} />
    </MemoryRouter>,
  );
}

const createButton = () => screen.findByRole('button', { name: 'Crear grupo de Telegram' });

beforeEach(() => {
  vi.mocked(getTripTelegramStatus).mockReset();
  vi.mocked(createTripTelegramLink)
    .mockReset()
    .mockResolvedValue({ url: URL, expiresAt: '2027-01-01T10:15:00Z' });
  vi.spyOn(window, 'open').mockReturnValue(null);
});

afterEach(() => {
  vi.restoreAllMocks();
});

describe('A4 TripTelegramSection', () => {
  test('without a bot it only says that Telegram is not available', async () => {
    renderSection({ available: false, creatorConnected: true, groupLinked: false });

    expect(await screen.findByText(/Telegram no está disponible/)).toBeInTheDocument();
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });

  test('a creator without Telegram gets a disabled button and a link to the profile', async () => {
    renderSection({ ...READY, creatorConnected: false });

    expect(await createButton()).toBeDisabled();
    expect(screen.getByRole('link', { name: 'conecta Telegram en tu perfil' })).toHaveAttribute(
      'href',
      '/profile',
    );
  });

  test('the instructions are shown before the link is created', async () => {
    renderSection();

    await createButton();

    expect(screen.getByText(/Crea antes un grupo en Telegram/)).toBeInTheDocument();
    expect(screen.getByText(/Si Telegram muestra un error la primera vez/)).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Abrir el enlace' })).not.toBeInTheDocument();
  });

  test('a linked group is only announced', async () => {
    renderSection(LINKED);

    expect(await screen.findByText('Grupo de Telegram vinculado')).toBeInTheDocument();
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });

  test('creating the group opens the link in a new tab and also shows it', async () => {
    renderSection();

    fireEvent.click(await createButton());

    const link = await screen.findByRole('link', { name: 'Abrir el enlace' });
    expect(link).toHaveAttribute('href', URL);
    expect(link).toHaveAttribute('target', '_blank');
    expect(createTripTelegramLink).toHaveBeenCalledWith(5);
    expect(window.open).toHaveBeenCalledWith(URL, '_blank', 'noopener,noreferrer');
    expect(screen.getByText(/acepta hacerlo administrador/)).toBeInTheDocument();
  });

  test('checking reloads the status until the group is linked', async () => {
    renderSection();
    fireEvent.click(await createButton());

    fireEvent.click(await screen.findByRole('button', { name: 'Comprobar' }));
    expect(await screen.findByText('Todavía no está vinculado.')).toBeInTheDocument();

    vi.mocked(getTripTelegramStatus).mockResolvedValue(LINKED);
    fireEvent.click(screen.getByRole('button', { name: 'Comprobar' }));
    expect(await screen.findByText('Grupo de Telegram vinculado')).toBeInTheDocument();
  });

  test.each([
    [503, 'Telegram no está disponible en este momento.'],
    [401, 'Tu sesión ha caducado. Inicia sesión de nuevo.'],
    [500, 'No se pudo completar la operación con Telegram. Inténtalo de nuevo.'],
  ])('a %i when creating the link is explained', async (status, message) => {
    vi.mocked(createTripTelegramLink).mockRejectedValue(new ApiError(status));
    renderSection();

    fireEvent.click(await createButton());

    expect(await screen.findByRole('alert')).toHaveTextContent(message);
    expect(window.open).not.toHaveBeenCalled();
  });

  test('a conflict is explained and the status is reloaded', async () => {
    vi.mocked(createTripTelegramLink).mockRejectedValue(new ApiError(409));
    renderSection();
    const button = await createButton();
    vi.mocked(getTripTelegramStatus).mockResolvedValue(LINKED);

    fireEvent.click(button);

    expect(await screen.findByRole('alert')).toHaveTextContent('el viaje ya tiene un grupo');
    expect(screen.getByText('Grupo de Telegram vinculado')).toBeInTheDocument();
  });

  test('a status that cannot be loaded shows an error', async () => {
    vi.mocked(getTripTelegramStatus).mockRejectedValue(new ApiError(500));
    render(<TripTelegramSection tripId={5} />);

    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudo completar');
    expect(screen.queryByText('Cargando Telegram…')).not.toBeInTheDocument();
  });
});
