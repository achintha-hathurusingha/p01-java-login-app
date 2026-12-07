import type {
  ApiErrorBody,
  AuthResponse,
  CartResponse,
  Category,
  Order,
  OrderStatus,
  Product,
  ProductUpsertPayload,
  UserProfile,
} from '../types';

const API_BASE = (import.meta.env.VITE_API_BASE_URL as string | undefined) ?? '';

export class ApiError extends Error {
  status: number;
  fieldErrors?: Record<string, string>;

  constructor(status: number, message: string, fieldErrors?: Record<string, string>) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

async function request<T>(path: string, options: RequestInit = {}, token?: string | null): Promise<T> {
  const headers = new Headers(options.headers);
  if (options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  const response = await fetch(`${API_BASE}${path}`, { ...options, headers });

  if (!response.ok) {
    let body: Partial<ApiErrorBody> = {};
    try {
      body = (await response.json()) as Partial<ApiErrorBody>;
    } catch {
      // non-JSON error
    }
    throw new ApiError(
      response.status,
      body.message || `Request failed with status ${response.status}`,
      body.fieldErrors,
    );
  }

  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

export const api = {
  // Auth
  register: (payload: { fullName: string; email: string; password: string }) =>
    request<AuthResponse>('/api/v1/auth/register', { method: 'POST', body: JSON.stringify(payload) }),
  login: (payload: { email: string; password: string }) =>
    request<AuthResponse>('/api/v1/auth/login', { method: 'POST', body: JSON.stringify(payload) }),
  me: (token: string) => request<UserProfile>('/api/v1/auth/me', {}, token),

  // Catalog
  listCategories: () => request<Category[]>('/api/v1/categories'),
  listProducts: (params?: { category?: string; q?: string; minPrice?: string; maxPrice?: string }) => {
    const qs = new URLSearchParams();
    if (params?.category) qs.set('category', params.category);
    if (params?.q) qs.set('q', params.q);
    if (params?.minPrice) qs.set('minPrice', params.minPrice);
    if (params?.maxPrice) qs.set('maxPrice', params.maxPrice);
    const suffix = qs.toString() ? `?${qs.toString()}` : '';
    return request<Product[]>(`/api/v1/products${suffix}`);
  },
  getProduct: (id: number) => request<Product>(`/api/v1/products/${id}`),

  // Cart
  getCart: (token: string) => request<CartResponse>('/api/v1/cart', {}, token),
  addCartItem: (token: string, productId: number, quantity: number) =>
    request<CartResponse>(
      '/api/v1/cart/items',
      { method: 'POST', body: JSON.stringify({ productId, quantity }) },
      token,
    ),
  updateCartItem: (token: string, itemId: number, quantity: number) =>
    request<CartResponse>(
      `/api/v1/cart/items/${itemId}`,
      { method: 'PATCH', body: JSON.stringify({ quantity }) },
      token,
    ),
  removeCartItem: (token: string, itemId: number) =>
    request<CartResponse>(`/api/v1/cart/items/${itemId}`, { method: 'DELETE' }, token),
  clearCart: (token: string) => request<void>('/api/v1/cart', { method: 'DELETE' }, token),

  // Orders
  checkout: (token: string, shippingAddress: string) =>
    request<Order>(
      '/api/v1/orders/checkout',
      { method: 'POST', body: JSON.stringify({ shippingAddress }) },
      token,
    ),
  listMyOrders: (token: string) => request<Order[]>('/api/v1/orders', {}, token),
  trackOrder: (token: string, orderNumber: string) =>
    request<Order>(`/api/v1/orders/track/${encodeURIComponent(orderNumber)}`, {}, token),

  // Admin
  adminListProducts: (token: string) => request<Product[]>('/api/v1/admin/products', {}, token),
  adminCreateProduct: (token: string, payload: ProductUpsertPayload) =>
    request<Product>(
      '/api/v1/admin/products',
      { method: 'POST', body: JSON.stringify(payload) },
      token,
    ),
  adminUpdateProduct: (token: string, id: number, payload: ProductUpsertPayload) =>
    request<Product>(
      `/api/v1/admin/products/${id}`,
      { method: 'PUT', body: JSON.stringify(payload) },
      token,
    ),
  adminUpdateStock: (token: string, id: number, stockQuantity: number) =>
    request<Product>(
      `/api/v1/admin/products/${id}/stock`,
      { method: 'PATCH', body: JSON.stringify({ stockQuantity }) },
      token,
    ),
  adminListOrders: (token: string) => request<Order[]>('/api/v1/admin/orders', {}, token),
  adminUpdateOrderStatus: (token: string, id: number, status: OrderStatus, trackingNumber?: string) =>
    request<Order>(
      `/api/v1/admin/orders/${id}/status`,
      { method: 'PATCH', body: JSON.stringify({ status, trackingNumber: trackingNumber || null }) },
      token,
    ),
};
