import { readFileSync } from "fs";
import { resolve } from "path";

function loadEnvFile() {
  const envPath = resolve(process.cwd(), ".env");
  try {
    const content = readFileSync(envPath, "utf8");
    for (const line of content.split("\n")) {
      const trimmed = line.trim();
      if (!trimmed || trimmed.startsWith("#")) continue;
      const eqIdx = trimmed.indexOf("=");
      if (eqIdx === -1) continue;
      const key = trimmed.slice(0, eqIdx).trim();
      const val = trimmed.slice(eqIdx + 1).trim();
      if (!(key in process.env)) {
        process.env[key] = val;
      }
    }
  } catch {}
}
loadEnvFile();

interface Config {
  port: number;
  issoAuthURL: string;
  issoTokenURL: string;
  issoAudienceURL: string;
  issoRevokeURL: string;
  redirectURI: string;
  rpClientID: string;
  kid: string;
  refLink: string;
  baseApiURL: string;
  appLink: string;
  secret: string;
  encRPPrivateKey: string;
  signRPPrivateKey: string;
}

function getEnv(key: string, fallback?: string): string {
  const v = process.env[key] ?? fallback;
  if (v === undefined) {
    throw new Error(`Missing required env var: ${key}`);
  }
  return v;
}

let _cfg: Config | null = null;

export function getConfig(): Config {
  if (_cfg) return _cfg;

  _cfg = {
    port: parseInt(getEnv("PORT", "3020"), 10),
    issoAuthURL: getEnv("ISSO_AUTH_URL"),
    issoTokenURL: getEnv("ISSO_TOKEN_URL"),
    issoAudienceURL: getEnv("ISSO_AUDIENCE_URL"),
    issoRevokeURL: getEnv("ISSO_REVOKE_URL"),
    redirectURI: getEnv("REDIRECT_URI"),
    rpClientID: getEnv("RP_CLIENT_ID"),
    kid: getEnv("KID", ""),
    refLink: getEnv("REF_LINK", ""),
    baseApiURL: getEnv("BASE_API_URL"),
    appLink: getEnv(
      "APP_LINK",
      `http://localhost:${getEnv("PORT", "3020")}/result`
    ),
    secret: getEnv("SECRET", "dev-secret"),
    encRPPrivateKey: getEnv("ENC_RP_PRIVATE_KEY", ""),
    signRPPrivateKey: getEnv("SIGN_RP_PRIVATE_KEY"),
  };
  return _cfg;
}
