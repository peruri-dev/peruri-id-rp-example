import { SignJWT, importPKCS8, compactDecrypt } from "jose";
import { getConfig } from "./config";
import { createPrivateKey, randomUUID } from "crypto";

export async function createClientAssertionJWT(
  clientID: string,
  audienceURL: string
): Promise<string> {
  const cfg = getConfig();
  const decoded = Buffer.from(cfg.signRPPrivateKey, "base64").toString("utf-8");
  const keyObject = createPrivateKey({ key: decoded, format: "pem" });

  return new SignJWT({
    iss: clientID,
    sub: clientID,
    aud: [audienceURL],
    jti: randomUUID(),
  })
    .setProtectedHeader({ alg: "ES512", kid: cfg.kid })
    .setIssuedAt()
    .setExpirationTime("60s")
    .sign(keyObject);
}

export async function decryptJWE(encryptedToken: string): Promise<string> {
  const cfg = getConfig();
  if (!cfg.encRPPrivateKey) {
    throw new Error("ENC_RP_PRIVATE_KEY is not set");
  }

  const decoded = Buffer.from(cfg.encRPPrivateKey, "base64").toString("utf-8");
  const keyObject = createPrivateKey({ key: decoded, format: "pem" });

  const { plaintext } = await compactDecrypt(encryptedToken, keyObject);
  return new TextDecoder().decode(plaintext);
}
