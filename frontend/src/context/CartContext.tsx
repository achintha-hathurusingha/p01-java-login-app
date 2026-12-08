import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { api } from '../api/client';
import type { CartResponse } from '../types';
import { useAuth } from './AuthContext';

interface CartContextValue {
  cart: CartResponse;
  refreshCart: () => Promise<void>;
  addToCart: (productId: number, quantity?: number) => Promise<void>;
  updateQuantity: (itemId: number, quantity: number) => Promise<void>;
  removeItem: (itemId: number) => Promise<void>;
  clearCart: () => Promise<void>;
}

const EMPTY_CART: CartResponse = { items: [], totalItems: 0, subtotal: 0 };
const CartContext = createContext<CartContextValue | null>(null);

export function CartProvider({ children }: { children: ReactNode }) {
  const { token } = useAuth();
  const [cart, setCart] = useState<CartResponse>(EMPTY_CART);

  const refreshCart = useCallback(async () => {
    if (!token) {
      setCart(EMPTY_CART);
      return;
    }
    const data = await api.getCart(token);
    setCart(data);
  }, [token]);

  useEffect(() => {
    void refreshCart().catch(() => setCart(EMPTY_CART));
  }, [refreshCart]);

  const addToCart = useCallback(
    async (productId: number, quantity = 1) => {
      if (!token) throw new Error('Please sign in to add items to your cart.');
      const updated = await api.addCartItem(token, productId, quantity);
      setCart(updated);
    },
    [token],
  );

  const updateQuantity = useCallback(
    async (itemId: number, quantity: number) => {
      if (!token) return;
      const updated = await api.updateCartItem(token, itemId, quantity);
      setCart(updated);
    },
    [token],
  );

  const removeItem = useCallback(
    async (itemId: number) => {
      if (!token) return;
      const updated = await api.removeCartItem(token, itemId);
      setCart(updated);
    },
    [token],
  );

  const clearCart = useCallback(async () => {
    if (!token) return;
    await api.clearCart(token);
    setCart(EMPTY_CART);
  }, [token]);

  return (
    <CartContext.Provider value={{ cart, refreshCart, addToCart, updateQuantity, removeItem, clearCart }}>
      {children}
    </CartContext.Provider>
  );
}

export function useCart(): CartContextValue {
  const ctx = useContext(CartContext);
  if (!ctx) throw new Error('useCart must be used within CartProvider');
  return ctx;
}
