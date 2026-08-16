import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../services/auth.service';
import { APP_CONFIG } from '../../services/tokens';

/** Longueur minimale imposee par le service d'authentification. */
const MIN_LENGTH = 12;

/**
 * Changement de mot de passe.
 *
 * Sert aussi bien au changement volontaire qu'au remplacement force du mot de passe attribue
 * a la creation du compte. Toutes les sessions etant revoquees par le serveur, l'utilisateur
 * est renvoye vers la page de connexion apres l'operation.
 */
@Component({
  selector: 'socle-change-password',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="page">
      <div class="card panel">
        <h1>Changer le mot de passe</h1>

        @if (authService.mustChangePassword()) {
          <p class="hint">
            Le mot de passe qui vous a ete attribue doit etre remplace avant d'acceder a
            {{ appConfig.appName }}.
          </p>
        }

        @if (error()) {
          <div class="error" role="alert">{{ error() }}</div>
        }

        <form class="form" (ngSubmit)="submit()">
          <div class="form-field">
            <label for="current">Mot de passe actuel</label>
            <input id="current" class="input" type="password" name="current"
                   autocomplete="current-password" [(ngModel)]="currentPassword" required />
          </div>
          <div class="form-field">
            <label for="next">Nouveau mot de passe</label>
            <input id="next" class="input" type="password" name="next"
                   autocomplete="new-password" [(ngModel)]="newPassword" required />
            <small class="hint">{{ minLength }} caracteres minimum.</small>
          </div>
          <div class="form-field">
            <label for="confirm">Confirmer le nouveau mot de passe</label>
            <input id="confirm" class="input" type="password" name="confirm"
                   autocomplete="new-password" [(ngModel)]="confirmation" required />
          </div>
          <button class="btn btn-primary" type="submit" [disabled]="busy()">
            {{ busy() ? 'Enregistrement...' : 'Enregistrer' }}
          </button>
        </form>
      </div>
    </div>
  `,
  styles: [`
    .page {
      display: flex;
      align-items: center;
      justify-content: center;
      min-height: 100vh;
      background: var(--bg-primary);
      padding: 1rem;
    }

    .panel { width: 100%; max-width: 420px; display: flex; flex-direction: column; gap: 1.25rem; }
    h1 { font-size: 1.2rem; font-weight: 700; color: var(--text-primary); }
    .form { display: flex; flex-direction: column; gap: 0.9rem; }
    .hint { font-size: 0.78rem; color: var(--text-secondary); }

    .error {
      background: var(--danger-light);
      color: var(--danger-text);
      padding: 0.6rem 1rem;
      border-radius: var(--radius-sm);
      font-size: 0.82rem;
    }
  `]
})
export class SocleChangePasswordComponent {

  readonly authService = inject(AuthService);
  readonly appConfig = inject(APP_CONFIG);
  private readonly router = inject(Router);

  readonly minLength = MIN_LENGTH;

  currentPassword = '';
  newPassword = '';
  confirmation = '';

  readonly busy = signal(false);
  readonly error = signal('');

  async submit(): Promise<void> {
    if (this.busy()) {
      return;
    }
    if (this.newPassword !== this.confirmation) {
      this.error.set('Les deux saisies ne correspondent pas.');
      return;
    }
    if (this.newPassword.length < MIN_LENGTH) {
      this.error.set(`Le mot de passe doit contenir au moins ${MIN_LENGTH} caracteres.`);
      return;
    }

    this.error.set('');
    this.busy.set(true);
    try {
      await this.authService.changePassword(this.currentPassword, this.newPassword);
      await this.router.navigate(['/login']);
    } catch (cause: any) {
      this.error.set(cause?.status === 403
        ? 'Le mot de passe actuel est incorrect.'
        : 'Le changement de mot de passe a echoue.');
    } finally {
      this.busy.set(false);
    }
  }
}
