import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { AuthProviders } from '../../models/user.model';
import { AuthService } from '../../services/auth.service';
import { BrandingService } from '../../services/branding.service';
import { ThemeService } from '../../services/theme.service';
import { APP_CONFIG } from '../../services/tokens';

/**
 * Page de connexion.
 *
 * Elle ne decide de rien : elle interroge le service d'authentification, qui repond quels modes
 * sont actifs pour cette application, et affiche ce qui correspond. La meme page sert donc a une
 * application en mot de passe seul, en SSO seul, ou avec les deux, sans configuration cote front.
 */
@Component({
  selector: 'socle-login',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="login-page">
      <div class="login-card">

        <div class="login-logo">
          @if (branding.logo()) {
            <img class="logo-image" [src]="branding.logo()" [alt]="branding.nom()" />
          } @else {
            <span class="logo-icon">{{ branding.initiale() }}</span>
            <h1>{{ branding.nom() }}</h1>
          }
          @if (branding.sousTitre()) {
            <p class="login-subtitle">{{ branding.sousTitre() }}</p>
          }
        </div>

        @if (error()) {
          <div class="login-error" role="alert">{{ error() }}</div>
        }

        @if (loadingProviders()) {
          <p class="login-loading">Chargement...</p>
        } @else {

          @if (providers().LOCAL) {
            <form class="login-form" (ngSubmit)="submitLocal()">
              <div class="form-field">
                <label for="login-email">Adresse e-mail</label>
                <input
                  id="login-email"
                  class="input"
                  type="email"
                  name="email"
                  autocomplete="username"
                  [(ngModel)]="email"
                  required />
              </div>
              <div class="form-field">
                <label for="login-password">Mot de passe</label>
                <input
                  id="login-password"
                  class="input"
                  type="password"
                  name="password"
                  autocomplete="current-password"
                  [(ngModel)]="password"
                  required />
              </div>
              <button class="btn btn-primary btn-block" type="submit" [disabled]="busy()">
                {{ busy() ? 'Connexion...' : 'Se connecter' }}
              </button>
            </form>
          }

          @if (providers().LOCAL && providers().OIDC) {
            <div class="divider"><span>ou</span></div>
          }

          @if (providers().OIDC) {
            <button class="btn-sso" type="button" (click)="submitSso()" [disabled]="busy()">
              <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2">
                <rect x="3" y="11" width="18" height="11" rx="2" ry="2" />
                <path d="M7 11V7a5 5 0 0 1 10 0v4" />
              </svg>
              Connexion avec le compte de l'entreprise
            </button>
          }

          @if (!providers().LOCAL && !providers().OIDC) {
            <p class="login-loading">Aucun mode de connexion n'est active pour cette application.</p>
          }
        }

        <button class="theme-btn" type="button" (click)="themeService.toggle()">
          {{ themeService.theme() === 'light' ? 'Mode sombre' : 'Mode clair' }}
        </button>
      </div>
    </div>
  `,
  styles: [`
    .login-page {
      display: flex;
      align-items: center;
      justify-content: center;
      min-height: 100vh;
      background: var(--bg-primary);
      padding: 1rem;
    }

    .login-card {
      width: 100%;
      max-width: 400px;
      background: var(--bg-secondary);
      border: 1px solid var(--border-color);
      border-radius: var(--radius-lg);
      padding: 2.5rem 2rem;
      box-shadow: var(--shadow-lg);
      display: flex;
      flex-direction: column;
      gap: 1.5rem;
    }

    .login-logo {
      text-align: center;
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 0.5rem;
    }

    .logo-icon {
      width: 52px;
      height: 52px;
      background: var(--accent);
      color: var(--accent-text);
      border-radius: var(--radius-md);
      display: flex;
      align-items: center;
      justify-content: center;
      font-weight: 800;
      font-size: 1.6rem;
    }

    .logo-image { max-width: 280px; max-height: 90px; object-fit: contain; }

    .login-logo h1 { font-size: 1.4rem; font-weight: 700; color: var(--text-primary); }
    .login-subtitle { font-size: 0.85rem; color: var(--text-secondary); }

    .login-error {
      background: var(--danger-light);
      color: var(--danger-text);
      padding: 0.6rem 1rem;
      border-radius: var(--radius-sm);
      font-size: 0.82rem;
    }

    .login-loading { font-size: 0.82rem; color: var(--text-tertiary); text-align: center; }

    .login-form { display: flex; flex-direction: column; gap: 0.9rem; }

    .btn-block { width: 100%; justify-content: center; padding: 0.7rem 1rem; font-size: 0.9rem; }

    .btn-sso {
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 0.6rem;
      width: 100%;
      padding: 0.7rem 1rem;
      background: var(--bg-tertiary);
      color: var(--text-primary);
      border: 1px solid var(--border-color);
      border-radius: var(--radius-sm);
      font-size: 0.9rem;
      font-weight: 600;
      cursor: pointer;
      transition: background 0.15s;
    }

    .btn-sso:hover { background: var(--bg-hover); }
    .btn-sso:disabled { opacity: 0.5; cursor: default; }

    .theme-btn {
      background: none;
      border: none;
      color: var(--text-tertiary);
      font-size: 0.75rem;
      text-align: center;
      cursor: pointer;
    }

    .theme-btn:hover { color: var(--text-primary); }
  `]
})
export class SocleLoginComponent implements OnInit {

  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  readonly themeService = inject(ThemeService);
  readonly appConfig = inject(APP_CONFIG);
  readonly branding = inject(BrandingService);

  email = '';
  password = '';

  readonly providers = signal<AuthProviders>({});
  readonly loadingProviders = signal(true);
  readonly busy = signal(false);
  readonly error = signal('');

  async ngOnInit(): Promise<void> {
    if (this.route.snapshot.queryParamMap.get('error') === 'sso') {
      this.error.set('La connexion par SSO a echoue. Contactez votre administrateur.');
    }

    // Charge nom, logo et couleurs avant tout : la page de connexion doit s'afficher aux
    // couleurs du client, pas a celles compilees par defaut.
    await this.branding.charger();

    if (await this.authService.checkSession()) {
      await this.router.navigate([this.branding.routeParDefaut()]);
      return;
    }

    try {
      this.providers.set(await this.authService.getProviders());
    } catch {
      this.error.set('Le service d\'authentification est injoignable.');
    } finally {
      this.loadingProviders.set(false);
    }
  }

  async submitLocal(): Promise<void> {
    if (this.busy()) {
      return;
    }
    this.error.set('');
    this.busy.set(true);
    try {
      const session = await this.authService.loginLocal(this.email, this.password);
      const target = session.mustChangePassword
        ? '/changer-mot-de-passe'
        : this.branding.routeParDefaut();
      await this.router.navigate([target]);
    } catch (cause: any) {
      // Le detail de l'echec reste cote serveur : indiquer si le compte existe renseignerait
      // un attaquant sur les identifiants valides.
      this.error.set(cause?.status === 429
        ? 'Trop de tentatives. Reessayez dans quelques minutes.'
        : 'Adresse e-mail ou mot de passe incorrect.');
    } finally {
      this.busy.set(false);
    }
  }

  async submitSso(): Promise<void> {
    this.error.set('');
    this.busy.set(true);
    try {
      await this.authService.loginWithSso();
    } catch {
      this.error.set('Impossible de joindre le service d\'authentification.');
      this.busy.set(false);
    }
  }
}
