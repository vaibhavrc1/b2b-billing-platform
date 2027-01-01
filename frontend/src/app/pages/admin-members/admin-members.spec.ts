import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { TenantService } from '../../tenant/tenant.service';
import { AdminMembersPage } from './admin-members';

describe('AdminMembersPage', () => {
  it('blocks invalid email submission and adds valid member', () => {
    const addMember = vi.fn().mockReturnValue(
      of({
        id: 'm-1',
        tenantId: 'tenant-alpha',
        userSubject: null,
        email: 'new@example.test',
        displayName: 'Katherine Johnson',
        role: 'BILLING_MANAGER',
        createdAt: '2026-12-29T00:00:00Z',
      }),
    );

    TestBed.configureTestingModule({
      imports: [AdminMembersPage],
      providers: [
        provideRouter([]),
        {
          provide: TenantService,
          useValue: { listMembers: () => of([]), addMember },
        },
      ],
    });

    const fixture = TestBed.createComponent(AdminMembersPage);
    fixture.detectChanges();

    const submitButton = fixture.nativeElement.querySelector('button[type="submit"]') as HTMLButtonElement;
    submitButton.click();
    fixture.detectChanges();
    expect(addMember).not.toHaveBeenCalled();

    const nameInput = fixture.nativeElement.querySelector('#displayName') as HTMLInputElement;
    const emailInput = fixture.nativeElement.querySelector('#email') as HTMLInputElement;
    const roleSelect = fixture.nativeElement.querySelector('#role') as HTMLSelectElement;

    nameInput.value = 'Katherine Johnson';
    nameInput.dispatchEvent(new Event('input'));
    emailInput.value = 'new@example.test';
    emailInput.dispatchEvent(new Event('input'));
    roleSelect.value = 'BILLING_MANAGER';
    roleSelect.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    submitButton.click();
    fixture.detectChanges();

    expect(addMember).toHaveBeenCalledWith({
      displayName: 'Katherine Johnson',
      email: 'new@example.test',
      role: 'BILLING_MANAGER',
    });
    expect(fixture.nativeElement.textContent).toContain('new@example.test');
  });
});
