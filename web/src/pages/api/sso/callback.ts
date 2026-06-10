import type { APIRoute } from "astro";
import { getConfig } from "../../../lib/config";
import { createClientAssertionJWT, decryptJWE } from "../../../lib/jwt";
import { getStore } from "../../../lib/store";

export const GET: APIRoute = async ({ url, redirect }) => {
  const cfg = getConfig();
  const store = getStore();

  const code = url.searchParams.get("code");
  const state = url.searchParams.get("state");
  const scope = url.searchParams.get("scope") ?? "";

  if (!code || !state) {
    return new Response("missing code or state", { status: 400 });
  }

  const session = store.get(state);
  if (!session) {
    return new Response("invalid or expired state", { status: 400 });
  }

  const assertion = await createClientAssertionJWT(
    cfg.rpClientID,
    cfg.issoAudienceURL
  );

  const form = new URLSearchParams({
    code,
    scope,
    grant_type: "authorization_code",
    redirect_uri: cfg.redirectURI,
    client_id: cfg.rpClientID,
    code_verifier: session.codeVerifier,
    client_assertion_type:
      "urn:ietf:params:oauth:client-assertion-type:jwt-bearer",
    client_assertion: assertion,
  });

  const tokenURL = cfg.baseApiURL + "/sso/oauth2/token";
  const resp = await fetch(tokenURL, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: form.toString(),
  });

  const body = await resp.text();
  if (!resp.ok) {
    return new Response(
      `token endpoint returned ${resp.status}: ${body}`,
      { status: 502 }
    );
  }

  let tokens: Record<string, unknown>;
  try {
    tokens = JSON.parse(body);
  } catch {
    return new Response("failed to parse token response", { status: 500 });
  }

  let idToken = tokens.id_token as string;

  if (tokens.enc && idToken) {
    try {
      idToken = await decryptJWE(idToken);
    } catch (err: any) {
      return new Response("failed to decrypt ID token: " + err.message, {
        status: 500,
      });
    }
  }

  let result: Record<string, unknown> = {};
  const parts = idToken.split(".");
  if (parts.length >= 2) {
    try {
      const payload = Buffer.from(parts[1], "base64url").toString("utf-8");
      result = JSON.parse(payload);
    } catch {}
  }

  const encData = result.encrypted_data as string | undefined;
  if (encData) {
    try {
      const decrypted = await decryptJWE(encData);
      const decResult = JSON.parse(decrypted);
      result = decResult;
    } catch {}
  }

  result.access_token = tokens.access_token;
  result.refresh_token = tokens.refresh_token;

  session.result = result;

  return redirect(cfg.appLink + "?state=" + encodeURIComponent(state), 302);
};
