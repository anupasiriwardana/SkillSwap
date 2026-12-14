import { render } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { AuthContext } from '../features/auth/authContext';


function Where() {
  return <p data-testid="location">{useLocation().pathname}</p>;
}

/**
 * Renders `routes` inside a router that starts at `path`, with a fixed auth state instead of
 * the real AuthProvider (which would call the API). Any path the routes do not match shows
 * the "location" text, so a redirect is easy to assert.
 */
export function renderWithAuth(routes, { path = '/', auth = {}, state } = {}) {
  const value = {
    user: null,
    isAuthenticated: false,
    isLoading: false,
    signIn: () => {},
    signOut: () => {},
    refreshUser: () => {},
    ...auth,
  };
  return render(
    <AuthContext.Provider value={value}>
      <MemoryRouter initialEntries={[{ pathname: path, state }]}>
        <Routes>
          {routes}
          <Route path="*" element={<Where />} />
        </Routes>
      </MemoryRouter>
    </AuthContext.Provider>,
  );
}
