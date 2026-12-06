import { afterEach, describe, expect, test, vi } from 'vitest';
import { generateProposals } from './aiProposalService';
import { ApiError } from './apiError';

afterEach(() => {
  vi.restoreAllMocks();
});

describe('A1 aiProposalService', () => {
  test('generateProposals posts the preferences to the trip and returns the proposals', async () => {
    const list = {
      proposals: [
        {
          name: 'Museo',
          date: '2027-05-01',
          startTime: '10:00:00',
          endTime: null,
          location: null,
          description: null,
          cost: 12.5,
          category: 'SIGHTSEEING',
        },
      ],
    };
    vi.spyOn(globalThis, 'fetch').mockResolvedValue({
      ok: true,
      status: 200,
      json: () => Promise.resolve(list),
    } as Response);

    await expect(generateProposals(3, 'Museos y comida')).resolves.toEqual(list);

    const [url, init] = vi.mocked(fetch).mock.calls[0];
    expect(String(url)).toContain('/api/v1/trips/3/ai-proposals');
    expect(init).toMatchObject({ method: 'POST' });
    expect(JSON.parse(String((init as RequestInit).body))).toEqual({
      preferences: 'Museos y comida',
    });
  });

  test.each([400, 403, 404, 429, 503])(
    'a %i answer is an ApiError with that status',
    async (status) => {
      vi.spyOn(globalThis, 'fetch').mockResolvedValue({ ok: false, status } as Response);

      await expect(generateProposals(3, 'Museos')).rejects.toEqual(new ApiError(status));
    },
  );
});
