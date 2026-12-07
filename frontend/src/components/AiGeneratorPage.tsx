import { useRef, useState, type SubmitEvent } from 'react';
import Alert from 'react-bootstrap/Alert';
import Button from 'react-bootstrap/Button';
import Card from 'react-bootstrap/Card';
import Container from 'react-bootstrap/Container';
import Form from 'react-bootstrap/Form';
import { Link, useParams } from 'react-router';
import { useAuth } from '../hooks/useAuth';
import { useTrip } from '../hooks/useTrip';
import { createActivity } from '../services/activityService';
import { ApiError } from '../services/apiError';
import { generateProposals, MAX_PREFERENCES_LENGTH } from '../services/aiProposalService';
import type { ActivityProposal } from '../types';
import { dayNumber } from '../utils/tripDays';
import { formatBudget, formatDayLabel, formatTime } from '../utils/tripFormat';
import CategoryName from './CategoryName';
import './AiGeneratorPage.css';

function generateErrorMessage(error: unknown): string {
  if (error instanceof ApiError && error.status === 429) {
    return 'Se ha alcanzado el límite de uso de la IA. Inténtalo más tarde.';
  }
  return 'El servicio de IA no está disponible ahora. Inténtalo más tarde.';
}

function schedule(proposal: ActivityProposal): string {
  if (!proposal.startTime) return 'Todo el día';
  if (!proposal.endTime) return formatTime(proposal.startTime);
  return `${formatTime(proposal.startTime)} – ${formatTime(proposal.endTime)}`;
}

function acceptErrorMessage(error: unknown): string {
  const status = error instanceof ApiError ? error.status : undefined;
  if (status === 400) {
    return 'Esta propuesta ya no es válida para el viaje (por ejemplo, han cambiado las fechas).';
  }
  if (status === 403 || status === 404) {
    return 'No tienes permiso para cambiar este viaje o el viaje ya no existe.';
  }
  return 'No se ha podido añadir la actividad. Inténtalo de nuevo.';
}

/** A proposal on screen and what the user has done with it. */
interface ReviewedProposal {
  key: number;
  proposal: ActivityProposal;
  status: 'pending' | 'saving' | 'added';
  error?: string;
}

interface ProposalCardProps {
  item: ReviewedProposal;
  tripStartDate: string;
  onAccept: () => void;
  onReject: () => void;
}

function ProposalCard({ item, tripStartDate, onAccept, onReject }: Readonly<ProposalCardProps>) {
  const { proposal, status, error } = item;
  return (
    <Card as="li" className="ai-proposal">
      <p className="ai-proposal__when">
        Día {dayNumber(proposal.date, tripStartDate)} · {formatDayLabel(proposal.date)} ·{' '}
        {schedule(proposal)}
      </p>
      <h3 className="ai-proposal__name">{proposal.name}</h3>
      {(proposal.category || proposal.location) && (
        <p className="ai-proposal__meta">
          {proposal.category && <CategoryName category={proposal.category} />}
          {proposal.category && proposal.location && ' — '}
          {proposal.location}
        </p>
      )}
      {proposal.cost !== null && <p className="ai-proposal__cost">{formatBudget(proposal.cost)}</p>}
      {proposal.description && <p className="ai-proposal__description">{proposal.description}</p>}
      {error && (
        <Alert variant="danger" className="mt-2 mb-0">
          {error}
        </Alert>
      )}
      {status === 'added' && <output className="ai-proposal__added">Añadida al itinerario</output>}
      <div className="ai-proposal__actions">
        <Button size="sm" disabled={status !== 'pending'} onClick={onAccept}>
          {status === 'saving' ? 'Añadiendo…' : 'Aceptar'}
        </Button>
        <Button
          size="sm"
          variant="outline-secondary"
          disabled={status !== 'pending'}
          onClick={onReject}
        >
          Rechazar
        </Button>
      </div>
    </Card>
  );
}

/**
 * `/trips/:tripId/ai-generator` (A1): the creator and the participants describe what the group
 * likes and the AI proposes activities for the trip. The proposals are not saved: accepting one
 * creates that activity in the itinerary, and rejecting one only removes it from the screen.
 */
export default function AiGeneratorPage() {
  const { tripId } = useParams();
  const { user } = useAuth();
  const { trip, error: loadError } = useTrip(tripId);
  const [preferences, setPreferences] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string>();
  const [proposals, setProposals] = useState<ReviewedProposal[]>();
  // Never reused, so a late answer of a replaced list cannot change a new card.
  const lastKey = useRef(0);

  // Rethrown so the route's error page (inside the layout) is shown.
  if (loadError) throw loadError;

  // The server only lets the creator, the administrator and the participants read a trip, and the
  // administrator only moderates: whoever is not the administrator and could read it may plan it.
  const canGenerate = trip !== undefined && (user?.id === trip.creatorId || user?.role !== 'ADMIN');

  async function generate(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!trip) return;
    setBusy(true);
    setError(undefined);
    try {
      const generated = await generateProposals(trip.id, preferences.trim());
      setProposals(
        generated.proposals.map((proposal) => ({
          key: ++lastKey.current,
          proposal,
          status: 'pending',
        })),
      );
    } catch (generateError) {
      setError(generateErrorMessage(generateError));
    } finally {
      setBusy(false);
    }
  }

  function update(key: number, changes: Partial<ReviewedProposal>) {
    setProposals((current) =>
      current?.map((item) => (item.key === key ? { ...item, ...changes } : item)),
    );
  }

  async function accept(tripId: number, { key, proposal }: ReviewedProposal) {
    update(key, { status: 'saving', error: undefined });
    try {
      await createActivity(tripId, proposal);
      update(key, { status: 'added' });
    } catch (acceptError) {
      update(key, { status: 'pending', error: acceptErrorMessage(acceptError) });
    }
  }

  function reject(key: number) {
    setProposals((current) => current?.filter((item) => item.key !== key));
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
          <Card as="section" className="ai-generator" aria-labelledby="ai-generator-title">
            <h1 id="ai-generator-title" className="h2">
              Propuestas con IA
            </h1>
            <p className="ai-generator__intro">
              Propuestas de actividades para «{trip.name}» ({trip.destination}), según lo que le
              gusta al grupo.
            </p>
            {canGenerate ? (
              <Form onSubmit={generate}>
                <Form.Group controlId="ai-preferences">
                  <Form.Label>Preferencias del grupo</Form.Label>
                  <Form.Control
                    as="textarea"
                    rows={4}
                    required
                    maxLength={MAX_PREFERENCES_LENGTH}
                    disabled={busy}
                    value={preferences}
                    onChange={(event) => setPreferences(event.target.value)}
                  />
                  <Form.Text>
                    Por ejemplo: museos, comida local y planes tranquilos por la tarde.
                  </Form.Text>
                </Form.Group>
                {error && (
                  <Alert variant="danger" className="mt-3 mb-0">
                    {error}
                  </Alert>
                )}
                <Button type="submit" className="mt-3" disabled={busy || !preferences.trim()}>
                  {busy ? 'Generando…' : 'Generar propuestas'}
                </Button>
              </Form>
            ) : (
              <Alert variant="info" className="mb-0">
                Solo el creador y los participantes del viaje pueden generar propuestas.
              </Alert>
            )}
            {proposals && (
              <section className="ai-generator__results" aria-labelledby="ai-proposals-title">
                <h2 id="ai-proposals-title" className="h4">
                  Actividades propuestas
                </h2>
                <ol className="ai-generator__list">
                  {proposals.map((item) => (
                    <ProposalCard
                      key={item.key}
                      item={item}
                      tripStartDate={trip.startDate}
                      onAccept={() => accept(trip.id, item)}
                      onReject={() => reject(item.key)}
                    />
                  ))}
                </ol>
              </section>
            )}
          </Card>
        </>
      )}
    </Container>
  );
}
