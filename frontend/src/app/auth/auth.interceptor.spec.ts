import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AUTH_CONFIG } from '../config';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from './auth.service';

describe('authInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        {
          provide: AuthService,
          useValue: { getValidAccessToken: async () => 'test-jwt-token' },
        },
      ],
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('attaches bearer token only for API gateway requests', async () => {
    http.get(`${AUTH_CONFIG.apiBaseUrl}/tenants/me`).subscribe();
    await Promise.resolve();
    const apiReq = httpMock.expectOne(`${AUTH_CONFIG.apiBaseUrl}/tenants/me`);
    expect(apiReq.request.headers.get('Authorization')).toBe('Bearer test-jwt-token');
    apiReq.flush({});

    http.get('https://external.example/data').subscribe();
    const extReq = httpMock.expectOne('https://external.example/data');
    expect(extReq.request.headers.has('Authorization')).toBe(false);
    extReq.flush({});
  });
});
