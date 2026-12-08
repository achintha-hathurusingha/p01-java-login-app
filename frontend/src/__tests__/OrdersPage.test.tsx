import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { api } from '../api/client';
import { AuthProvider } from '../context/AuthContext';
import { OrdersPage } from '../pages/OrdersPage';

describe('OrdersPage', () => {
  afterEach(() => {
    localStorage.clear();
    vi.restoreAllMocks();
  });

  it('prompts unauthenticated visitors to sign in', () => {
    render(
      <MemoryRouter>
        <AuthProvider>
          <OrdersPage />
        </AuthProvider>
      </MemoryRouter>,
    );

    expect(screen.getByRole('heading', { name: /sign in to view your orders/i })).toBeInTheDocument();
  });

  it('renders order history, confirmation banner, order tracking, and error states', async () => {
    const user = userEvent.setup();
    localStorage.setItem('devops_store_token', 'cust-jwt');
    vi.spyOn(api, 'me').mockResolvedValue({
      id: 2,
      email: 'cust@test.local',
      fullName: 'Cust',
      role: 'CUSTOMER',
    });
    vi.spyOn(api, 'listMyOrders').mockResolvedValue([
      {
        id: 1,
        orderNumber: 'ORD-11223344',
        customerEmail: 'cust@test.local',
        status: 'SHIPPED',
        totalAmount: 110,
        shippingAddress: '42 Cloud Blvd',
        trackingNumber: 'TRK-556677',
        createdAt: '2026-12-08T10:00:00Z',
        updatedAt: '2026-12-08T10:05:00Z',
        items: [
          {
            productId: 5,
            productName: 'FIDO2 Security Key',
            unitPrice: 55,
            quantity: 2,
            lineTotal: 110,
          },
        ],
      },
    ]);
    vi.spyOn(api, 'trackOrder')
      .mockResolvedValueOnce({
        id: 1,
        orderNumber: 'ORD-11223344',
        customerEmail: 'cust@test.local',
        status: 'SHIPPED',
        totalAmount: 110,
        shippingAddress: '42 Cloud Blvd',
        trackingNumber: 'TRK-556677',
        createdAt: '2026-12-08T10:00:00Z',
        updatedAt: '2026-12-08T10:05:00Z',
        items: [],
      })
      .mockRejectedValueOnce(new Error('Order not found'));

    render(
      <MemoryRouter initialEntries={[{ pathname: '/orders', state: { newOrderNumber: 'ORD-11223344' } }]}>
        <AuthProvider>
          <OrdersPage />
        </AuthProvider>
      </MemoryRouter>,
    );

    expect(await screen.findByRole('status')).toHaveTextContent('ORD-11223344');
    expect(await screen.findByText('FIDO2 Security Key × 2')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /^track$/i }));
    await waitFor(() => {
      expect(screen.getByText('DELIVERED')).toBeInTheDocument();
      expect(screen.getByText('TRK-556677')).toBeInTheDocument();
    });

    const trackInput = screen.getByPlaceholderText(/enter order number/i);
    await user.clear(trackInput);
    await user.type(trackInput, 'ORD-MISSING');
    await user.click(screen.getByRole('button', { name: /^track$/i }));
    expect(await screen.findByText('Order not found')).toBeInTheDocument();
  });

  it('shows empty state when customer has no orders', async () => {
    localStorage.setItem('devops_store_token', 'cust-jwt');
    vi.spyOn(api, 'me').mockResolvedValue({
      id: 2,
      email: 'cust@test.local',
      fullName: 'Cust',
      role: 'CUSTOMER',
    });
    vi.spyOn(api, 'listMyOrders').mockRejectedValue(new Error('Network fail'));

    render(
      <MemoryRouter>
        <AuthProvider>
          <OrdersPage />
        </AuthProvider>
      </MemoryRouter>,
    );

    expect(await screen.findByText(/you have not placed any orders yet/i)).toBeInTheDocument();
  });
});
