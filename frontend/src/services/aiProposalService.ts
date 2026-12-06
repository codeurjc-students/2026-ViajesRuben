import type { ProposalList } from '../types';
import { sendJson } from './apiError';

/** The longest preferences text the server accepts. */
export const MAX_PREFERENCES_LENGTH = 1000;

/**
 * Asks the AI for activities for the trip, from the group's preferences. Nothing is saved. Answers
 * 400 for blank or too long preferences, 403 for someone who may not change the itinerary, 404 for
 * a trip that does not exist, 429 when the usage limit of the AI is reached and 503 when the AI is
 * not available. It can take several seconds.
 */
export function generateProposals(tripId: number, preferences: string): Promise<ProposalList> {
  return sendJson<ProposalList>('POST', `/api/v1/trips/${tripId}/ai-proposals`, { preferences });
}
