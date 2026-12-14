import { beforeEach, describe, expect, it, vi } from 'vitest';
import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route } from 'react-router-dom';
import LoginPage from './LoginPage';
import { authApi } from './authApi';
import { renderWithAuth } from '../../test/renderWithAuth';

// Replace the real authApi module with fakes, so the page never makes an HTTP call
vi.mock('./authApi', () => ({ authApi: { login: vi.fn() } }));

describe('LoginPage', () => {
  let signIn;
  let user;

  beforeEach(() => {
    vi.mocked(authApi.login).mockReset();
    signIn = vi.fn();
    user = userEvent.setup(); // types and clicks the way a real person does
    renderWithAuth(<Route path="/login" element={<LoginPage />} />, { path: '/login', auth: { signIn } });
  });

  const fillIn = async (email, password) => {
    if (email) await user.type(screen.getByLabelText('Email'), email);
    if (password) await user.type(screen.getByLabelText('Password'), password);
    await user.click(screen.getByRole('button', { name: 'Log in' }));
  };

  it('asks for both fields and does not call the API when they are empty', async () => {
    await fillIn();

    expect(await screen.findByText('Email is required')).toBeInTheDocument();
    expect(screen.getByText('Password is required')).toBeInTheDocument();
    expect(authApi.login).not.toHaveBeenCalled();
  });

  it('rejects an email that is not an email', async () => {
    await fillIn('ann.example.com', 'secret123');

    expect(await screen.findByText('Enter a valid email')).toBeInTheDocument();
    expect(screen.getByLabelText('Email')).toHaveAttribute('aria-invalid', 'true');
    expect(authApi.login).not.toHaveBeenCalled();
  });

  it('logs in and stores the session', async () => {
    const session = { token: 'jwt', user: { id: 1 } };
    vi.mocked(authApi.login).mockResolvedValue(session);

    await fillIn('ann@example.com', 'secret123');

    await vi.waitFor(() => expect(signIn).toHaveBeenCalledWith(session));
    expect(authApi.login).toHaveBeenCalledWith({ email: 'ann@example.com', password: 'secret123' });
  });

  it('shows the API error when the login is refused', async () => {
    vi.mocked(authApi.login).mockRejectedValue({
      response: { status: 401, data: { detail: 'Email or password is incorrect' } },
    });

    await fillIn('ann@example.com', 'wrong-password');

    expect(await screen.findByRole('alert')).toHaveTextContent('Email or password is incorrect');
    expect(signIn).not.toHaveBeenCalled();
  });

  it('can reveal the password', async () => {
    const password = screen.getByLabelText('Password');
    expect(password).toHaveAttribute('type', 'password');

    await user.click(screen.getByRole('button', { name: 'Show password' }));

    expect(password).toHaveAttribute('type', 'text');
  });
});
