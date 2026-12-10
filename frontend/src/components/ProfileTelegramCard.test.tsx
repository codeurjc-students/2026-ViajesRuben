import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest';
import ProfileTelegramCard from './ProfileTelegramCard';
import { ApiError, NetworkError } from '../services/apiError';
import { createTelegramLink, disconnectTelegram, getTelegramStatus } from '../services/userService';

vi.mock('../services/userService');

const URL = 'https://t.me/tripmate_bot?start=abc';
const NOT_AVAILABLE = 'Telegram no está disponible en este momento.';
const GENERIC = 'No se pudo completar la operación con Telegram. Inténtalo de nuevo.';

const NOT_CONNECTED = { available: true, connected: false };
const CONNECTED = { available: true, connected: true };

function click(name: string) {
  fireEvent.click(screen.getByRole('button', { name }));
}

/** Renders the card once the status has arrived. */
async function renderWith(status: { available: boolean; connected: boolean }) {
  vi.mocked(getTelegramStatus).mockResolvedValueOnce(status);
  render(<ProfileTelegramCard userId={7} />);
  await waitFor(() => expect(screen.queryByText('Cargando Telegram…')).not.toBeInTheDocument());
}

beforeEach(() => {
  vi.resetAllMocks();
  vi.spyOn(window, 'open').mockReturnValue(null);
});

afterEach(() => {
  vi.restoreAllMocks();
});

describe('A3 ProfileTelegramCard', () => {
  test('without a bot there is a note and no button', async () => {
    await renderWith({ available: false, connected: false });

    expect(getTelegramStatus).toHaveBeenCalledWith(7);
    expect(screen.getByText(NOT_AVAILABLE)).toBeInTheDocument();
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });

  test('connecting opens the link in a new tab and explains what to do', async () => {
    vi.mocked(createTelegramLink).mockResolvedValue({
      url: URL,
      expiresAt: '2026-12-10T10:15:00Z',
    });
    await renderWith(NOT_CONNECTED);
    expect(screen.queryByRole('button', { name: 'Comprobar conexión' })).not.toBeInTheDocument();

    click('Conectar Telegram');

    expect(await screen.findByRole('link', { name: 'Abrir el enlace' })).toHaveAttribute(
      'href',
      URL,
    );
    expect(createTelegramLink).toHaveBeenCalledWith(7);
    expect(window.open).toHaveBeenCalledWith(URL, '_blank', 'noopener,noreferrer');
    expect(screen.getByText(/pulsa «Iniciar». El enlace caduca en 15 minutos/)).toBeInTheDocument();
  });

  test('checking the connection reloads the status', async () => {
    vi.mocked(createTelegramLink).mockResolvedValue({
      url: URL,
      expiresAt: '2026-12-10T10:15:00Z',
    });
    await renderWith(NOT_CONNECTED);
    click('Conectar Telegram');
    await screen.findByRole('button', { name: 'Comprobar conexión' });

    vi.mocked(getTelegramStatus).mockResolvedValueOnce(NOT_CONNECTED);
    click('Comprobar conexión');
    expect(await screen.findByText('Todavía no está conectado.')).toBeInTheDocument();

    vi.mocked(getTelegramStatus).mockResolvedValueOnce(CONNECTED);
    click('Comprobar conexión');
    expect(await screen.findByText('Telegram conectado')).toBeInTheDocument();
    expect(screen.queryByRole('link')).not.toBeInTheDocument();
  });

  test('disconnecting asks for confirmation first', async () => {
    vi.mocked(disconnectTelegram).mockResolvedValue();
    await renderWith(CONNECTED);

    click('Desconectar');
    const dialog = screen.getByRole('dialog', { name: 'Desconectar Telegram' });
    expect(disconnectTelegram).not.toHaveBeenCalled();
    fireEvent.click(within(dialog).getByRole('button', { name: 'Desconectar' }));

    expect(await screen.findByRole('button', { name: 'Conectar Telegram' })).toBeInTheDocument();
    expect(disconnectTelegram).toHaveBeenCalledWith(7);
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
  });

  test('cancelling keeps the connection', async () => {
    await renderWith(CONNECTED);

    click('Desconectar');
    click('Cancelar');

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(disconnectTelegram).not.toHaveBeenCalled();
    expect(screen.getByText('Telegram conectado')).toBeInTheDocument();
  });

  test('a failed disconnection is explained in the dialog, which stays open', async () => {
    vi.mocked(disconnectTelegram).mockRejectedValue(new NetworkError());
    await renderWith(CONNECTED);

    click('Desconectar');
    const dialog = screen.getByRole('dialog');
    fireEvent.click(within(dialog).getByRole('button', { name: 'Desconectar' }));

    expect(await within(dialog).findByRole('alert')).toHaveTextContent(GENERIC);
    expect(screen.getByRole('dialog')).toBeInTheDocument();
  });

  test.each([
    [new ApiError(503), NOT_AVAILABLE],
    [new ApiError(401), 'Tu sesión ha caducado. Inicia sesión de nuevo.'],
    [new ApiError(500), GENERIC],
  ])('a link that fails with %s is explained and nothing is opened', async (failure, message) => {
    vi.mocked(createTelegramLink).mockRejectedValue(failure);
    await renderWith(NOT_CONNECTED);

    click('Conectar Telegram');

    expect(await screen.findByRole('alert')).toHaveTextContent(message);
    expect(window.open).not.toHaveBeenCalled();
  });

  test('a status that cannot be loaded is explained', async () => {
    vi.mocked(getTelegramStatus).mockRejectedValue(new NetworkError());

    render(<ProfileTelegramCard userId={7} />);

    expect(await screen.findByRole('alert')).toHaveTextContent(GENERIC);
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });
});
