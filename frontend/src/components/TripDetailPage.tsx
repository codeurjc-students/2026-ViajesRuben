import { useState } from 'react';
import Alert from 'react-bootstrap/Alert';
import Badge from 'react-bootstrap/Badge';
import Card from 'react-bootstrap/Card';
import Container from 'react-bootstrap/Container';
import Button from 'react-bootstrap/Button';
import { Link, useLocation, useNavigate, useParams } from 'react-router';
import { useAuth } from '../hooks/useAuth';
import { useConflicts } from '../hooks/useConflicts';
import { useHasActivities } from '../hooks/useHasActivities';
import { useTrip } from '../hooks/useTrip';
import { useTripCost } from '../hooks/useTripCost';
import { useTripSpending } from '../hooks/useTripSpending';
import { setPublication } from '../services/tripService';
import type { Trip } from '../types';
import { formatBudget, formatDateRange } from '../utils/tripFormat';
import ActivityLogSection from './ActivityLogSection';
import ConflictAlert from './ConflictAlert';
import DeleteTripModal from './DeleteTripModal';
import InvitationsSection from './InvitationsSection';
import ItinerarySection from './ItinerarySection';
import ParticipantsSection from './ParticipantsSection';
import SpendingSection from './SpendingSection';
import StoredImage from './StoredImage';
import TripTelegramSection from './TripTelegramSection';
import './TripDetailPage.css';

function TripFacts({
  trip,
  remainingBudget,
}: Readonly<{ trip: Trip; remainingBudget: number | null | undefined }>) {
  return (
    <dl className="trip-detail__facts">
      <dt>Destino</dt>
      <dd>{trip.destination}</dd>
      <dt>Fechas</dt>
      <dd>{formatDateRange(trip.startDate, trip.endDate)}</dd>
      {trip.budget !== null && (
        <>
          <dt>Presupuesto</dt>
          <dd>{formatBudget(trip.budget)}</dd>
          {remainingBudget != null && (
            <>
              <dt>Presupuesto restante</dt>
              <dd className={remainingBudget < 0 ? 'text-danger' : undefined}>
                {formatBudget(remainingBudget)}
              </dd>
            </>
          )}
        </>
      )}
    </dl>
  );
}

interface TripActionsProps {
  tripId: number;
  isCreator: boolean;
  moderating: boolean;
  published: boolean;
  saving: boolean;
  publicationFailed: boolean;
  onTogglePublication: () => void;
  onDelete: () => void;
}

/** The creator's buttons, or the administrator's delete button; nothing for a participant. */
function TripActions({
  tripId,
  isCreator,
  moderating,
  published,
  saving,
  publicationFailed,
  onTogglePublication,
  onDelete,
}: Readonly<TripActionsProps>) {
  if (moderating) {
    return (
      <div className="d-flex flex-wrap gap-2">
        <Button variant="outline-danger" onClick={onDelete}>
          Eliminar viaje
        </Button>
      </div>
    );
  }
  if (!isCreator) return null;
  return (
    <>
      {publicationFailed && (
        <Alert variant="danger" role="alert">
          No se pudo cambiar la visibilidad del viaje. Inténtalo de nuevo.
        </Alert>
      )}
      <div className="d-flex flex-wrap gap-2">
        <Button
          variant={published ? 'outline-secondary' : 'outline-success'}
          disabled={saving}
          onClick={onTogglePublication}
        >
          {published ? 'Despublicar' : 'Publicar'}
        </Button>
        <Link to={`/trips/${tripId}/edit`} className="btn btn-outline-primary">
          Editar
        </Link>
        <Button variant="outline-danger" onClick={onDelete}>
          Eliminar
        </Button>
      </div>
    </>
  );
}

/**
 * `/trips/:tripId`: the trip's summary and its itinerary. The creator also sees the invitations
 * (I1) and the participants (I3). A participant (I2) has no button to change the trip itself, but
 * plans its itinerary together with the creator (I4), and sees who else joined. Everyone who opens
 * the trip, the administrator included, reads its change log (I4) below the itinerary. The creator
 * and the participants also see the spending charts (I5) between the two. The
 * administrator reviewing another user's trip (B8) sees it read-only, with only a delete button.
 */
export default function TripDetailPage() {
  const { tripId } = useParams();
  const { user } = useAuth();
  const navigate = useNavigate();
  // A message left by the page that sent the user here, e.g. after copying a public itinerary (I9).
  const notice = (useLocation().state as { notice?: string } | null)?.notice;
  const [noticeDismissed, setNoticeDismissed] = useState(false);
  const { trip, error } = useTrip(tripId);
  const { conflicts, reload: reloadConflicts } = useConflicts(trip?.id);
  const { cost, reload: reloadCost } = useTripCost(trip?.id);
  const [confirming, setConfirming] = useState(false);
  // The trip as the last publication change left it; the loaded one until the creator changes it.
  const [updated, setUpdated] = useState<Trip>();
  const [saving, setSaving] = useState(false);
  const [publicationFailed, setPublicationFailed] = useState(false);
  // Changes with every deletion made here, so the change log is read again (it remounts).
  const [logVersion, setLogVersion] = useState(0);
  const isCreator = trip !== undefined && user?.id === trip.creatorId;
  const moderating = trip !== undefined && !isCreator && user?.role === 'ADMIN';
  // The server only lets the creator, the administrator and the participants read a trip.
  const isParticipant = trip !== undefined && !isCreator && !moderating;
  // The creator and the participants plan the itinerary together; the administrator only reads.
  const canEditItinerary = isCreator || isParticipant;
  const published = (updated?.id === trip?.id ? updated : trip)?.published ?? false;
  // The spending charts (I5) are for the creator and the participants, so nobody else asks for them.
  const {
    spending,
    failed: spendingFailed,
    reload: reloadSpending,
  } = useTripSpending(canEditItinerary ? trip?.id : undefined);

  // The AI reorganization (A2) is the creator's, and only makes sense with activities. They are
  // added on other pages, so coming back from them mounts this one and asks again.
  const { hasActivities, reload: reloadHasActivities } = useHasActivities(
    isCreator ? trip.id : undefined,
  );

  // Rethrown so the route's error page (inside the layout) is shown.
  if (error) throw error;

  async function togglePublication(id: number) {
    setSaving(true);
    setPublicationFailed(false);
    try {
      setUpdated(await setPublication(id, !published));
    } catch {
      setPublicationFailed(true);
    } finally {
      setSaving(false);
    }
  }

  return (
    <Container as="main" className="app-main py-4">
      <p>
        <Link to={moderating ? '/admin/trips' : '/trips'} className="trip-detail__back">
          {moderating ? 'Volver a Viajes' : 'Volver a Mis viajes'}
        </Link>
      </p>
      {notice && !noticeDismissed && (
        <Alert variant="success" dismissible onClose={() => setNoticeDismissed(true)}>
          {notice}
        </Alert>
      )}
      {!trip ? (
        <output className="d-block mb-3 bg-white rounded p-3">Cargando viaje…</output>
      ) : (
        <Card as="article" className="trip-detail">
          <div className="trip-detail__cover">
            <StoredImage
              id={trip.coverImageId ?? undefined}
              alt={trip.coverImageId ? `Portada de ${trip.name}` : ''}
            />
          </div>
          <div className="trip-detail__body">
            <h1 className="trip-detail__title">{trip.name}</h1>
            {published && (
              <p>
                <Badge bg="success">Público</Badge>
              </p>
            )}
            <TripFacts trip={trip} remainingBudget={cost?.remainingBudget} />
            {trip.description && <p className="trip-detail__description">{trip.description}</p>}
            <TripActions
              tripId={trip.id}
              isCreator={isCreator}
              moderating={moderating}
              published={published}
              saving={saving}
              publicationFailed={publicationFailed}
              onTogglePublication={() => togglePublication(trip.id)}
              onDelete={() => setConfirming(true)}
            />
          </div>
          <DeleteTripModal
            trip={trip}
            show={confirming}
            onCancel={() => setConfirming(false)}
            onDeleted={() => navigate(moderating ? '/admin/trips' : '/trips')}
          />
        </Card>
      )}
      {trip && <ConflictAlert tripId={trip.id} conflicts={conflicts} canEdit={canEditItinerary} />}
      {trip && (
        <ItinerarySection
          trip={trip}
          canEdit={canEditItinerary}
          canReorganize={hasActivities}
          onActivityDeleted={() => {
            reloadConflicts();
            reloadCost();
            reloadSpending();
            reloadHasActivities();
            setLogVersion((version) => version + 1);
          }}
        />
      )}
      {trip && canEditItinerary && <SpendingSection spending={spending} failed={spendingFailed} />}
      {trip && <ActivityLogSection key={logVersion} tripId={trip.id} />}
      {trip && (isCreator || isParticipant) && (
        <ParticipantsSection tripId={trip.id} tripName={trip.name} canRemove={isCreator} />
      )}
      {trip && isCreator && <InvitationsSection tripId={trip.id} />}
      {trip && isCreator && <TripTelegramSection tripId={trip.id} />}
    </Container>
  );
}
