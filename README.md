# Peruri ID RP Example

Relying Party (RP) example application for Peruri ID SSO integration. Demonstrates OAuth2 authorization code flow with JWT client assertion, ID token decryption (JWE), and session management.

## Architecture

- **`server/`** — Go backend serving the SSO callback and result page
- **`web/`** — Astro (SSR) frontend serving the login page and API routes
- **`ios/`** — iOS (Swift) native client demo using Peruri ID SDK for SSO integration

All three implement the full SSO flow independently. The iOS client communicates directly with the ISSO services (configured via `Configs.xcconfig`), not the local Go server.

## Prerequisites

- Go 1.26+
- Node.js 22+
- Xcode 16+ (iOS client only)
- CocoaPods (iOS client only)
- A running Peruri ID / SSO server

## Quick Start

### 1. Configure environment

Copy the sample env files and fill in your credentials:

```bash
cp server/.env.sample server/.env
cp web/.env.sample web/.env
```

Edit both `.env` files and set:

| Variable | Description |
|---|---|
| `SECRET` | Shared secret for session token signing |
| `RP_CLIENT_ID` | OAuth2 client ID registered with the IdP |
| `KID` | Key ID for the RP signing key pair |
| `ENC_RP_PRIVATE_KEY` | Base64-encoded PEM private key for ID token decryption |
| `SIGN_RP_PRIVATE_KEY` | Base64-encoded PEM private key for client assertion signing |
| `ISSO_AUTH_URL` | IdP authorization endpoint |
| `ISSO_TOKEN_URL` | IdP token endpoint (web only) |
| `ISSO_AUDIENCE_URL` | Token audience URL |
| `ISSO_REVOKE_URL` | Token revocation endpoint |
| `BASE_API_URL` | Base URL of the Peruri ID API server |

### 2. Run the server (Go)

```bash
cd server
go run main.go
```

Listens on `http://localhost:9001` by default.

### 3. Run the web app (Astro)

```bash
cd web
npm install
npm run dev
```

Listens on `http://localhost:3020` by default.

### 4. Run the iOS client (Swift)

```bash
cd ios
pod install
open PeruriIDClientDemo.xcworkspace
```

The iOS app reads ISSO endpoint URLs and client credentials from `Configs.xcconfig` (via `Bundle.main`). To configure:

```bash
cp ios/Configs.xcconfig.sample ios/Configs.xcconfig
```

Edit `ios/Configs.xcconfig` with your environment's URLs and client ID.

## SSO Flow

1. User clicks **Login** → redirected to Peruri ID authorization URL
2. User authenticates at Peruri ID
3. IdP redirects back to `/api/sso/callback` with an authorization code
4. RP exchanges the code for tokens using a signed client assertion JWT
5. ID token is decrypted (JWE/ECDH-ES) and claims are extracted
6. Session is created and user is redirected to the result page

## Project Structure

```
├── server/
│   ├── main.go          # Go SSO RP implementation
│   ├── .env.sample      # Server environment template
│   └── .gitignore
├── web/
│   ├── src/
│   │   ├── lib/config.ts        # Environment config loader
│   │   ├── pages/
│   │   │   ├── index.astro      # Landing page
│   │   │   ├── auth.ts          # Auth redirect handler
│   │   │   ├── logout.ts        # Logout / revoke handler
│   │   │   └── api/sso/
│   │   │       ├── callback.ts  # OAuth2 callback
│   │   │       └── result.ts    # Session result API
│   │   └── ...
│   ├── .env.sample
│   └── .gitignore
├── ios/
│   ├── PeruriIDClientDemo/
│   │   ├── Core/
│   │   │   └── SsoConfig.swift        # Reads config from xcconfig via Bundle.main
│   │   ├── Data/API/
│   │   │   └── SsoApi.swift            # Init SSO, get result, callback
│   │   ├── UI/Screens/
│   │   │   └── PeruriIdWebViewScreen.swift  # WebView SSO flow
│   │   └── Info.plist                  # Custom URL scheme registration
│   ├── Podfile
│   ├── Podfile.lock
│   ├── Configs.xcconfig.sample       # Template for ISSO URLs & client ID
│   ├── PeruriIDClientDemo.xcodeproj/
│   ├── PeruriIDClientDemo.xcworkspace/
│   └── README_Integrasi_SSO_PeruriID.md
├── .gitignore
└── README.md
```

## Security Notes

- **Never commit `.env` files** — they contain private keys and secrets
- Private keys are loaded from base64-encoded environment variables
- Session tokens are signed with HS512
- Client assertions are signed with the RP's ECDSA P-256 private key
