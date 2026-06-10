import type { APIRoute } from "astro";
import { getStore } from "../../../lib/store";

export const GET: APIRoute = async ({ url }) => {
  const state = url.searchParams.get("state");
  if (!state) {
    return new Response("missing state parameter", { status: 400 });
  }

  const store = getStore();
  const session = store.get(state);
  if (!session || !session.result) {
    return new Response("session not found or expired", { status: 404 });
  }

  return new Response(JSON.stringify(session.result), {
    headers: { "Content-Type": "application/json" },
  });
};
