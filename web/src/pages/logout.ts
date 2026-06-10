import type { APIRoute } from "astro";
import { getConfig } from "../lib/config";
import { createClientAssertionJWT } from "../lib/jwt";
import { getStore } from "../lib/store";

export const GET: APIRoute = async ({ url, redirect }) => {
  const state = url.searchParams.get("state");
  if (!state) {
    return redirect("/", 302);
  }

  const cfg = getConfig();
  const store = getStore();
  const session = store.get(state);

  if (session?.result?.access_token) {
    try {
      const assertion = await createClientAssertionJWT(
        cfg.rpClientID,
        cfg.issoAudienceURL
      );

      const form = new URLSearchParams({
        token: session.result.access_token as string,
        client_id: cfg.rpClientID,
        client_assertion_type:
          "urn:ietf:params:oauth:client-assertion-type:jwt-bearer",
        client_assertion: assertion,
      });

      const revokeURL = cfg.issoRevokeURL;
      await fetch(revokeURL, {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: form.toString(),
      });
    } catch {
      // best-effort revocation
    }
  }

  store.delete(state);
  return redirect("/", 302);
};
