import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError, api } from '../api/client';

function mockFetch(status: number, body: unknown, ok = status >= 200 && status < 300) {
  return vi.spyOn(globalThis, 'fetch').mockResolvedValue({
    ok,
    status,
    json: async () => {
      if (body instanceof Error) throw body;
      return body;
    },
  } as Response);
}

describe('api client', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('sends auth, catalog, cart, order, and admin requests with Bearer token', async () => {
    const fetchSpy = mockFetch(200, {});

    await api.register({ fullName: 'Ada', email: 'ada@test.local', password: 'Password123!' });
    await api.login({ email: 'ada@test.local', password: 'Password123!' });
    await api.me('tok-1');
    await api.listCategories();
    await api.listProducts();
    await api.listProducts({ category: 'cloud-hardware', q: 'node', minPrice: '10', maxPrice: '500' });
    await api.getProduct(1);
    await api.getCart('tok-1');
    await api.addCartItem('tok-1', 1, 2);
    await api.updateCartItem('tok-1', 9, 3);
    await api.removeCartItem('tok-1', 9);
    await api.checkout('tok-1', '123 Cloud Lane');
    await api.listMyOrders('tok-1');
    await api.trackOrder('tok-1', 'ORD-123');
    await api.adminListProducts('tok-1');
    await api.adminCreateProduct('tok-1', {
      sku: 'HW-1',
      name: 'Node',
      description: 'Desc',
      price: 100,
      stockQuantity: 5,
      imageUrl: '',
      active: true,
      categoryId: 1,
    });
    await api.adminUpdateProduct('tok-1', 1, {
      sku: 'HW-1',
      name: 'Node 2',
      description: 'Desc',
      price: 120,
      stockQuantity: 8,
      imageUrl: '',
      active: false,
      categoryId: 1,
    });
    await api.adminUpdateStock('tok-1', 1, 20);
    await api.adminListOrders('tok-1');
    await api.adminUpdateOrderStatus('tok-1', 7, 'SHIPPED', 'TRK-99');
    await api.adminUpdateOrderStatus('tok-1', 7, 'DELIVERED');

    expect(fetchSpy).toHaveBeenCalledTimes(21);
    const [, meInit] = fetchSpy.mock.calls[2];
    expect((meInit?.headers as Headers).get('Authorization')).toBe('Bearer tok-1');
    expect(fetchSpy.mock.calls[5][0]).toBe(
      '/api/v1/products?category=cloud-hardware&q=node&minPrice=10&maxPrice=500',
    );
    expect(fetchSpy.mock.calls[13][0]).toBe('/api/v1/orders/track/ORD-123');
  });

  it('returns undefined on 204 No Content (clearCart)', async () => {
    mockFetch(204, null, true);
    const res = await api.clearCart('tok-1');
    expect(res).toBeUndefined();
  });

  it('throws ApiError with fieldErrors for JSON error responses and fallback for non-JSON', async () => {
    mockFetch(400, { message: 'Validation failed', fieldErrors: { email: 'Invalid email' } }, false);
    await expect(api.login({ email: 'bad', password: 'x' })).rejects.toMatchObject({
      name: 'ApiError',
      status: 400,
      message: 'Validation failed',
      fieldErrors: { email: 'Invalid email' },
    });

    mockFetch(502, new SyntaxError('Unexpected token'), false);
    await expect(api.listCategories()).rejects.toThrowError(
      new ApiError(502, 'Request failed with status 502'),
    );
  });
});
