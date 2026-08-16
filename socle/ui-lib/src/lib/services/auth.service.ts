import { computed, inject, Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AppUser, AuthProviders, UserSession } from '../models/user.model';
import { APP_CODE, AUTH_API_URL, DEFAULT_ROUTE } from './tokens';

/**
 * Etat d'authentification de l'application.
 *
 * L'identite n'est jamais deduite cote front : elle provient toujours du service
 * d'authentification, qui valide le cookie de session. Le front ne fait que l'afficher.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {

  private readonly authApiUrl = inject(AUTH_API_URL);
  private readonly appCode = inject(APP_CODE);
  private readonly defaultRoute = inject(DEFAULT_ROUTE);
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly user = signal<UserSession | null>(null);
  private readonly loading = signal(true);

  readonly currentUser = this.user.asReadonly();
  readonly isLoading = this.loading.asReadonly();
  readonly isAuthenticated = computed(() => this.user() !== null);

  readonly fullName = computed(() => {
    const session = this.user();
    if (!session) {
      return '';
    }
    const name = `${session.firstName ?? ''} ${session.lastName ?? ''}`.trim();
    return name || session.email;
  });

  readonly initials = computed(() => {
    const session = this.user();
    if (!session) {
      return '';
    }
    const first = session.firstName?.charAt(0) ?? '';
    const last = session.lastName?.charAt(0) ?? '';
    const initials = `${first}${last}`.trim();
    return (initials || session.email.charAt(0)).toUpperCase();
  });

  /** Vrai quand l'utilisateur doit remplacer le mot de passe qui lui a ete attribue. */
  readonly mustChangePassword = computed(() => this.user()?.mustChangePassword === true);

  private authUrl(suffix: string): string {
    return `${this.authApiUrl}/auth/${this.appCode}/${suffix}`;
  }

  private oauthUrl(suffix: string): string {
    return `${this.authApiUrl}/oauth2/${this.appCode}/${suffix}`;
  }

  /** Interroge le service d'authentification pour savoir si une session valide existe. */
  async checkSession(): Promise<boolean> {
    try {
      const session = await firstValueFrom(
        this.http.get<UserSession>(this.authUrl('is-connected'), { withCredentials: true })
      );
      this.user.set(session);
      return true;
    } catch {
      this.user.set(null);
      return false;
    } finally {
      this.loading.set(false);
    }
  }

  /**
   * Modes de connexion actifs pour cette application.
   * C'est ce qui permet a la page de connexion de s'adapter sans configuration cote front.
   */
  async getProviders(): Promise<AuthProviders> {
    return await firstValueFrom(
      this.http.get<AuthProviders>(this.oauthUrl('config'), { withCredentials: true })
    );
  }

  /** Connexion par identifiant et mot de passe. */
  async loginLocal(email: string, password: string): Promise<UserSession> {
    const session = await firstValueFrom(
      this.http.post<UserSession>(this.authUrl('login'), { email, password }, { withCredentials: true })
    );
    this.user.set(session);
    return session;
  }

  /** Connexion par le fournisseur d'identite : le navigateur quitte l'application. */
  async loginWithSso(): Promise<void> {
    await this.setRedirectAfterLogin(window.location.origin + this.defaultRoute);
    const providers = await this.getProviders();
    const ssoUrl = providers.OIDC;
    if (!ssoUrl) {
      throw new Error('La connexion par SSO n\'est pas activee sur cette application.');
    }
    window.location.href = ssoUrl;
  }

  /**
   * Change le mot de passe. Toutes les sessions sont ensuite revoquees cote serveur,
   * y compris celle en cours : il faut se reconnecter.
   */
  async changePassword(currentPassword: string, newPassword: string): Promise<void> {
    await firstValueFrom(
      this.http.post(this.authUrl('change-password'),
        { currentPassword, newPassword },
        { withCredentials: true })
    );
    this.user.set(null);
  }

  /** Liste les utilisateurs de l'application. Requiert le droit `USERS_READ`. */
  async listUsers(): Promise<AppUser[]> {
    const users = await firstValueFrom(
      this.http.get<AppUser[]>(this.authUrl('users'), { withCredentials: true })
    );
    return users ?? [];
  }

  logout(): void {
    this.http.post(this.authUrl('disconnect'), {}, { withCredentials: true })
      .subscribe({
        // La session locale est effacee dans les deux cas : si le serveur est injoignable,
        // laisser l'utilisateur sur un ecran connecte serait trompeur.
        next: () => this.clearAndRedirect(),
        error: () => this.clearAndRedirect()
      });
  }

  hasRight(code: string): boolean {
    const session = this.user();
    return session ? session.frontRightsCodes.includes(code) : false;
  }

  private async setRedirectAfterLogin(url: string): Promise<void> {
    await firstValueFrom(
      this.http.post(this.authUrl('redirect-to-after-login'), { url }, { withCredentials: true })
    );
  }

  private clearAndRedirect(): void {
    this.user.set(null);
    this.router.navigate(['/login']);
  }
}
