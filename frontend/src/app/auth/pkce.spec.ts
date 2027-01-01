import { describe, expect, it } from 'vitest';
import { createCodeChallenge, decodeJwtPayload } from './pkce';

describe('pkce helpers', () => {
  it('computes the RFC 7636 S256 code challenge', async () => {
    const verifier = 'dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk';
    await expect(createCodeChallenge(verifier)).resolves.toBe(
      'E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM',
    );
  });

  it('decodes base64url JWT payload claims', () => {
    const payload = btoa(JSON.stringify({ sub: 'u1', tenant_id: 'tenant-alpha', realm_access: { roles: ['ORG_ADMIN'] } }))
      .replace(/\+/g, '-')
      .replace(/\//g, '_')
      .replace(/=+$/, '');
    const claims = decodeJwtPayload(`header.${payload}.sig`);
    expect(claims?.tenant_id).toBe('tenant-alpha');
    expect(claims?.realm_access?.roles).toEqual(['ORG_ADMIN']);
  });
});
