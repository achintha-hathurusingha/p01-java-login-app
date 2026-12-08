import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { api } from '../api/client';
import { AuthProvider } from '../context/AuthContext';
import { CartProvider } from '../context/CartContext';
import { StorefrontPage } from '../pages/StorefrontPage';

describe('StorefrontPage', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('loads and displays categories and products from the API', async () => {
    vi.spyOn(api, 'listCategories').mockResolvedValue([
      { id: 1, name: 'Security Tools', slug: 'security-tools', description: 'MFA keys' },
    ]);
    vi.spyOn(api, 'listProducts').mockResolvedValue([
      {
        id: 5,
        sku: 'SEC-FIDO2-KEY',
        name: 'FIDO2 Security Key',
        description: 'Phishing-resistant hardware MFA.',
        price: 55,
        stockQuantity: 60,
        imageUrl: null,
        active: true,
        categoryId: 1,
        categoryName: 'Security Tools',
        categorySlug: 'security-tools',
      },
    ]);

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
    expect(screen.getByRole('button', { name: 'Security Tools' })).toBeInTheDocument();
  });
});
