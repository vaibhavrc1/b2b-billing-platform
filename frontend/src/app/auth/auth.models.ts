export interface TokenClaims {
  sub: string;
  preferred_username?: string;
  email?: string;
  name?: string;
  tenant_id?: string;
  exp?: number;
  realm_access?: {
    roles?: string[];
  };
}

export interface StoredSession {
  accessToken: string;
  refreshToken?: string;
  idToken?: string;
  expiresAt: number;
}
