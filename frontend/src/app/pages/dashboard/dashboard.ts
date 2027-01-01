import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { AuthService } from '../../auth/auth.service';
import { ProblemDetailBody, TenantMember, TenantSummary } from '../../tenant/tenant.models';
import { TenantService } from '../../tenant/tenant.service';

@Component({
  selector: 'app-dashboard-page',
  imports: [DatePipe, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page-header">
      <div>
        <h1>Tenant Dashboard</h1>
        <p class="muted">
          Scoped to <code>{{ tenantId() ?? 'unknown' }}</code>
          @if (roles().length > 0) {
            · Role: <strong>{{ roles().join(', ') }}</strong>
          }
        </p>
      </div>
      @if (isOrgAdmin()) {
        <a class="btn-secondary" routerLink="/admin/members">Manage members</a>
      }
    </div>

    @if (error()) {
      <p class="error-banner" role="alert">{{ error() }}</p>
    }

    @if (loading()) {
      <p class="muted">Loading tenant data...</p>
    } @else if (tenant(); as org) {
      <section class="summary-grid" aria-label="Organization summary">
        <div class="card">
          <div class="label">Organization</div>
          <div class="value">{{ org.name }}</div>
          <div class="sub">{{ org.id }}</div>
        </div>
        <div class="card">
          <div class="label">Plan tier</div>
          <div class="value">{{ org.planTier }}</div>
          <div class="sub">Status: {{ org.status }}</div>
        </div>
        <div class="card">
          <div class="label">Members</div>
          <div class="value">{{ members().length }}</div>
          <div class="sub">Active records in tenant</div>
        </div>
      </section>

      <section class="card table-card">
        <h2>Members</h2>
        @if (members().length === 0) {
          <p class="muted">No members found for this tenant.</p>
        } @else {
          <table>
            <thead>
              <tr>
                <th>Name</th>
                <th>Email</th>
                <th>Role</th>
                <th>Added</th>
              </tr>
            </thead>
            <tbody>
              @for (member of members(); track member.id) {
                <tr>
                  <td>{{ member.displayName }}</td>
                  <td>{{ member.email }}</td>
                  <td><code>{{ member.role }}</code></td>
                  <td>{{ member.createdAt | date: 'mediumDate' }}</td>
                </tr>
              }
            </tbody>
          </table>
        }
      </section>
    }
  `,
})
export class DashboardPage implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly tenantService = inject(TenantService);

  protected readonly tenantId = this.auth.tenantId;
  protected readonly roles = this.auth.roles;
  protected readonly isOrgAdmin = computed(() => this.auth.hasAnyRole(['ORG_ADMIN']));

  protected readonly tenant = signal<TenantSummary | null>(null);
  protected readonly members = signal<TenantMember[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    forkJoin({
      tenant: this.tenantService.getCurrentTenant(),
      members: this.tenantService.listMembers(),
    }).subscribe({
      next: ({ tenant, members }) => {
        this.tenant.set(tenant);
        this.members.set(members);
        this.loading.set(false);
      },
      error: (err: unknown) => {
        this.error.set(extractErrorMessage(err, 'Failed to load tenant details.'));
        this.loading.set(false);
      },
    });
  }
}

function extractErrorMessage(err: unknown, fallback: string): string {
  if (err instanceof HttpErrorResponse) {
    const body = err.error as ProblemDetailBody | null;
    if (body?.detail) {
      return body.detail;
    }
    return `${fallback} (HTTP ${err.status || 'network error'})`;
  }
  return fallback;
}
