# Peruri-ID RP Example (Web)

A server-side rendered web application demonstrating the **OIDC & OAuth 2.0 Relying Party (RP)** flow with **Peruri-ID** SSO. Built with [Astro](https://astro.build/) running on the Node.js adapter.

This is the web counterpart to the Go-based RP example in `../server/`, implementing the same authentication flow using Astro SSR.

## Quick Start

```bash
# 1. Install dependencies
npm install

# 2. Configure environment
cp .env.sample .env
# Edit .env with your Peruri-ID credentials

# 3. Development
npm run dev        # http://localhost:3020

# 4. Production
npm run build
npm run start      # node dist/server/entry.mjs
```

## Architecture

```
web/
├── src/
│   ├── lib/                    # Core OIDC utilities
│   │   ├── config.ts           # Environment configuration loader
│   │   ├── pkce.ts             # PKCE + state generation
│   │   ├── jwt.ts              # Client assertion JWT signing + JWE decryption
│   │   └── store.ts            # In-memory session store with TTL
│   └── pages/
│       ├── index.astro         # Home page (login UI + result display)
│       ├── auth.ts             # API: generate authorization URL
│       ├── logout.ts           # API: revoke token + clear session
│       └── api/sso/
│           ├── callback.ts     # API: exchange code for tokens
│           └── result.ts       # API: return session result as JSON
├── public/
│   └── favicon.svg
├── astro.config.mjs
├── tsconfig.json
└── package.json
```

## OIDC / OAuth 2.0 Flow

The application implements the **Authorization Code flow with PKCE** and **`private_key_jwt`** client authentication:

```
┌──────────┐       ┌──────────┐       ┌──────────────┐
│  Browser  │       │  Web App  │       │  Peruri-ID   │
│          │       │  (Astro)  │       │  (IdP/SSO)   │
└────┬─────┘       └────┬─────┘       └──────┬───────┘
     │                  │                     │
     │ 1. GET /         │                     │
     │ ◄──────────────── │                     │
     │                   │                     │
     │ 2. Click Login    │                     │
     │ 3. GET /auth?mode=identify              │
     │ ──────────────────►                     │
     │    { auth_url, state }                  │
     │ ◄─────────────────                      │
     │                   │                     │
     │ 4. Redirect to auth_url                 │
     │ ─────────────────────────────────────────►
     │                   │                     │
     │ 5. User authenticates at Peruri-ID      │
     │ ◄────────────────────────────────────────
     │    Redirect: /api/sso/callback?code=...&state=...
     │ ──────────────────►                     │
     │                   │                     │
     │                   │ 6. POST /sso/oauth2/token (code + client_assertion JWT)
     │                   │ ────────────────────►
     │                   │    { id_token, access_token, refresh_token }
     │                   │ ◄────────────────────
     │                   │                     │
     │                   │ 7. Decrypt JWE id_token (if encrypted)
     │                   │ 8. Store result in session
     │                   │                     │
     │ 302 Redirect: /result?state=...         │
     │ ◄─────────────────                      │
     │                   │                     │
     │ 9. GET /api/sso/result?state=...        │
     │ ──────────────────►                     │
     │    { sub, name, nik, email, ... }       │
     │ ◄─────────────────                      │
     │                   │                     │
     │ 10. Display claims table + raw JSON     │
     │                   │                     │
```

### Authentication Modes

Three modes are available via the mode selector on the home page:

| Mode | Scope | Description |
|------|-------|-------------|
| **Identify** | `act:identify` | Standard identity verification |
| **Easy Verify** | `act:easy_verify` | Lightweight identity verification |
| **Secure Verify** | `act:secure_verify` | Enhanced security verification |

All modes request the scopes: `openid offline_access {act} nik name dob email phone peruri_id`.

## Routes

| Method | Path | Handler | Purpose |
|--------|------|---------|---------|
| GET | `/` | `index.astro` | Home page with login button and result display |
| GET | `/auth?mode=` | `auth.ts` | Generates state + PKCE, returns authorization URL as JSON |
| GET | `/api/sso/callback?code=&state=` | `callback.ts` | Exchanges authorization code for tokens, decrypts JWE, stores result |
| GET | `/api/sso/result?state=` | `result.ts` | Returns stored authentication result as JSON |
| GET | `/logout?state=` | `logout.ts` | Revokes access token at IdP, clears session, redirects to home |

## Core Modules

### `src/lib/config.ts` — Configuration

Loads all settings from environment variables via `process.env`. Values are cached after first load.

### `src/lib/pkce.ts` — PKCE & State

Generates cryptographically secure values for the OAuth 2.0 PKCE extension:

- **`generateState()`** — SHA-256 hash of 16 random bytes (hex-encoded)
- **`generateCode()`** — Returns `{ verifier, challenge }`:
  - `verifier`: 32 random bytes (hex-encoded)
  - `challenge`: Base64url-encoded SHA-256 hash of the verifier

### `src/lib/jwt.ts` — JWT Operations

Uses the [`jose`](https://github.com/panva/jose) library for all JOSE operations:

- **`createClientAssertionJWT(clientID, audienceURL)`** — Builds and signs a client assertion JWT:
  - Algorithm: **ES512** (ECDSA with P-521 curve)
  - Header: `{ alg: "ES512", kid: "<KID>" }`
  - Claims: `iss`, `sub`, `aud`, `jti`, `iat`, `exp` (60s TTL)
  - Key: ECDSA P-521 private key (base64-encoded PEM from `SIGN_RP_PRIVATE_KEY`)

- **`decryptJWE(encryptedToken)`** — Decrypts a JWE-encrypted token:
  - Algorithm: **ECDH-ES with A256KW** key wrapping
  - Key: ECDSA private key (base64-encoded PEM from `ENC_RP_PRIVATE_KEY`)

### `src/lib/store.ts` — Session Store

In-memory session store using a `Map` with:

- **TTL-based expiration** — Sessions expire after 15 minutes
- **Dual-key indexing** — Sessions are stored by both `sessionID` (UUID) and `state` for lookup during both auth initiation and callback
- **Automatic cleanup** — Expired sessions are purged every 60 seconds

## Environment Variables

| Variable | Required | Default | Description |
|----------|----------|---------|-------------|
| `PORT` | No | `3020` | Server listen port |
| `BASE_API_URL` | Yes | — | Peruri-ID API base URL (e.g. `http://localhost:9000`) |
| `APP_LINK` | No | `http://localhost:{PORT}/result` | Result page URL (for post-callback redirect) |
| `SECRET` | No | `dev-secret` | Application secret key |
| `ISSO_AUTH_URL` | Yes | — | OAuth 2.0 authorization endpoint |
| `ISSO_TOKEN_URL` | Yes | — | OAuth 2.0 token endpoint |
| `ISSO_AUDIENCE_URL` | Yes | — | Audience URL for client assertion JWT |
| `ISSO_REVOKE_URL` | Yes | — | Token revocation endpoint |
| `REDIRECT_URI` | Yes | — | OAuth 2.0 redirect URI (must match IdP config) |
| `RP_CLIENT_ID` | Yes | — | OAuth 2.0 client identifier |
| `KID` | No | — | Key ID for client assertion JWT header |
| `REF_LINK` | No | — | Referral link passed to authorization endpoint |
| `ENC_RP_PRIVATE_KEY` | No | — | Base64-encoded PEM EC private key for JWE decryption |
| `SIGN_RP_PRIVATE_KEY` | Yes | — | Base64-encoded PEM EC private key for JWT signing (P-521) |

## Dependencies

| Package | Purpose |
|---------|---------|
| [`astro`](https://astro.build) | Web framework with SSR support |
| [`@astrojs/node`](https://docs.astro.build/en/guides/integrations-guide/node/) | Node.js server adapter for production |
| [`jose`](https://github.com/panva/jose) | JWT/JWS/JWE signing, verification, encryption, and decryption |
| [`node-forge`](https://github.com/digitalbazaar/forge) | Cryptographic utilities (random bytes, SHA-256, base64 encoding for PKCE) |

## Security Notes

- **PKCE (S256)** is used on every authorization request to prevent authorization code interception
- **Client authentication** uses `private_key_jwt` (RFC 7523) — no client secrets transmitted
- **JWE decryption** of ID tokens uses ECDH-ES key agreement — the IdP encrypts the ID token to the RP's public key
- **State parameter** prevents CSRF by verifying the callback matches the initiated request
- **In-memory sessions** are ephemeral — sessions are lost on server restart and expire after 15 minutes
- For production, consider replacing the in-memory store with a persistent store (Redis, database) if session durability is needed
