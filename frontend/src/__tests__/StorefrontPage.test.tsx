import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { api } from '../api/client';
import { AuthProvider } from '../context/AuthContext';
import { CartProvider } from '../context/CartContext';
import { StorefrontPage } from '../pages/StorefrontPage';
import type { Product } from '../types';

const sampleProducts: Product[] = [
  {
    id: 5,
    sku: 'SEC-FIDO2-KEY',
    name: 'FIDO2 Security Key',
    description: 'Phishing-resistant hardware MFA.',
    price: 55,
    stockQuantity: 60,
    imageUrl: 'https://example.com/key.png',
    active: true,
    categoryId: 1,
    categoryName: 'Security Tools',
    categorySlug: 'security-tools',
  },
];

describe('StorefrontPage', () => {
  afterEach(() => {
    localStorage.clear();
    vi.restoreAllMocks();
  });

  it('loads categories/products, filters by category/search/price, and opens accessible modal', async () => {
    const user = userEvent.setup();
    vi.spyOn(api, 'listCategories').mockResolvedValue([
      { id: 1, name: 'Security Tools', slug: 'security-tools', description: 'MFA keys' },
    ]);
    const listProductsSpy = vi
      .spyOn(api, 'listProducts')
      .mockResolvedValueOnce(sampleProducts)
      .mockResolvedValueOnce(sampleProducts)
      .mockResolvedValue([]);

    render(
      <MemoryRouter>
        <AuthProvider>
          <CartProvider>
            <StorefrontPage />
          </CartProvider>
        </AuthProvider>
      </MemoryRouter>,
    );

    await waitFor(() => {
      expect(screen.getByText('FIDO2 Security Key')).toBeInTheDocument();
    });

    // Category filter
    await user.click(screen.getByRole('button', { name: 'Security Tools' }));
    expect(listProductsSpy).toHaveBeenCalledWith(
      expect.objectContaining({ category: 'security-tools' }),
    );

    // Open product detail modal via native button trigger
    const triggerButton = screen.getByRole('button', { name: 'FIDO2 Security Key' });
    await user.click(triggerButton);

    const dialog = screen.getByRole('dialog');
    expect(dialog).toBeInTheDocument();
    const closeBtn = screen.getByRole('button', { name: 'Close modal' });
    expect(closeBtn).toHaveFocus();

    // Tab cycles from last button back to close button
    const modalAddBtn = within(dialog).getByRole('button', { name: /^add to cart$/i });
    await user.tab();
    expect(modalAddBtn).toHaveFocus();
    await user.tab();
    expect(closeBtn).toHaveFocus();
    await user.tab({ shift: true });
    expect(modalAddBtn).toHaveFocus();

    // Escape closes modal and restores focus to trigger
    await user.keyboard('{Escape}');
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(triggerButton).toHaveFocus();

    // Backdrop native button also closes modal
    await user.click(triggerButton);
    expect(screen.getByRole('dialog')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Close modal backdrop' }));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();

    // Search + price filters leading to empty state
    await user.type(screen.getByLabelText('Search products'), 'nonexistent');
    await user.type(screen.getByLabelText('Minimum price'), '10');
    await user.type(screen.getByLabelText('Maximum price'), '99');

    await waitFor(() => {
      expect(screen.getByText(/no matching products found/i)).toBeInTheDocument();
    });
  });

  it('redirects guest to /auth and allows signed-in user to add to cart from modal', async () => {
    const user = userEvent.setup();
    vi.spyOn(api, 'listCategories').mockResolvedValue([]);
    vi.spyOn(api, 'listProducts').mockResolvedValue(sampleProducts);

    // Guest click redirects to /auth
    const guestView = render(
      <MemoryRouter initialEntries={['/']}>
        <AuthProvider>
          <CartProvider>
            <Routes>
              <Route path="/" element={<StorefrontPage />} />
              <Route path="/auth" element={<div>Auth Redirect Page</div>} />
            </Routes>
          </CartProvider>
        </AuthProvider>
      </MemoryRouter>,
    );

    await waitFor(() => {
      expect(screen.getByText('FIDO2 Security Key')).toBeInTheDocument();
    });
    await user.click(screen.getByRole('button', { name: /add to cart/i }));
    await waitFor(() => {
      expect(screen.getByText('Auth Redirect Page')).toBeInTheDocument();
    });
    guestView.unmount();

    // Signed-in user adds via modal
    localStorage.setItem('devops_store_token', 'cust-jwt');
    vi.spyOn(api, 'me').mockResolvedValue({
      id: 2,
      email: 'cust@test.local',
      fullName: 'Cust',
      role: 'CUSTOMER',
    });
    vi.spyOn(api, 'getCart').mockResolvedValue({ items: [], totalItems: 0, subtotal: 0 });
    vi.spyOn(api, 'addCartItem').mockResolvedValue({ items: [], totalItems: 1, subtotal: 55 });

    render(
      <MemoryRouter>
        <AuthProvider>
          <CartProvider>
            <StorefrontPage />
          </CartProvider>
        </AuthProvider>
      </MemoryRouter>,
    );

    await waitFor(() => {
      expect(screen.getByText('FIDO2 Security Key')).toBeInTheDocument();
    });
    await user.click(screen.getByRole('button', { name: 'FIDO2 Security Key' }));
    const dialog = screen.getByRole('dialog');
    await user.click(within(dialog).getByRole('button', { name: /^add to cart$/i }));

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Added "FIDO2 Security Key" to your cart.',
    );
  });
});
