import type { APIRoute } from "astro";
import { getConfig } from "../lib/config";
import { generateState, generateCode } from "../lib/pkce";
import { getStore } from "../lib/store";
import { randomUUID } from "crypto";

export const GET: APIRoute = async ({ url }) => {
  const cfg = getConfig();
  const store = getStore();

  const mode = url.searchParams.get("mode") || "identify";

  let scope = "openid offline_access";
  switch (mode) {
    case "secure":
      scope += " act:secure_verify nik name dob email phone peruri_id";
      break;
    case "easy":
      scope += " act:easy_verify nik name dob email phone peruri_id";
      break;
    default:
      scope += " act:identify nik name dob email phone peruri_id";
  }

  const sessionID = randomUUID();
  const state = generateState();
  const { verifier, challenge } = generateCode();

  const session = {
    state,
    codeVerifier: verifier,
    result: null as Record<string, unknown> | null,
    expiresAt: 0,
  };

  store.set(sessionID, session, 15 * 60_000);
  store.set(state, session, 15 * 60_000);

  const authURL = new URL(cfg.issoAuthURL);
  authURL.searchParams.set("client_id", cfg.rpClientID);
  authURL.searchParams.set("redirect_uri", cfg.redirectURI);
  authURL.searchParams.set("response_type", "code");
  authURL.searchParams.set("state", state);
  authURL.searchParams.set("scope", scope);
  authURL.searchParams.set("code_challenge_method", "S256");
  authURL.searchParams.set("code_challenge", challenge);
  if (cfg.refLink) {
    authURL.searchParams.set("ref_link", cfg.refLink);
  }

  return new Response(
    JSON.stringify({
      auth_url: authURL.toString(),
      session_id: sessionID,
      state,
    }),
    { headers: { "Content-Type": "application/json" } }
  );
};
