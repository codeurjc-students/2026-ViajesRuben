import type { Activity, Reorganization, ScheduleChange } from '../types';
import { request, sendJson } from './apiError';

/**
 * Asks the AI to reorganize the trip's itinerary; nothing is saved. Only for the creator: 403 for
 * anyone else, 404 without that trip, 409 when it has no activities, 429 when the usage limit of
 * the AI is reached and 503 when it is not available.
 */
export function proposeReorganization(tripId: number): Promise<Reorganization> {
  return request<Reorganization>(`/api/v1/trips/${tripId}/ai-reorganization`, { method: 'POST' });
}

/**
 * Applies the reviewed changes, all of them or none, and returns those activities. Answers 400 for a
 * date outside the trip, 403 for anyone but the creator and 404 when the trip or one of the
 * activities no longer exists.
 */
export function applyReorganization(
  tripId: number,
  changes: ScheduleChange[],
): Promise<Activity[]> {
  return sendJson<Activity[]>('PATCH', `/api/v1/trips/${tripId}/activities`, {
    changes: changes.map(({ activityId, date, startTime, endTime }) => ({
      activityId,
      date,
      startTime,
      endTime,
    })),
  });
}
