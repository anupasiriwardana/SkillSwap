import { describe, expect, it } from 'vitest';
import { screen } from '@testing-library/react';
import { Route } from 'react-router-dom';
import { GuestOnly, RequireAdmin, RequireAuth, RequireMember } from './guards';
import { renderWithAuth } from '../test/renderWithAuth';

const member = { role: 'USER', profileCompleted: true };
const newMember = { role: 'USER', profileCompleted: false };
const admin = { role: 'ADMIN', profileCompleted: false };

const signedIn = (user) => ({ user, isAuthenticated: true });
const location = () => screen.getByTestId('location').textContent;

describe('RequireAuth', () => {
  const routes = (
    <Route element={<RequireAuth />}>
      <Route path="/requests" element={<h1>Requests</h1>} />
    </Route>
  );

  it('shows the page to a signed-in user', () => {
    renderWithAuth(routes, { path: '/requests', auth: signedIn(member) });
    expect(screen.getByRole('heading', { name: 'Requests' })).toBeInTheDocument();
  });

  it('sends a visitor to the login page', () => {
    renderWithAuth(routes, { path: '/requests' });
    expect(location()).toBe('/login');
  });

  it('shows a spinner while the session is still loading', () => {
    renderWithAuth(routes, { path: '/requests', auth: { isLoading: true } });
    expect(screen.getByRole('status')).toBeInTheDocument();
    expect(screen.queryByRole('heading')).not.toBeInTheDocument();
  });
});

describe('RequireMember', () => {
  const routes = (
    <Route element={<RequireMember />}>
      <Route path="/discover" element={<h1>Discover</h1>} />
    </Route>
  );

  it('lets a member with a profile in', () => {
    renderWithAuth(routes, { path: '/discover', auth: signedIn(member) });
    expect(screen.getByRole('heading', { name: 'Discover' })).toBeInTheDocument();
  });

  it('sends a new member to onboarding first', () => {
    renderWithAuth(routes, { path: '/discover', auth: signedIn(newMember) });
    expect(location()).toBe('/onboarding');
  });

  it('sends an admin to the admin area', () => {
    renderWithAuth(routes, { path: '/discover', auth: signedIn(admin) });
    expect(location()).toBe('/admin');
  });
});

describe('RequireAdmin', () => {
  const routes = (
    <Route element={<RequireAdmin />}>
      <Route path="/admin" element={<h1>Admin</h1>} />
    </Route>
  );

  it('keeps members out of the admin area', () => {
    renderWithAuth(routes, { path: '/admin', auth: signedIn(member) });
    expect(location()).toBe('/discover');
  });

  it('lets admins in', () => {
    renderWithAuth(routes, { path: '/admin', auth: signedIn(admin) });
    expect(screen.getByRole('heading', { name: 'Admin' })).toBeInTheDocument();
  });
});

describe('GuestOnly', () => {
  const routes = (
    <Route element={<GuestOnly />}>
      <Route path="/login" element={<h1>Log in</h1>} />
    </Route>
  );

  it('shows the login page to visitors', () => {
    renderWithAuth(routes, { path: '/login' });
    expect(screen.getByRole('heading', { name: 'Log in' })).toBeInTheDocument();
  });

  it('sends a signed-in user back to the page they were heading for', () => {
    renderWithAuth(routes, {
      path: '/login',
      auth: signedIn(member),
      state: { from: { pathname: '/requests' } },
    });
    expect(location()).toBe('/requests');
  });

  it('otherwise sends them to their home page', () => {
    renderWithAuth(routes, { path: '/login', auth: signedIn(newMember) });
    expect(location()).toBe('/onboarding');
  });
});
