import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, provideRouter, Router, RouterStateSnapshot, UrlTree } from '@angular/router';
import { describe, expect, it } from 'vitest';
import { authGuard, roleGuard } from './auth.guards';
import { AuthService } from './auth.service';

describe('auth and role guards', () => {
  function setup(authenticated: boolean, roles: readonly string[]) {
    const stubAuth = {
      isAuthenticated: signal(authenticated),
      hasAnyRole: (allowed: readonly string[]) => allowed.some((r) => roles.includes(r)),
    };
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: AuthService, useValue: stubAuth }],
    });
    return TestBed.inject(Router);
  }

  const route = {} as ActivatedRouteSnapshot;
  const state = {} as RouterStateSnapshot;

  it('redirects unauthenticated users to /login', () => {
    const router = setup(false, []);
    const result = TestBed.runInInjectionContext(() => authGuard(route, state));
    expect(result).toBeInstanceOf(UrlTree);
    expect(router.serializeUrl(result as UrlTree)).toBe('/login');
  });

  it('redirects members away from ORG_ADMIN routes to /forbidden', () => {
    const router = setup(true, ['MEMBER']);
    const result = TestBed.runInInjectionContext(() => roleGuard(['ORG_ADMIN'])(route, state));
    expect(result).toBeInstanceOf(UrlTree);
    expect(router.serializeUrl(result as UrlTree)).toBe('/forbidden');
  });

  it('allows ORG_ADMIN through roleGuard', () => {
    setup(true, ['ORG_ADMIN']);
    const result = TestBed.runInInjectionContext(() => roleGuard(['ORG_ADMIN'])(route, state));
    expect(result).toBe(true);
  });
});
