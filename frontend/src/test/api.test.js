import { describe, it, expect, beforeEach, vi } from 'vitest';
import { authAPI, messagesAPI, getAuthToken, setAuthToken, removeAuthToken } from '../services/api';

describe('api service', () => {
  beforeEach(() => {
    localStorage.clear();
    vi.restoreAllMocks();
  });

  it('stores and removes auth tokens in localStorage', () => {
    expect(getAuthToken()).toBeNull();
    setAuthToken('jwt-abc');
    expect(getAuthToken()).toBe('jwt-abc');
    removeAuthToken();
    expect(getAuthToken()).toBeNull();
  });

  it('attaches Bearer token and parses JSON field errors', async () => {
    setAuthToken('jwt-123');
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: false,
      status: 400,
      headers: { get: () => 'application/json' },
      json: async () => ({
        message: 'Validation failed',
        fieldErrors: { content: 'Message content must not exceed 1000 characters' },
      }),
    });

    await expect(
      messagesAPI.sendMessage({ recipientEmail: 'bob@example.com', content: 'hi' })
    ).rejects.toThrow('Message content must not exceed 1000 characters');

    expect(fetchSpy).toHaveBeenCalledWith(
      '/api/messages/send',
      expect.objectContaining({
        method: 'POST',
        headers: expect.objectContaining({
          Authorization: 'Bearer jwt-123',
          'Content-Type': 'application/json',
        }),
      })
    );
  });

  it('persists token returned from authAPI.login', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce({
      ok: true,
      status: 200,
      headers: { get: () => 'application/json' },
      json: async () => ({ token: 'new-token', user: { id: 1, email: 'alice@example.com' } }),
    });

    const data = await authAPI.login({ email: 'alice@example.com', password: 'password123' });
    expect(data.token).toBe('new-token');
    expect(getAuthToken()).toBe('new-token');
  });
});
