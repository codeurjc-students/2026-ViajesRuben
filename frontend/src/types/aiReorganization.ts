/** Mirrors the backend ScheduleChangeDTO: when an activity is now and when the AI would move it. */
export interface ScheduleChange {
  activityId: number;
  name: string;
  currentDate: string;
  currentStartTime: string | null;
  currentEndTime: string | null;
  date: string;
  startTime: string | null;
  endTime: string | null;
}

/** Mirrors the backend ReorganizationDTO; nothing in it is saved. */
export interface Reorganization {
  changes: ScheduleChange[];
}
