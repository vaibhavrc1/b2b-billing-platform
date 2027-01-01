import { computed, Injectable, signal } from '@angular/core';
import { AUTH_CONFIG } from '../config';
import { StoredSession, TokenClaims } from './auth.models';
import { createCodeChallenge, createCodeVerifier, createRandomState, decodeJwtPayload } from './pkce';

const SESSION_KEY = 'billing.auth.session';
const PKCE_VERIFIER_KEY = 'billing.auth.pkce_verifier';
const PKCE_STATE_KEY = 'billing.auth.pkce_state';
const EXPIRY_SKEW_MS = 30_000;

interface TokenEndpointResponse {
  access_token: string;
  refresh_token?: string;
  id_token?: string;
  expires_in: number;
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  readonly session = signal<StoredSession | null>(this.loadSession());

  readonly claims = computed<TokenClaims | null>(() => {
    const current = this.session();
    return current ? decodeJwtPayload(current.accessToken) : null;
  });

  readonly tenantId = computed(() => this.claims()?.tenant_id ?? null);

  readonly roles = computed<readonly string[]>(() => {
    const raw = this.claims()?.realm_access?.roles ?? [];
    return raw.filter((role) => role === 'ORG_ADMIN' || role === 'BILLING_MANAGER' || role === 'MEMBER');
  });

  readonly isAuthenticated = computed(() => {
    const current = this.session();
    return current !== null && (current.expiresAt > Date.now() || Boolean(current.refreshToken));
  });

  private refreshInFlight: Promise<string | null> | null = null;

  hasAnyRole(allowed: readonly string[]): boolean {
    const active = this.roles();
    return allowed.some((role) => active.includes(role));
  }

  async login(): Promise<void> {
    const verifier = createCodeVerifier();
    const state = createRandomState();
    const challenge = await createCodeChallenge(verifier);

    sessionStorage.setItem(PKCE_VERIFIER_KEY, verifier);
    sessionStorage.setItem(PKCE_STATE_KEY, state);

    const params = new URLSearchParams({
      client_id: AUTH_CONFIG.clientId,
      redirect_uri: AUTH_CONFIG.redirectUri,
      response_type: 'code',
      scope: 'openid profile email',
      code_challenge: challenge,
      code_challenge_method: 'S256',
      state,
    });

    this.redirectTo(`${AUTH_CONFIG.issuer}/protocol/openid-connect/auth?${params.toString()}`);
  }

  async completeLogin(code: string, state: string): Promise<void> {
    const expectedState = sessionStorage.getItem(PKCE_STATE_KEY);
    const verifier = sessionStorage.getItem(PKCE_VERIFIER_KEY);
    sessionStorage.removeItem(PKCE_STATE_KEY);
    sessionStorage.removeItem(PKCE_VERIFIER_KEY);

    if (!expectedState || !verifier || state !== expectedState) {
      throw new Error('Login state verification failed. Please sign in again.');
    }

    const body = new URLSearchParams({
      grant_type: 'authorization_code',
      client_id: AUTH_CONFIG.clientId,
      redirect_uri: AUTH_CONFIG.redirectUri,
      code,
      code_verifier: verifier,
    });

    const token = await this.exchangeToken(body);
    this.saveSession(token);
  }

  async getValidAccessToken(): Promise<string | null> {
    const current = this.session();
    if (!current) {
      return null;
    }
    if (current.expiresAt - EXPIRY_SKEW_MS > Date.now()) {
      return current.accessToken;
    }
    if (!current.refreshToken) {
      this.clearSession();
      return null;
    }

    // Share one refresh request across concurrent HTTP calls so Keycloak does not rotate out a token mid-flight.
    if (!this.refreshInFlight) {
      this.refreshInFlight = this.refreshSession(current.refreshToken).finally(() => {
        this.refreshInFlight = null;
      });
    }
    return this.refreshInFlight;
  }

  logout(): void {
    const idToken = this.session()?.idToken;
    this.clearSession();

    const params = new URLSearchParams({
      client_id: AUTH_CONFIG.clientId,
      post_logout_redirect_uri: AUTH_CONFIG.postLogoutRedirectUri,
    });
    if (idToken) {
      params.set('id_token_hint', idToken);
    }

    this.redirectTo(`${AUTH_CONFIG.issuer}/protocol/openid-connect/logout?${params.toString()}`);
  }

  protected redirectTo(url: string): void {
    window.location.assign(url);
  }

  private async refreshSession(refreshToken: string): Promise<string | null> {
    try {
      const body = new URLSearchParams({
        grant_type: 'refresh_token',
        client_id: AUTH_CONFIG.clientId,
        refresh_token: refreshToken,
      });
      const token = await this.exchangeToken(body);
      this.saveSession(token);
      return token.access_token;
    } catch {
      this.clearSession();
      return null;
    }
  }

  private async exchangeToken(body: URLSearchParams): Promise<TokenEndpointResponse> {
    const response = await fetch(`${AUTH_CONFIG.issuer}/protocol/openid-connect/token`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: body.toString(),
    });
    if (!response.ok) {
      throw new Error(`Token exchange failed (${response.status}).`);
    }
    return (await response.json()) as TokenEndpointResponse;
  }

  private saveSession(token: TokenEndpointResponse): void {
    const next: StoredSession = {
      accessToken: token.access_token,
      refreshToken: token.refresh_token,
      idToken: token.id_token,
      expiresAt: Date.now() + token.expires_in * 1000,
    };
    sessionStorage.setItem(SESSION_KEY, JSON.stringify(next));
    this.session.set(next);
  }

  private clearSession(): void {
    sessionStorage.removeItem(SESSION_KEY);
    this.session.set(null);
  }

  private loadSession(): StoredSession | null {
    const raw = sessionStorage.getItem(SESSION_KEY);
    if (!raw) {
      return null;
    }
    try {
      return JSON.parse(raw) as StoredSession;
    } catch {
      sessionStorage.removeItem(SESSION_KEY);
      return null;
    }
  }
}
