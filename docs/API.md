# REST API Reference — Modern DevOps Store

Interactive OpenAPI / Swagger UI is available when the backend is running:
- **Swagger UI**: `http://localhost:8080/swagger-ui.html` (or `http://localhost:3000/swagger-ui/index.html` via Docker Compose)
- **OpenAPI JSON**: `http://localhost:8080/v3/api-docs`

All protected endpoints require an `Authorization: Bearer <jwt>` header.

## Authentication (`/api/v1/auth`)

| Method | Endpoint | Auth | Description |
| --- | --- | --- | --- |
| `POST` | `/api/v1/auth/register` | Public | Register a new `CUSTOMER` account and return JWT + profile (`201 Created`). |
| `POST` | `/api/v1/auth/login` | Public | Authenticate with email/password and return JWT + profile (`200 OK`). |
| `GET` | `/api/v1/auth/me` | Bearer | Return the currently authenticated user's profile (`200 OK`). |

## Product Catalogue (`/api/v1`)

| Method | Endpoint | Auth | Description |
| --- | --- | --- | --- |
| `GET` | `/api/v1/categories` | Public | List all categories sorted by name (Redis cached). |
| `GET` | `/api/v1/products` | Public | Search/filter active products (`category`, `q`, `minPrice`, `maxPrice`). |
| `GET` | `/api/v1/products/{id}` | Public | Fetch single product details by ID (Redis cached). |

## Shopping Cart (`/api/v1/cart`)

| Method | Endpoint | Auth | Description |
| --- | --- | --- | --- |
| `GET` | `/api/v1/cart` | Bearer | Retrieve current user's cart items, total count, and subtotal. |
| `POST` | `/api/v1/cart/items` | Bearer | Add product `{ productId, quantity }` (validates active status & stock). |
| `PATCH` | `/api/v1/cart/items/{itemId}` | Bearer | Update item quantity `{ quantity }` (validates ownership & stock). |
| `DELETE` | `/api/v1/cart/items/{itemId}` | Bearer | Remove a single item from the cart. |
| `DELETE` | `/api/v1/cart` | Bearer | Clear all items from the cart (`204 No Content`). |

## Orders & Tracking (`/api/v1/orders`)

| Method | Endpoint | Auth | Description |
| --- | --- | --- | --- |
| `POST` | `/api/v1/orders/checkout` | Bearer | Convert cart into a `PAID` order, deduct stock transactionally, clear cart (`201 Created`). |
| `GET` | `/api/v1/orders` | Bearer | List authenticated user's order history (newest first). |
| `GET` | `/api/v1/orders/track/{orderNumber}` | Bearer | Track an order by `orderNumber` (accessible to owner or `ADMIN`). |

## Admin Operations (`/api/v1/admin`)

Requires `ROLE_ADMIN`. Non-admin tokens receive `403 Forbidden`.

| Method | Endpoint | Auth | Description |
| --- | --- | --- | --- |
| `GET` | `/api/v1/admin/products` | Admin | List all products including inactive items. |
| `POST` | `/api/v1/admin/products` | Admin | Create a new product and evict product cache (`201 Created`). |
| `PUT` | `/api/v1/admin/products/{id}` | Admin | Update product metadata, price, category, or active flag. |
| `PATCH` | `/api/v1/admin/products/{id}/stock` | Admin | Update inventory quantity `{ stockQuantity }`. |
| `GET` | `/api/v1/admin/orders` | Admin | List all customer orders across the store. |
| `PATCH` | `/api/v1/admin/orders/{id}/status` | Admin | Update order status (`PLACED`, `PAID`, `PROCESSING`, `SHIPPED`, `DELIVERED`, `CANCELLED`) and optional `trackingNumber`. |

## Observability (`/actuator`)

| Method | Endpoint | Auth | Description |
| --- | --- | --- | --- |
| `GET` | `/actuator/health` | Public | Application health summary (`UP` / `DOWN`). |
| `GET` | `/actuator/health/liveness` | Public | Container liveness probe. |
| `GET` | `/actuator/health/readiness` | Public | Container readiness probe. |
| `GET` | `/actuator/info` | Public | Application metadata. |

## Standard Error Response

```json
{
  "timestamp": "2026-12-07T15:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/v1/auth/register",
  "fieldErrors": {
    "email": "Invalid email format"
  }
}
```
