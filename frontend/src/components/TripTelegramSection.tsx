import { useEffect, useState } from 'react';
import Alert from 'react-bootstrap/Alert';
import Button from 'react-bootstrap/Button';
import Card from 'react-bootstrap/Card';
import { Link } from 'react-router';
import { ApiError } from '../services/apiError';
import { createTripTelegramLink, getTripTelegramStatus } from '../services/tripService';
import type { TripTelegramStatus } from '../types';
import './TripTelegramSection.css';

const NOT_AVAILABLE = 'Telegram no está disponible en este momento.';

function errorMessage(error: unknown): string {
  const status = error instanceof ApiError ? error.status : undefined;
  if (status === 503) return NOT_AVAILABLE;
  if (status === 409) {
    return 'No se pudo crear el enlace: el viaje ya tiene un grupo o no tienes Telegram conectado.';
  }
  if (status === 401) return 'Tu sesión ha caducado. Inicia sesión de nuevo.';
  return 'No se pudo completar la operación con Telegram. Inténtalo de nuevo.';
}

/** The trip's Telegram group, for its creator: creates it through a one-time link to the bot. */
export default function TripTelegramSection({ tripId }: Readonly<{ tripId: number }>) {
  const [status, setStatus] = useState<TripTelegramStatus>();
  const [linkUrl, setLinkUrl] = useState<string>();
  const [error, setError] = useState<string>();
  const [stillPending, setStillPending] = useState(false);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    let cancelled = false;
    getTripTelegramStatus(tripId)
      .then((loaded) => {
        if (!cancelled) setStatus(loaded);
      })
      .catch((loadError: unknown) => {
        if (!cancelled) setError(errorMessage(loadError));
      });
    return () => {
      cancelled = true;
    };
  }, [tripId]);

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

  function createGroup() {
    void run(async () => {
      try {
        const { url } = await createTripTelegramLink(tripId);
        setLinkUrl(url);
        window.open(url, '_blank', 'noopener,noreferrer');
      } catch (linkError) {
        // The trip or the account changed elsewhere: show how they are now.
        if (linkError instanceof ApiError && linkError.status === 409) {
          setLinkUrl(undefined);
          setStatus(await getTripTelegramStatus(tripId));
        }
        throw linkError;
      }
    });
  }

  function check() {
    void run(async () => {
      const loaded = await getTripTelegramStatus(tripId);
      setStatus(loaded);
      if (loaded.groupLinked) setLinkUrl(undefined);
      else setStillPending(true);
    });
  }

  function content(current: TripTelegramStatus) {
    if (current.groupLinked) return <p className="mb-0">Grupo de Telegram vinculado</p>;
    if (!current.available) return <p className="mb-0">{NOT_AVAILABLE}</p>;
    if (!current.creatorConnected) {
      return (
        <>
          <p>
            Para crear el grupo, <Link to="/profile">conecta Telegram en tu perfil</Link>.
          </p>
          <Button disabled>Crear grupo de Telegram</Button>
        </>
      );
    }
    return (
      <>
        <p>
          Crea antes un grupo en Telegram. Después pulsa «Crear grupo de Telegram», elígelo, añade
          el bot y acepta hacerlo administrador. Si Telegram muestra un error la primera vez, vuelve
          a abrir el enlace y elige el mismo grupo. El enlace caduca en 15 minutos.
        </p>
        {linkUrl && (
          <>
            <p>
              <a href={linkUrl} target="_blank" rel="noopener noreferrer">
                Abrir el enlace
              </a>
            </p>
            {stillPending && <output className="d-block mb-3">Todavía no está vinculado.</output>}
          </>
        )}
        <div className="d-flex flex-wrap gap-2">
          <Button onClick={createGroup} disabled={busy}>
            Crear grupo de Telegram
          </Button>
          {linkUrl && (
            <Button variant="outline-primary" onClick={check} disabled={busy}>
              Comprobar
            </Button>
          )}
        </div>
      </>
    );
  }

  return (
    <Card as="section" className="trip-telegram" aria-labelledby="trip-telegram-title">
      <h2 id="trip-telegram-title" className="h3 mb-3">
        Telegram
      </h2>
      {error && <Alert variant="danger">{error}</Alert>}
      {status && content(status)}
      {!status && !error && <output className="d-block">Cargando Telegram…</output>}
    </Card>
  );
}
