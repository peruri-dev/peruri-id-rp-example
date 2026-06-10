# Peruri-ID RP Example — Server

A minimal Go server demonstrating end-to-end OIDC & OAuth 2.0 authentication with Peruri-ID (ISSO).

Everything lives in a single `main.go` file. No database, no Redis — just a self-contained binary with in-memory session storage.

## Features

- **Authorization Code Flow with PKCE** (S256)
- **Client Assertion JWT** (ES512 signed with RP private key)
- **JWE Decryption** of encrypted ID tokens (ECDH-ES-A256KW)
- **Token Revocation** on logout
- **Embedded HTML UI** — no separate frontend needed
- **3 SSO modes**: Identify, Easy Verify, Secure Verify

## Prerequisites

- Go 1.22+
- A running Peruri-ID (ISSO) server to connect to

## Quick Start

```bash
# 1. Copy and configure environment
cp .env.sample .env
# Edit .env with your Peruri-ID credentials

# 2. Run
make run
# or: go run main.go

# 3. Open in browser
open http://localhost:9001
```

## Configuration

All config is loaded from a `.env` file (or environment variables). Copy `.env.sample` and fill in the values:

| Variable | Required | Description |
|----------|----------|-------------|
| `PORT` | No | Server port (default: `9001`) |
| `ISSO_AUTH_URL` | Yes | Peruri-ID authorization endpoint URL |
| `ISSO_AUDIENCE_URL` | Yes | Audience URL for client assertion JWT (typically the token endpoint) |
| `ISSO_REVOKE_URL` | No | Token revocation endpoint URL. Logout will skip revocation if unset |
| `REDIRECT_URI` | Yes | Callback URL registered with Peruri-ID (must match `http://localhost:9001/api/sso/callback`) |
| `RP_CLIENT_ID` | Yes | Your Relying Party client ID |
| `KID` | Yes | Key ID for the signing private key |
| `REF_LINK` | No | Referral link passed to the auth URL |
| `BASE_API_URL` | Yes | Base URL of the Peruri-ID API server (e.g. `http://127.0.0.1:9000`) |
| `SECRET` | No | HMAC secret for session tokens (default: `dev-secret`) |
| `APP_LINK` | No | Where to redirect after callback (default: `http://localhost:$PORT/result`) |
| `ENC_RP_PRIVATE_KEY` | Yes | Base64-encoded PEM private key (ECDSA P-521) for JWE decryption |
| `SIGN_RP_PRIVATE_KEY` | Yes | Base64-encoded PEM private key (ECDSA P-521) for signing client assertion JWTs |

## API Endpoints

### `GET /`

Serves the embedded HTML page with login button.

### `GET /auth?mode={identify|easy|secure}`

Starts the SSO flow. Generates PKCE code verifier/challenge, creates a session, and returns the authorization URL.

**Response:**
```json
{
  "auth_url": "https://sso.example.com/sso/oauth2/auth?client_id=...&code_challenge=...&...",
  "session_id": "0192a1b2-...",
  "state": "a3f2e1...",
  "token": "eyJhbGciOiJIUzUxMiI..."
}
```

### `GET /api/sso/callback?code=...&state=...`

Handles the redirect back from Peruri-ID. Exchanges the authorization code for tokens, decrypts the JWE ID token, extracts user claims, and redirects to the result page.

**Flow:**
1. Looks up session by `state`
2. Creates client assertion JWT (ES512)
3. POSTs to token endpoint with PKCE code verifier
4. Decrypts JWE ID token if encrypted
5. Extracts and stores user claims
6. Redirects to `APP_LINK?state=...`

### `GET /api/sso/result?state=...`

Returns the stored authentication result for a session.

**Response:**
```json
{
  "nik": "3313091701970001",
  "name": "JOHN DOE",
  "email": "john@example.com",
  "phone": "6281234567890",
  "dob": "01/01/1990",
  "peruri_id": "RLLAE17972",
  "aal": 2,
  "access_token": "PRRID.AT~...",
  "refresh_token": "PRRID.RT~...",
  "attributes": null,
  "roles": null
}
```

### `GET /logout?state=...`

Revokes the access token with Peruri-ID (best-effort), clears the session, and redirects to `/`.

## SSO Modes

| Mode | Scope | Description |
|------|-------|-------------|
| `identify` | `act:identify` | Basic identity verification (default) |
| `easy` | `act:easy_verify` | Easy verification flow |
| `secure` | `act:secure_verify` | Secure (higher assurance) verification |

All modes include `openid offline_access nik name dob email phone peruri_id`.

## Architecture

```
Browser → GET /auth (generate PKCE + state)
        → Redirect to Peruri-ID login page
        → GET /api/sso/callback (exchange code → tokens → decrypt)
        → GET /api/sso/result (display claims)
        → GET /logout (revoke + clear session)
```

### Key Components (all in `main.go`)

- **Config** — Env-based configuration with `godotenv`
- **SessionStore** — In-memory `sync.Map` with TTL-based cleanup goroutine
- **PKCE** — `generateState()` and `generateCode()` for S256 PKCE
- **Client Assertion** — `createClientAssertionJWT()` creates ES512 JWT with `kid` header
- **JWE Decryption** — `decryptJWE()` decrypts ECDH-ES-A256KW encrypted tokens
- **Session JWT** — `signSessionToken()` creates HS512 HMAC tokens for session auth

## Building

```bash
make build    # produces ./server binary
make clean    # remove binary
```

## Dependencies

| Package | Purpose |
|---------|---------|
| `github.com/lestrrat-go/jwx/v2` | JWT signing/verification, JWE decryption, JWS |
| `github.com/google/uuid` | UUID generation for session IDs |
| `github.com/joho/godotenv` | Load `.env` file |

All other imports are Go standard library.
