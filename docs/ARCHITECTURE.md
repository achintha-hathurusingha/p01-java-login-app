# Architecture — Modern DevOps Store

## Overview

Modern DevOps Store is a containerized 3-tier e-commerce platform built as a **modular monolith** backend (Java 21 + Spring Boot 4) paired with a React + TypeScript SPA frontend, MySQL 8.4 for relational persistence, and Redis 7.4 for product/category read caching.

```mermaid
flowchart LR
    Browser["Browser / Playwright E2E"] --> Nginx["Frontend Container (Nginx + React SPA)"]
    Nginx -->|/api, /actuator, /swagger-ui| Backend["Backend Container (Spring Boot 4 / Java 21)"]
    Backend --> MySQL[("MySQL 8.4 + Flyway Migrations")]
    Backend --> Redis[("Redis 7.4 Cache")]
```

## Repository Structure

```text
.
├── backend/                  # Java 21 + Spring Boot 4 + Maven modular monolith
│   ├── src/main/java/com/devops/store/
│   │   ├── admin/            # AdminController (ROLE_ADMIN inventory & order APIs)
│   │   ├── auth/             # Registration, login, JWT issuance, BCrypt users
│   │   ├── cart/             # Persistent per-user shopping cart
│   │   ├── catalog/          # Categories, products, search/filtering, Redis cache
│   │   ├── common/           # ApiError, domain exceptions, GlobalExceptionHandler
│   │   ├── config/           # SecurityConfig, CacheConfig, OpenApiConfig, DataSeeder
│   │   ├── order/            # Transactional checkout, stock deduction, order tracking
│   │   └── security/         # JwtService, JwtAuthenticationFilter, CustomUserDetailsService
│   ├── src/main/resources/
│   │   ├── application.yml   # 12-factor environment-driven configuration
│   │   └── db/migration/     # Flyway V1 schema + V2 catalog seed data
│   ├── src/test/java/        # Unit (*Test.java) & MySQL Testcontainers (*IT.java)
│   └── Dockerfile            # Multi-stage Maven build -> non-root Temurin 21 JRE
├── frontend/                 # React 19 + TypeScript + Vite + Tailwind CSS 4
│   ├── src/                  # Pages, components, contexts, typed API client, Vitest tests
│   ├── e2e/                  # Playwright end-to-end specs
│   ├── nginx.conf            # SPA fallback + reverse proxy to backend:8080
│   └── Dockerfile            # Multi-stage Node build -> Nginx 1.27 Alpine
├── docs/                     # Architecture & API documentation
├── docker-compose.yml        # Local full-stack environment (MySQL, Redis, Backend, Frontend)
└── .env.example              # Sample environment variables (never commit .env)
```

## Layering & Modular Monolith Design

Each domain module (`auth`, `catalog`, `cart`, `order`, `admin`) follows a strict Controller -> Service -> Repository boundary:

1. **Controllers**: Handle HTTP routing, Bean Validation (`@Valid`), OpenAPI annotations, and HTTP status codes. No business logic or direct repository access.
2. **Services**: Own transactional boundaries (`@Transactional`), authorization checks, stock validation, and Redis cache annotations (`@Cacheable`, `@CacheEvict`).
3. **Repositories**: Spring Data JPA interfaces with parameterized JPQL queries (`ProductRepository.searchActive`) to prevent SQL injection.
4. **Centralized Error Handling**: `GlobalExceptionHandler` maps validation, domain, and security exceptions to a consistent `ApiError` JSON envelope without leaking stack traces.

## Security Design

- **Stateless JWT Authentication**: Signed with HMAC-SHA256 using `JWT_SECRET` (enforced >= 32 bytes at startup).
- **Password Hashing**: `BCryptPasswordEncoder(12)` for all user accounts.
- **Role-Based Access Control (RBAC)**:
  - Public: `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `GET /api/v1/products/**`, `GET /api/v1/categories/**`, `/actuator/health/**`, `/swagger-ui/**`.
  - Authenticated (`CUSTOMER` / `ADMIN`): `/api/v1/auth/me`, `/api/v1/cart/**`, `/api/v1/orders/**`.
  - Administrator (`ROLE_ADMIN` enforced at both `SecurityFilterChain` and `@PreAuthorize`): `/api/v1/admin/**`.
- **Zero Hardcoded Credentials**: Database passwords, JWT secrets, and optional demo user passwords are read strictly from environment variables.
- **Non-Root Containers**: Backend runtime runs as unprivileged `appuser`.

## Caching & Observability

- **Redis Caching**: `categories` and `products` caches use JSON serialization with a 5-minute TTL and automatic eviction on admin catalog mutations and customer checkout.
- **Structured Logging**: Spring Boot ECS JSON console logging (`LOG_FORMAT=ecs`) for easy ingestion into log aggregators.
- **Health Probes**: Spring Boot Actuator exposes `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`, and `/actuator/info`.
