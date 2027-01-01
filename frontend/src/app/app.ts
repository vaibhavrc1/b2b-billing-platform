import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';
import { AuthService } from './auth/auth.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './app.html',
})
export class App {
  private readonly auth = inject(AuthService);

  protected readonly isAuthenticated = this.auth.isAuthenticated;
  protected readonly tenantId = this.auth.tenantId;
  protected readonly isOrgAdmin = computed(() => this.auth.hasAnyRole(['ORG_ADMIN']));
  protected readonly username = computed(
    () => this.auth.claims()?.preferred_username ?? this.auth.claims()?.email ?? 'user',
  );

  protected signOut(): void {
    this.auth.logout();
  }
}
