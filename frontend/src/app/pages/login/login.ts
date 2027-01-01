import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { AuthService } from '../../auth/auth.service';

@Component({
  selector: 'app-login-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="card narrow">
      <h1>Billing Platform</h1>
      <p class="muted">Sign in with your organization account via Keycloak (Authorization Code + PKCE).</p>

      @if (error()) {
        <p class="error-banner" role="alert">{{ error() }}</p>
      }

      <button type="button" class="btn-primary" [disabled]="starting()" (click)="signIn()">
        {{ starting() ? 'Redirecting...' : 'Sign in with Keycloak' }}
      </button>

      <div class="hint-box">
        <h2>Local dev logins</h2>
        <ul>
          <li><code>admin&#64;netflix.test</code> — <code>ORG_ADMIN</code></li>
          <li><code>finance&#64;netflix.test</code> — <code>BILLING_MANAGER</code></li>
          <li><code>dev&#64;netflix.test</code> — <code>MEMBER</code></li>
        </ul>
      </div>
    </section>
  `,
})
export class LoginPage {
  private readonly auth = inject(AuthService);

  protected readonly starting = signal(false);
  protected readonly error = signal<string | null>(null);

  protected async signIn(): Promise<void> {
    this.error.set(null);
    this.starting.set(true);
    try {
      await this.auth.login();
    } catch (err) {
      this.starting.set(false);
      this.error.set(err instanceof Error ? err.message : 'Unable to start login flow.');
    }
  }
}
