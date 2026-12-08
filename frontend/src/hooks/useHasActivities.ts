import { useCallback, useEffect, useState } from 'react';
import { getActivities } from '../services/activityService';

interface Loaded {
  id: number;
  hasActivities: boolean;
}

export interface HasActivitiesLoad {
  /** Whether the trip has any activity, on any day; false until the answer arrives. */
  hasActivities: boolean;
  /** Asks the server again, e.g. after an activity was deleted. */
  reload: () => void;
}

/**
 * Whether the trip has activities: the itinerary only loads one day, so one activity of the whole
 * trip is asked for. A failure counts as none.
 */
export function useHasActivities(tripId: number | undefined): HasActivitiesLoad {
  // The answer is kept with its id, so another trip's answer is never used.
  const [loaded, setLoaded] = useState<Loaded>();
  const [version, setVersion] = useState(0);

  useEffect(() => {
    if (tripId === undefined) return;
    let cancelled = false;
    getActivities(tripId, undefined, 0, 1)
      .then((page) => {
        if (!cancelled) setLoaded({ id: tripId, hasActivities: page.totalElements > 0 });
      })
      .catch(() => {
        // Nothing to reorganize can be offered.
      });
    return () => {
      cancelled = true;
    };
  }, [tripId, version]);

  const reload = useCallback(() => setVersion((current) => current + 1), []);
  return { hasActivities: loaded?.id === tripId && loaded?.hasActivities === true, reload };
}
