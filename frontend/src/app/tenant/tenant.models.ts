export type PlanTier = 'FREE' | 'PRO' | 'ENTERPRISE';
export type TenantRole = 'ORG_ADMIN' | 'BILLING_MANAGER' | 'MEMBER';

export interface TenantSummary {
  id: string;
  name: string;
  planTier: PlanTier;
  status: 'ACTIVE' | 'SUSPENDED';
  createdAt: string;
  updatedAt: string;
}

export interface TenantMember {
  id: string;
  tenantId: string;
  userSubject: string | null;
  email: string;
  displayName: string;
  role: TenantRole;
  createdAt: string;
}

export interface AddMemberPayload {
  email: string;
  displayName: string;
  role: TenantRole;
}

export interface ProblemDetailBody {
  title?: string;
  detail?: string;
  status?: number;
  errors?: Record<string, string>;
}
