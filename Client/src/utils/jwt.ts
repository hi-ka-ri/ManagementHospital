export interface JwtClaims {
  id?: number;
  sub?: string;
  email?: string;
  fullName?: string;
  role?: 'ADMIN' | 'DOCTOR' | 'PATIENT' | 'RECEPTIONIST' | 'PHARMACIST';
  mustChangePassword?: boolean;
  exp?: number;
  [key: string]: unknown;
}

/**
 * Decode JWT payload as UTF-8 so Vietnamese and other Unicode characters
 * are preserved properly (raw `atob` treats decoded bytes as Latin-1).
 */
export function decodeJwt(token: string): JwtClaims | null {
  try {
    const payload = token.split('.')[1];
    if (!payload) return null;
    const base64 = payload.replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
    const binary = atob(padded);
    const bytes = Uint8Array.from(binary, (char) => char.charCodeAt(0));
    const json = new TextDecoder('utf-8').decode(bytes);
    return JSON.parse(json) as JwtClaims;
  } catch {
    return null;
  }
}

/**
 * Check if `candidate` is the Latin-1 mojibake form of `expectedUtf8`
 * (produced by legacy `atob` decoding) so stale localStorage sessions auto-heal.
 */
export function isMojibakeOf(candidate: string | undefined, expectedUtf8: string | undefined): boolean {
  if (!candidate || !expectedUtf8 || candidate === expectedUtf8) return false;
  try {
    const bytes = new TextEncoder().encode(expectedUtf8);
    let latin1 = '';
    bytes.forEach((b) => {
      latin1 += String.fromCharCode(b);
    });
    return candidate === latin1;
  } catch {
    return false;
  }
}
