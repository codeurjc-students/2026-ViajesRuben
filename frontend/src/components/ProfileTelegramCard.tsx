import { useEffect, useState } from 'react';
import Alert from 'react-bootstrap/Alert';
import Button from 'react-bootstrap/Button';
import Card from 'react-bootstrap/Card';
import { ApiError } from '../services/apiError';
import { createTelegramLink, disconnectTelegram, getTelegramStatus } from '../services/userService';
import type { TelegramStatus } from '../types';
import ConfirmModal from './ConfirmModal';

const NOT_AVAILABLE = 'Telegram no está disponible en este momento.';

function errorMessage(error: unknown): string {
  const status = error instanceof ApiError ? error.status : undefined;
  if (status === 503) return NOT_AVAILABLE;
  if (status === 401) return 'Tu sesión ha caducado. Inicia sesión de nuevo.';
  return 'No se pudo completar la operación con Telegram. Inténtalo de nuevo.';
}

/** Connects one's own Telegram account through a one-time link to the bot, or disconnects it. */
export default function ProfileTelegramCard({ userId }: Readonly<{ userId: number }>) {
  const [status, setStatus] = useState<TelegramStatus>();
  const [linkUrl, setLinkUrl] = useState<string>();
  const [error, setError] = useState<string>();
  const [stillPending, setStillPending] = useState(false);
  const [busy, setBusy] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [disconnectError, setDisconnectError] = useState<string>();

  useEffect(() => {
    let cancelled = false;
    getTelegramStatus(userId)
      .then((loaded) => {
        if (!cancelled) setStatus(loaded);
      })
      .catch((loadError: unknown) => {
        if (!cancelled) setError(errorMessage(loadError));
      });
    return () => {
      cancelled = true;
    };
  }, [userId]);

  async function run(action: () => Promise<void>) {
    setBusy(true);
    setError(undefined);
    setStillPending(false);
    try {
      await action();
    } catch (actionError) {
      setError(errorMessage(actionError));
    } finally {
      setBusy(false);
    }
  }

  function connect() {
    void run(async () => {
      const { url } = await createTelegramLink(userId);
      setLinkUrl(url);
      window.open(url, '_blank', 'noopener,noreferrer');
    });
  }

  function check() {
    void run(async () => {
      const loaded = await getTelegramStatus(userId);
      setStatus(loaded);
      if (loaded.connected) setLinkUrl(undefined);
      else setStillPending(true);
    });
  }

  async function disconnect() {
    setBusy(true);
    setDisconnectError(undefined);
    try {
      await disconnectTelegram(userId);
      setStatus({ available: true, connected: false });
      setConfirming(false);
    } catch (unlinkError) {
      setDisconnectError(errorMessage(unlinkError));
    } finally {
      setBusy(false);
    }
  }

  function content(current: TelegramStatus) {
    if (!current.available) return <p className="mb-0">{NOT_AVAILABLE}</p>;
    if (current.connected) {
      return (
        <>
          <p>Telegram conectado</p>
          <Button variant="outline-danger" onClick={() => setConfirming(true)}>
            Desconectar
          </Button>
        </>
      );
    }
    return (
      <>
        <p>Conecta tu cuenta de Telegram con TripMate.</p>
        {linkUrl && (
          <>
            <p>
              Abre Telegram y pulsa «Iniciar». El enlace caduca en 15 minutos.{' '}
              <a href={linkUrl} target="_blank" rel="noopener noreferrer">
                Abrir el enlace
              </a>
            </p>
            {stillPending && <output className="d-block mb-3">Todavía no está conectado.</output>}
          </>
        )}
        <div className="d-flex flex-wrap gap-2">
          <Button onClick={connect} disabled={busy}>
            Conectar Telegram
          </Button>
          {linkUrl && (
            <Button variant="outline-primary" onClick={check} disabled={busy}>
              Comprobar conexión
            </Button>
          )}
        </div>
      </>
    );
  }

  return (
    <Card as="section" className="profile-card" aria-labelledby="profile-telegram-title">
      <h2 id="profile-telegram-title" className="profile-card__title">
        Telegram
      </h2>
      {error && <Alert variant="danger">{error}</Alert>}
      {status && content(status)}
      {!status && !error && <output className="d-block">Cargando Telegram…</output>}
      <ConfirmModal
        show={confirming}
        title="Desconectar Telegram"
        confirmLabel="Desconectar"
        busyLabel="Desconectando…"
        busy={busy}
        error={disconnectError}
        onConfirm={() => void disconnect()}
        onCancel={() => {
          setConfirming(false);
          setDisconnectError(undefined);
        }}
      >
        TripMate dejará de estar conectado con tu cuenta de Telegram.
      </ConfirmModal>
    </Card>
  );
}
