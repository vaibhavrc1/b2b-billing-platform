import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-forbidden-page',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="card narrow">
      <h1>Access denied</h1>
      <p class="muted">Your role does not have permission to view this page.</p>
      <a class="btn-secondary" routerLink="/dashboard">Return to dashboard</a>
    </section>
  `,
})
export class ForbiddenPage {}
