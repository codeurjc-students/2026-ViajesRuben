import type { ActivityCategory } from './activity';

/**
 * Mirrors the backend ActivityProposalDTO: an activity that the AI suggests, with the fields and the
 * limits of an activity. It is not saved. The date is inside the trip and the times are "HH:mm:ss".
 */
export interface ActivityProposal {
  name: string;
  date: string;
  startTime: string | null;
  endTime: string | null;
  location: string | null;
  description: string | null;
  cost: number | null;
  category: ActivityCategory | null;
}

/** Mirrors the backend ProposalListDTO: at least one proposal. */
export interface ProposalList {
  proposals: ActivityProposal[];
}
