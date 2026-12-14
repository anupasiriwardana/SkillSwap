import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { api, applyFieldErrors, errorMessage, http, setUnauthorizedHandler, tokenStore } from './api';

describe('errorMessage', () => {
  it('uses the detail from the API problem response', () => {
    const error = { response: { data: { detail: 'That email is already registered' } } };
    expect(errorMessage(error)).toBe('That email is already registered');
  });

  it('explains a network failure (request sent, no response)', () => {
    expect(errorMessage({ request: {} })).toMatch(/could not reach the server/);
  });

  it('falls back to the given message', () => {
    expect(errorMessage(new Error('boom'), 'Could not save')).toBe('Could not save');
  });
});

describe('applyFieldErrors', () => {
  it('copies each server field error onto the form', () => {
    const setError = vi.fn(); // a fake react-hook-form setError that records its calls
    const error = { response: { data: { errors: { email: 'Already taken', city: 'Too long' } } } };

    const applied = applyFieldErrors(error, setError);

    expect(applied).toBe(true);
    expect(setError).toHaveBeenCalledTimes(2);
    expect(setError).toHaveBeenCalledWith('email', { type: 'server', message: 'Already taken' });
  });

  it('returns false when the response has no field errors', () => {
    const setError = vi.fn();
    expect(applyFieldErrors({ response: { data: {} } }, setError)).toBe(false);
    expect(setError).not.toHaveBeenCalled();
  });
});

describe('the shared HTTP client', () => {
  // Axios sends requests through an "adapter". Swapping it for a fake means no real network
  // calls: the fake records the request and returns whatever the test wants.
  const realAdapter = api.defaults.adapter;
  let adapter;

  beforeEach(() => {
    adapter = vi.fn(async (config) => ({ data: { ok: true }, status: 200, headers: {}, config }));
    api.defaults.adapter = adapter;
  });

  afterEach(() => {
    api.defaults.adapter = realAdapter;
    setUnauthorizedHandler(() => {});
  });

  it('adds the stored token as a Bearer header', async () => {
    tokenStore.set('abc.def.ghi');

    await http.get('/auth/me');

    const sent = adapter.mock.calls[0][0];
    expect(sent.baseURL).toBe('/api');
    expect(sent.headers.Authorization).toBe('Bearer abc.def.ghi');
  });

  it('sends no Authorization header when signed out', async () => {
    await http.get('/skills');
    expect(adapter.mock.calls[0][0].headers.Authorization).toBeUndefined();
  });

  it('returns the response body, not the whole response', async () => {
    await expect(http.post('/auth/login', {})).resolves.toEqual({ ok: true });
  });

  it('signs the user out when the API rejects their token', async () => {
    const onUnauthorized = vi.fn();
    setUnauthorizedHandler(onUnauthorized);
    tokenStore.set('expired-token');
    adapter.mockRejectedValueOnce({ response: { status: 401 } });

    await expect(http.get('/auth/me')).rejects.toBeDefined();

    expect(onUnauthorized).toHaveBeenCalledOnce();
  });

  it('ignores a 401 when nobody was signed in (for example a wrong password)', async () => {
    const onUnauthorized = vi.fn();
    setUnauthorizedHandler(onUnauthorized);
    adapter.mockRejectedValueOnce({ response: { status: 401 } });

    await expect(http.post('/auth/login', {})).rejects.toBeDefined();

    expect(onUnauthorized).not.toHaveBeenCalled();
  });
});
