import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { api } from '../api/client';
import { AuthProvider } from '../context/AuthContext';
import { AdminDashboardPage } from '../pages/AdminDashboardPage';
import type { Order, Product } from '../types';

const initialProduct: Product = {
  id: 1,
  sku: 'HW-K8S-NODE',
  name: 'Mini K8s Node',
  description: 'Compact x86_64 node',
  price: 499,
  stockQuantity: 10,
  imageUrl: null,
  active: true,
  categoryId: 1,
  categoryName: 'Cloud Hardware',
  categorySlug: 'cloud-hardware',
};

const initialOrder: Order = {
  id: 100,
  orderNumber: 'ORD-99887766',
  customerEmail: 'cust@devopsstore.local',
  status: 'PAID',
  totalAmount: 499,
  shippingAddress: '42 Cloud Blvd',
  trackingNumber: 'TRK-1122',
  createdAt: '2026-12-08T10:00:00Z',
  updatedAt: '2026-12-08T10:00:00Z',
  items: [],
};

describe('AdminDashboardPage', () => {
  afterEach(() => {
    localStorage.clear();
    vi.restoreAllMocks();
  });

  it('blocks non-admin access', () => {
    render(
      <MemoryRouter>
        <AuthProvider>
          <AdminDashboardPage />
        </AuthProvider>
      </MemoryRouter>,
    );

    expect(screen.getByRole('heading', { name: /administrator access required/i })).toBeInTheDocument();
  });

  it('manages product creation, stock, active toggle, and order fulfillment', async () => {
    const user = userEvent.setup();
    localStorage.setItem('devops_store_token', 'admin-jwt');
    vi.spyOn(api, 'me').mockResolvedValue({
      id: 1,
      email: 'admin@devopsstore.local',
      fullName: 'Store Admin',
      role: 'ADMIN',
    });
    vi.spyOn(api, 'adminListProducts').mockResolvedValue([initialProduct]);
    vi.spyOn(api, 'listCategories').mockResolvedValue([
      { id: 1, name: 'Cloud Hardware', slug: 'cloud-hardware', description: 'Nodes' },
    ]);
    vi.spyOn(api, 'adminListOrders').mockResolvedValue([initialOrder]);
    const createSpy = vi.spyOn(api, 'adminCreateProduct').mockResolvedValue({
      ...initialProduct,
      id: 2,
      sku: 'HW-RPI5-8G',
      name: 'Raspberry Pi 5',
    });
    vi.spyOn(api, 'adminUpdateStock').mockResolvedValue({
      ...initialProduct,
      stockQuantity: 15,
    });
    vi.spyOn(api, 'adminUpdateProduct').mockResolvedValue({
      ...initialProduct,
      active: false,
    });
    vi.spyOn(api, 'adminUpdateOrderStatus').mockResolvedValue({
      ...initialOrder,
      status: 'SHIPPED',
    });

    render(
      <MemoryRouter>
        <AuthProvider>
          <AdminDashboardPage />
        </AuthProvider>
      </MemoryRouter>,
    );

    await waitFor(() => {
      expect(screen.getByText('Mini K8s Node')).toBeInTheDocument();
    });
    expect(screen.getByText('$499.00', { selector: 'p' })).toBeInTheDocument();

    // Create product
    await user.type(screen.getByPlaceholderText(/sku/i), 'HW-RPI5-8G');
    await user.type(screen.getByPlaceholderText(/product name/i), 'Raspberry Pi 5');
    await user.type(screen.getByPlaceholderText(/short product description/i), 'ARM64 edge board');
    await user.click(screen.getByRole('button', { name: /create product/i }));
    await waitFor(() => {
      expect(createSpy).toHaveBeenCalled();
      expect(screen.getByRole('status')).toHaveTextContent('Product created and cache refreshed.');
    });

    // Adjust stock +5
    await user.click(screen.getByRole('button', { name: '+5' }));
    expect(await screen.findByRole('status')).toHaveTextContent('Updated stock for HW-K8S-NODE to 15.');

    // Toggle product active status
    await user.click(screen.getByRole('button', { name: /toggle active status for hw-k8s-node/i }));
    expect(await screen.findByRole('status')).toHaveTextContent('Product HW-K8S-NODE marked inactive.');

    // Update order status
    await user.selectOptions(
      screen.getByLabelText('Order status for ORD-99887766'),
      'SHIPPED',
    );
    expect(await screen.findByRole('status')).toHaveTextContent('Order ORD-99887766 marked as SHIPPED.');
  });

  it('displays error banner when admin data fails to load', async () => {
    localStorage.setItem('devops_store_token', 'admin-jwt');
    vi.spyOn(api, 'me').mockResolvedValue({
      id: 1,
      email: 'admin@devopsstore.local',
      fullName: 'Store Admin',
      role: 'ADMIN',
    });
    vi.spyOn(api, 'adminListProducts').mockRejectedValue(new Error('Forbidden'));
    vi.spyOn(api, 'listCategories').mockResolvedValue([]);
    vi.spyOn(api, 'adminListOrders').mockResolvedValue([]);

    render(
      <MemoryRouter>
        <AuthProvider>
          <AdminDashboardPage />
        </AuthProvider>
      </MemoryRouter>,
    );

    expect(await screen.findByRole('alert')).toHaveTextContent('Forbidden');
  });
});
