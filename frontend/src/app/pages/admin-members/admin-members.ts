import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ProblemDetailBody, TenantMember, TenantRole } from '../../tenant/tenant.models';
import { TenantService } from '../../tenant/tenant.service';

@Component({
  selector: 'app-admin-members-page',
  imports: [ReactiveFormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page-header">
      <div>
        <h1>Manage Members</h1>
        <p class="muted">Requires <code>ORG_ADMIN</code>. New members are scoped to your JWT <code>tenant_id</code>.</p>
      </div>
      <a class="btn-secondary" routerLink="/dashboard">Back to dashboard</a>
    </div>

    <section class="card">
      <h2>Add member</h2>
      <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
        <div class="form-row">
          <div class="field">
            <label for="displayName">Display name</label>
            <input id="displayName" type="text" formControlName="displayName" autocomplete="name" />
            @if (form.controls.displayName.touched && form.controls.displayName.invalid) {
              <span class="field-error">Enter a name (up to 120 characters).</span>
            }
          </div>

          <div class="field">
            <label for="email">Email</label>
            <input id="email" type="email" formControlName="email" autocomplete="email" />
            @if (form.controls.email.touched && form.controls.email.invalid) {
              <span class="field-error">Enter a valid email address.</span>
            }
          </div>

          <div class="field">
            <label for="role">Role</label>
            <select id="role" formControlName="role">
              @for (option of roleOptions; track option) {
                <option [value]="option">{{ option }}</option>
              }
            </select>
          </div>
        </div>

        @if (error()) {
          <p class="error-banner" role="alert">{{ error() }}</p>
        }
        @if (notice()) {
          <p class="success-banner" role="status">{{ notice() }}</p>
        }

        <button type="submit" class="btn-primary" [disabled]="submitting()">
          {{ submitting() ? 'Adding...' : 'Add member' }}
        </button>
      </form>
    </section>

    <section class="card table-card">
      <h2>Current members</h2>
      @if (loading()) {
        <p class="muted">Loading members...</p>
      } @else {
        <table>
          <thead>
            <tr>
              <th>Name</th>
              <th>Email</th>
              <th>Role</th>
            </tr>
          </thead>
          <tbody>
            @for (member of members(); track member.id) {
              <tr>
                <td>{{ member.displayName }}</td>
                <td>{{ member.email }}</td>
                <td><code>{{ member.role }}</code></td>
              </tr>
            }
          </tbody>
        </table>
      }
    </section>
  `,
})
export class AdminMembersPage implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly tenantService = inject(TenantService);

  protected readonly roleOptions: readonly TenantRole[] = ['MEMBER', 'BILLING_MANAGER', 'ORG_ADMIN'];
  protected readonly members = signal<TenantMember[]>([]);
  protected readonly loading = signal(true);
  protected readonly submitting = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    displayName: ['', [Validators.required, Validators.maxLength(120)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(255)]],
    role: ['MEMBER' as TenantRole, [Validators.required]],
  });

  ngOnInit(): void {
    this.loadMembers();
  }

  protected submit(): void {
    this.error.set(null);
    this.notice.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitting.set(true);
    const payload = this.form.getRawValue();
    this.tenantService.addMember(payload).subscribe({
      next: (created) => {
        this.members.update((current) => [...current, created]);
        this.form.reset({ displayName: '', email: '', role: 'MEMBER' });
        this.notice.set(`Added ${created.email}.`);
        this.submitting.set(false);
      },
      error: (err: unknown) => {
        this.submitting.set(false);
        if (err instanceof HttpErrorResponse) {
          const body = err.error as ProblemDetailBody | null;
          this.error.set(body?.detail ?? `Request failed (HTTP ${err.status || 'network error'}).`);
        } else {
          this.error.set('Could not add member.');
        }
      },
    });
  }

  private loadMembers(): void {
    this.tenantService.listMembers().subscribe({
      next: (items) => {
        this.members.set(items);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('Could not load members.');
        this.loading.set(false);
      },
    });
  }
}
