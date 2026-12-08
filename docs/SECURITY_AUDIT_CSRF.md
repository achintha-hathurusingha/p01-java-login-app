# Security Audit — CSRF Protection Assessment (`java:S4502`)

- **Rule**: `java:S4502` (*"Make sure disabling Spring Security's CSRF protection is safe here."*, CWE-352)
- **Component**: `backend/src/main/java/com/devops/store/config/SecurityConfig.java`
- **Status**: Audited and verified safe under strict stateless Bearer-JWT controls (not auto-suppressed in source code or SonarQube).

## 1. Threat Model & Why SonarQube Flagged `java:S4502`

Cross-Site Request Forgery (CSRF, CWE-352) allows a third-party origin to forge state-changing HTTP requests (`POST`, `PUT`, `PATCH`, `DELETE`) from a victim's browser **only when the browser automatically attaches ambient credentials** (such as session cookies `JSESSIONID`, authentication cookies, or cached HTTP Basic credentials) to cross-site requests.

SonarQube flags any call to `.csrf(...disable)` so engineers explicitly verify whether ambient browser authentication exists.

## 2. Supporting Code Evidence

1. **No Server-Side Sessions or Session Cookies**:
   - `SecurityConfig.securityFilterChain(...)` configures `SessionCreationPolicy.STATELESS`, ensuring Spring Security never creates an `HttpSession` or issues a `JSESSIONID` cookie.
2. **No Browser-Managed Auth Mechanisms**:
   - `SecurityConfig.securityFilterChain(...)` explicitly disables `.httpBasic(AbstractHttpConfigurer::disable)`, `.formLogin(AbstractHttpConfigurer::disable)`, and `.logout(AbstractHttpConfigurer::disable)`.
3. **Explicit Bearer Token Authentication Only**:
   - `JwtAuthenticationFilter.doFilterInternal(...)` reads authentication strictly from the `Authorization: Bearer <token>` request header (`HttpHeaders.AUTHORIZATION`).
   - `frontend/src/api/client.ts` (`request(...)`) injects `Authorization: Bearer ${token}` explicitly in JavaScript `fetch` calls and does not use `credentials: 'include'` or cookies.
4. **Hardened CORS Policy**:
   - `SecurityConfig.corsConfigurationSource()` sets `config.setAllowCredentials(false)`, restricts allowed headers to `Authorization` and `Content-Type`, and rejects empty or wildcard (`*`) origin lists at startup (`IllegalStateException`).

## 3. Regression Test Coverage

Verified automatically in `SecurityConfigTest` and `StoreFlowIT.securityControlsEnforceStatelessBearerAuthAndStrictCors`:
- Unauthenticated protected requests fail (`401`/`403`) with no `Set-Cookie` header and no `HttpSession` created.
- `Authorization: Basic ...` headers are rejected.
- Forged `Cookie: JSESSIONID=...` headers are rejected.
- CORS preflight requests from configured origins return `Access-Control-Allow-Origin` **without** `Access-Control-Allow-Credentials`.
- CORS preflight requests from untrusted origins (`https://evil.example.com`) are rejected (`403 Forbidden`).

## 4. Residual Risk & Governance Decision

- **Tradeoff (JWT in `localStorage` vs `HttpOnly` cookie)**: Because tokens are stored client-side and sent in `Authorization` headers, CSRF is mitigated by design, while XSS protection remains critical (React JSX auto-escaping, strict input validation, and Content-Type enforcement). If the platform ever migrates to cookie-based JWT transport, CSRF protection **must** be re-enabled via `CookieCsrfTokenRepository`.
- **SonarQube Governance**: No `@SuppressWarnings` or `// NOSONAR` bypass was added to source code. After reviewing the code evidence and passing regression tests, an authorized reviewer can mark `java:S4502` as **Accepted** in the SonarQube UI with a link to this audit document.
