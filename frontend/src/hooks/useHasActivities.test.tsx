import { act, renderHook, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, test, vi } from 'vitest';
import { getActivities } from '../services/activityService';
import { ApiError } from '../services/apiError';
import { activityOf, pageOf } from '../testHelpers';
import { useHasActivities } from './useHasActivities';

vi.mock('../services/activityService', () => ({ getActivities: vi.fn() }));

beforeEach(() => {
  vi.mocked(getActivities).mockReset();
});

describe('A2 useHasActivities', () => {
  test('asks for one activity of the whole trip', async () => {
    vi.mocked(getActivities).mockResolvedValue(pageOf([activityOf()]));

    const { result } = renderHook(() => useHasActivities(3));

    expect(result.current.hasActivities).toBe(false);
    await waitFor(() => expect(result.current.hasActivities).toBe(true));
    expect(getActivities).toHaveBeenCalledWith(3, undefined, 0, 1);
  });

  test('asks again on reload', async () => {
    vi.mocked(getActivities)
      .mockResolvedValueOnce(pageOf([activityOf()]))
      .mockResolvedValue(pageOf([]));
    const { result } = renderHook(() => useHasActivities(3));
    await waitFor(() => expect(result.current.hasActivities).toBe(true));

    act(() => result.current.reload());

    await waitFor(() => expect(result.current.hasActivities).toBe(false));
  });

  test('asks nothing without a trip', () => {
    const { result } = renderHook(() => useHasActivities(undefined));

    expect(result.current.hasActivities).toBe(false);
    expect(getActivities).not.toHaveBeenCalled();
  });

  test('a failure counts as no activities', async () => {
    vi.mocked(getActivities).mockRejectedValue(new ApiError(500));

    const { result } = renderHook(() => useHasActivities(3));

    await waitFor(() => expect(getActivities).toHaveBeenCalled());
    expect(result.current.hasActivities).toBe(false);
  });
});
