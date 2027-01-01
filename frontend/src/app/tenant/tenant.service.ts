import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { AUTH_CONFIG } from '../config';
import { AddMemberPayload, TenantMember, TenantSummary } from './tenant.models';

@Injectable({ providedIn: 'root' })
export class TenantService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${AUTH_CONFIG.apiBaseUrl}/tenants`;

  getCurrentTenant(): Observable<TenantSummary> {
    return this.http.get<TenantSummary>(`${this.baseUrl}/me`);
  }

  listMembers(): Observable<TenantMember[]> {
    return this.http.get<TenantMember[]>(`${this.baseUrl}/me/members`);
  }

  addMember(payload: AddMemberPayload): Observable<TenantMember> {
    return this.http.post<TenantMember>(`${this.baseUrl}/me/members`, payload);
  }
}
