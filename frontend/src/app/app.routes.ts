import { Routes } from '@angular/router';
import { authGuard, roleGuard } from './auth/auth.guards';
import { AdminMembersPage } from './pages/admin-members/admin-members';
import { CallbackPage } from './pages/callback/callback';
import { DashboardPage } from './pages/dashboard/dashboard';
import { ForbiddenPage } from './pages/forbidden/forbidden';
import { LoginPage } from './pages/login/login';

export const routes: Routes = [
  { path: 'login', component: LoginPage },
  { path: 'auth/callback', component: CallbackPage },
  { path: 'dashboard', component: DashboardPage, canActivate: [authGuard] },
  { path: 'admin/members', component: AdminMembersPage, canActivate: [authGuard, roleGuard(['ORG_ADMIN'])] },
  { path: 'forbidden', component: ForbiddenPage },
  { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
  { path: '**', redirectTo: 'dashboard' },
];
