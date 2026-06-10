import forge from "node-forge";

export function generateState(): string {
  const bytes = forge.random.getBytesSync(16);
  const hex = forge.util.bytesToHex(bytes);
  const md = forge.md.sha256.create();
  md.update(hex);
  return md.digest().toHex();
}

export function generateCode(): { verifier: string; challenge: string } {
  const bytes = forge.random.getBytesSync(32);
  const verifier = forge.util.bytesToHex(bytes);
  const md = forge.md.sha256.create();
  md.update(verifier);
  const digest = md.digest().getBytes();
  const challenge = forge.util.encode64(digest)
    .replace(/=/g, "")
    .replace(/\+/g, "-")
    .replace(/\//g, "_");
  return { verifier, challenge };
}
