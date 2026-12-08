import { useState } from 'react';
import Alert from 'react-bootstrap/Alert';
import Button from 'react-bootstrap/Button';
import Card from 'react-bootstrap/Card';
import Container from 'react-bootstrap/Container';
import { Link, useParams } from 'react-router';
import { useAuth } from '../hooks/useAuth';
import { useConflicts } from '../hooks/useConflicts';
import { useTrip } from '../hooks/useTrip';
import { applyReorganization, proposeReorganization } from '../services/aiReorganizationService';
import { ApiError } from '../services/apiError';
import type { ScheduleChange } from '../types';
import { formatDayLabel, formatTime } from '../utils/tripFormat';
import ConflictAlert from './ConflictAlert';
import './AiGeneratorPage.css';

function proposeErrorMessage(error: unknown): string {
  const status = error instanceof ApiError ? error.status : undefined;
  if (status === 429) {
    return 'Se ha alcanzado el límite de uso de la IA. Inténtalo más tarde.';
  }
  if (status === 409) {
    return 'El viaje no tiene actividades que reorganizar.';
  }
  return 'El servicio de IA no está disponible ahora. Inténtalo más tarde.';
}

function applyErrorMessage(error: unknown): string {
  const status = error instanceof ApiError ? error.status : undefined;
  if (status === 400) {
    return 'El itinerario o el viaje han cambiado. Pide una nueva propuesta.';
  }
  if (status === 403 || status === 404) {
    return 'No tienes permiso para cambiar este viaje o el viaje ya no existe.';
  }
  return 'No se ha podido aplicar la reorganización. Inténtalo de nuevo.';
}

function when(date: string, startTime: string | null, endTime: string | null): string {
  let times = 'Todo el día';
  if (startTime) {
    times = formatTime(startTime);
    if (endTime) times += ` – ${formatTime(endTime)}`;
  }
  return `${formatDayLabel(date)} · ${times}`;
}

function ChangeCard({ change }: Readonly<{ change: ScheduleChange }>) {
  return (
    <Card as="li" className="ai-proposal">
      <h3 className="ai-proposal__name">{change.name}</h3>
      <dl className="ai-proposal__change">
        <dt>Antes</dt>
        <dd>{when(change.currentDate, change.currentStartTime, change.currentEndTime)}</dd>
        <dt>Después</dt>
        <dd>{when(change.date, change.startTime, change.endTime)}</dd>
      </dl>
    </Card>
  );
}

/**
 * `/trips/:tripId/ai-reorganization` (A2): the creator asks the AI to move activities so that the
 * detected conflicts disappear, reviews the changes and accepts or rejects them all. Nothing is
 * saved until they are accepted.
 */
export default function AiReorganizationPage() {
  const { tripId } = useParams();
  const { user } = useAuth();
  const { trip, error: loadError } = useTrip(tripId);
  const isCreator = trip !== undefined && user?.id === trip.creatorId;
  const { conflicts, reload: reloadConflicts } = useConflicts(isCreator ? trip.id : undefined);
  const [busy, setBusy] = useState<'proposing' | 'applying'>();
  const [error, setError] = useState<string>();
  const [changes, setChanges] = useState<ScheduleChange[]>();
  const [applied, setApplied] = useState(false);

  // Rethrown so the route's error page (inside the layout) is shown.
  if (loadError) throw loadError;

  async function propose(id: number) {
    setBusy('proposing');
    setError(undefined);
    setChanges(undefined);
    setApplied(false);
    try {
      setChanges((await proposeReorganization(id)).changes);
    } catch (proposeError) {
      setError(proposeErrorMessage(proposeError));
    } finally {
      setBusy(undefined);
    }
  }

  async function accept(id: number, accepted: ScheduleChange[]) {
    setBusy('applying');
    setError(undefined);
    try {
      await applyReorganization(id, accepted);
      setChanges(undefined);
      setApplied(true);
      reloadConflicts();
    } catch (applyError) {
      setError(applyErrorMessage(applyError));
    } finally {
      setBusy(undefined);
    }
  }

  function reject() {
    setChanges(undefined);
    setError(undefined);
  }

  return (
    <Container as="main" className="app-main py-4">
      {!trip ? (
        <output className="d-block mb-3 bg-white rounded p-3">Cargando viaje…</output>
      ) : (
        <>
          <p>
            <Link to={`/trips/${trip.id}`} className="btn btn-light btn-lg fw-semibold">
              Volver al viaje
            </Link>
          </p>
          <Card as="section" className="ai-generator" aria-labelledby="ai-reorganization-title">
            <h1 id="ai-reorganization-title" className="h2">
              Reorganizar con IA
            </h1>
            <p className="ai-generator__intro">
              Nuevas fechas y horas para las actividades de «{trip.name}», teniendo en cuenta los
              conflictos. No se añade, elimina ni renombra ninguna actividad.
            </p>
            {isCreator ? (
              <>
                <ConflictAlert tripId={trip.id} conflicts={conflicts} canEdit={false} />
                {conflicts?.budget && (
                  <p className="mt-2 mb-0">
                    La reorganización solo cambia fechas y horas: no corrige el exceso de
                    presupuesto.
                  </p>
                )}
                <Button
                  className="mt-3 align-self-start"
                  disabled={busy !== undefined}
                  onClick={() => propose(trip.id)}
                >
                  {busy === 'proposing' ? 'Proponiendo…' : 'Proponer reorganización'}
                </Button>
              </>
            ) : (
              <Alert variant="info" className="mb-0">
                Solo el creador del viaje puede reorganizar el itinerario.
              </Alert>
            )}
            {error && (
              <Alert variant="danger" className="mt-3 mb-0">
                {error}
              </Alert>
            )}
            {applied && (
              <Alert variant="success" className="mt-3 mb-0">
                Reorganización aplicada.{' '}
                <Alert.Link as={Link} to={`/trips/${trip.id}`}>
                  Ver el itinerario
                </Alert.Link>
              </Alert>
            )}
            {changes?.length === 0 && (
              <output className="d-block mt-3">La IA no propone cambios</output>
            )}
            {changes && changes.length > 0 && (
              <section className="ai-generator__results" aria-labelledby="ai-changes-title">
                <h2 id="ai-changes-title" className="h4">
                  Cambios propuestos
                </h2>
                <ul className="ai-generator__list">
                  {changes.map((change) => (
                    <ChangeCard key={change.activityId} change={change} />
                  ))}
                </ul>
                <div className="ai-proposal__actions">
                  <Button disabled={busy !== undefined} onClick={() => accept(trip.id, changes)}>
                    {busy === 'applying' ? 'Aplicando…' : 'Aceptar'}
                  </Button>
                  <Button
                    variant="outline-secondary"
                    disabled={busy !== undefined}
                    onClick={reject}
                  >
                    Rechazar
                  </Button>
                </div>
              </section>
            )}
          </Card>
        </>
      )}
    </Container>
  );
}
