import { describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { ConnectionAction } from './ConnectionAction';

const renderAction = (props) =>
  render(
    <MemoryRouter>
      <ConnectionAction {...props} />
    </MemoryRouter>,
  );

describe('ConnectionAction', () => {
  it('offers a swap request to someone you have no history with', async () => {
    const onRequest = vi.fn();
    renderAction({ connection: { status: 'NONE' }, onRequest });

    await userEvent.click(screen.getByRole('button', { name: 'Request swap' }));

    expect(onRequest).toHaveBeenCalledOnce();
  });

  it('shows a waiting badge once you have sent a request', () => {
    renderAction({ connection: { status: 'REQUEST_SENT' } });
    expect(screen.getByText('Request sent')).toBeInTheDocument();
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });

  it('links to the requests page when they asked you first', () => {
    renderAction({ connection: { status: 'REQUEST_RECEIVED' } });
    expect(screen.getByRole('link', { name: 'Respond to request' })).toHaveAttribute('href', '/requests');
  });

  it('shows a badge when you are already connected', () => {
    renderAction({ connection: { status: 'CONNECTED' } });
    expect(screen.getByText('Connected')).toBeInTheDocument();
  });

  it('shows nothing when you cannot send a request yet', () => {
    const { container } = renderAction({ connection: { status: 'NONE' }, canRequest: false });
    expect(container).toBeEmptyDOMElement();
  });
});
