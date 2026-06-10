export interface Session {
  state: string;
  codeVerifier: string;
  result: Record<string, unknown> | null;
  expiresAt: number;
}

class SessionStore {
  private store = new Map<string, Session>();
  private timer: ReturnType<typeof setInterval>;

  constructor() {
    this.timer = setInterval(() => this.cleanup(), 60_000);
    if (this.timer.unref) this.timer.unref();
  }

  set(key: string, session: Session, ttlMs: number): void {
    session.expiresAt = Date.now() + ttlMs;
    this.store.set(key, session);
  }

  get(key: string): Session | null {
    const s = this.store.get(key);
    if (!s || Date.now() > s.expiresAt) {
      if (s) this.store.delete(key);
      return null;
    }
    return s;
  }

  delete(key: string): void {
    this.store.delete(key);
  }

  private cleanup(): void {
    const now = Date.now();
    for (const [k, v] of this.store) {
      if (now > v.expiresAt) this.store.delete(k);
    }
  }
}

let _store: SessionStore | null = null;

export function getStore(): SessionStore {
  if (!_store) _store = new SessionStore();
  return _store;
}
