import { describe, expect, it } from 'vitest';
import { renderHook } from '@testing-library/react';
import { homePathFor, useAuth } from './authContext';

describe('homePathFor', () => {
  it.each([
    ['nobody', '/login', null],
    ['an admin', '/admin', { role: 'ADMIN' }],
    ['a new member', '/onboarding', { role: 'USER', profileCompleted: false }],
    ['a member with a profile', '/discover', { role: 'USER', profileCompleted: true }],
  ])('sends %s to %s', (_who, path, user) => {
    expect(homePathFor(user)).toBe(path);
  });
});

describe('useAuth', () => {
  it('fails loudly when used outside <AuthProvider>', () => {
    expect(() => renderHook(() => useAuth())).toThrow('useAuth must be used inside <AuthProvider>');
  });
});
