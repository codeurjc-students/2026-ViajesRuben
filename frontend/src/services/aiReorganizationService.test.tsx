import { afterEach, describe, expect, test, vi } from 'vitest';
import { applyReorganization, proposeReorganization } from './aiReorganizationService';
import { ApiError } from './apiError';

function answer(status: number, body?: unknown) {
  vi.spyOn(globalThis, 'fetch').mockResolvedValue({
    ok: status >= 200 && status < 300,
    status,
    json: () => Promise.resolve(body),
  } as Response);
}

const CHANGE = {
  activityId: 8,
  name: 'Comida',
  currentDate: '2027-07-10',
  currentStartTime: '11:30:00',
  currentEndTime: '13:00:00',
  date: '2027-07-11',
  startTime: '14:00:00',
  endTime: null,
};

afterEach(() => {
  vi.restoreAllMocks();
});

describe('A2 aiReorganizationService', () => {
  test('proposeReorganization posts to the reorganization URL of the trip', async () => {
    answer(200, { changes: [CHANGE] });

    await expect(proposeReorganization(3)).resolves.toEqual({ changes: [CHANGE] });

    const [url, init] = vi.mocked(fetch).mock.calls[0];
    expect(url).toContain('/api/v1/trips/3/ai-reorganization');
    expect(init?.method).toBe('POST');
  });

  test('applyReorganization patches the activities with only the new schedule', async () => {
    answer(200, []);

    await expect(applyReorganization(3, [CHANGE])).resolves.toEqual([]);

    const [url, init] = vi.mocked(fetch).mock.calls[0];
    expect(url).toContain('/api/v1/trips/3/activities');
    expect(init?.method).toBe('PATCH');
    expect(JSON.parse(init?.body as string)).toEqual({
      changes: [{ activityId: 8, date: '2027-07-11', startTime: '14:00:00', endTime: null }],
    });
  });

  test.each([403, 429, 503])('a %i answer becomes an ApiError', async (status) => {
    answer(status);

    const result = proposeReorganization(3);

    await expect(result).rejects.toBeInstanceOf(ApiError);
    await expect(result).rejects.toMatchObject({ status });
  });
});
