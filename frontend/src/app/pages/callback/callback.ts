import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../auth/auth.service';

@Component({
  selector: 'app-callback-page',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="card narrow">
      <h1>Signing in</h1>
      @if (error()) {
        <p class="error-banner" role="alert">{{ error() }}</p>
        <a routerLink="/login">Back to sign in</a>
      } @else {
        <p class="muted">Completing login with Keycloak...</p>
      }
    </section>
  `,
})
export class CallbackPage implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthService);

  protected readonly error = signal<string | null>(null);

  async ngOnInit(): Promise<void> {
    const params = this.route.snapshot.queryParamMap;
    const oauthError = params.get('error_description') ?? params.get('error');
    if (oauthError) {
      this.error.set(oauthError);
      return;
    }

    const code = params.get('code');
    const state = params.get('state');
    if (!code || !state) {
      this.error.set('Missing authorization code or state parameter.');
      return;
    }

    try {
      await this.auth.completeLogin(code, state);
      await this.router.navigate(['/dashboard'], { replaceUrl: true });
    } catch (err) {
      this.error.set(err instanceof Error ? err.message : 'Login failed.');
    }
  }
}
