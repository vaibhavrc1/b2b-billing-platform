export const AUTH_CONFIG = {
  issuer: 'http://localhost:8180/realms/billing',
  clientId: 'billing-spa',
  redirectUri: 'http://localhost:4200/auth/callback',
  postLogoutRedirectUri: 'http://localhost:4200/login',
  apiBaseUrl: 'http://localhost:8080/api',
} as const;
