import { computed, inject, Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { Branding } from '../models/admin.model';
import { APP_CODE, APP_CONFIG, AUTH_API_URL } from './tokens';

/**
 * Apparence de l'application : nom, logo, couleurs.
 *
 * Les valeurs viennent du serveur, ce qui permet à un client de changer sa couleur ou son
 * logo depuis l'écran d'administration, sans redéploiement.
 *
 * `APP_CONFIG` reste le repli : il est compilé dans l'application et s'applique
 * immédiatement, le temps que la réponse arrive. Sans ce repli, l'écran de connexion
 * apparaîtrait quelques centaines de millisecondes aux couleurs par défaut avant de basculer.
 */
@Injectable({ providedIn: 'root' })
export class BrandingService {

  private readonly http = inject(HttpClient);
  private readonly authApiUrl = inject(AUTH_API_URL);
  private readonly appCode = inject(APP_CODE);
  private readonly appConfig = inject(APP_CONFIG);

  private readonly serveur = signal<Branding | null>(null);

  readonly branding = this.serveur.asReadonly();

  /** Nom affiché : celui du serveur s'il est connu, sinon celui compilé. */
  readonly nom = computed(() => this.serveur()?.nom ?? this.appConfig.appName);

  readonly sousTitre = computed(() =>
    this.serveur()?.sousTitre ?? this.appConfig.appSubtitle ?? '');

  readonly logo = computed(() => this.serveur()?.logo ?? this.appConfig.logoImage ?? null);

  readonly initiale = computed(() =>
    (this.serveur()?.nom ?? this.appConfig.logoIcon ?? this.appConfig.appName).charAt(0));

  readonly routeParDefaut = computed(() =>
    this.serveur()?.routeParDefaut ?? this.appConfig.defaultRoute);

  /**
   * Charge l'apparence et l'applique. Appelé au démarrage, avant l'affichage de la connexion.
   * Un échec est sans conséquence visible : les valeurs compilées restent en place.
   */
  async charger(): Promise<void> {
    try {
      const branding = await firstValueFrom(
        this.http.get<Branding>(`${this.authApiUrl}/auth/${this.appCode}/branding`)
      );
      this.serveur.set(branding);
      this.appliquer(branding);
    } catch {
      // Le service d'authentification est injoignable : l'apparence compilée suffit à
      // afficher la page, et le message d'erreur viendra de la tentative de connexion.
    }
  }

  /**
   * Écrit les couleurs dans les variables CSS du document.
   *
   * Les surcharges portent sur `:root` et non sur `[data-theme]`, afin de s'appliquer aux
   * deux thèmes. Une application qui veut des accents distincts en clair et en sombre les
   * définit dans son `styles.css` — les valeurs servies ne sont alors plus prioritaires.
   */
  appliquer(branding: Branding): void {
    const racine = document.documentElement;
    racine.style.setProperty('--accent', branding.couleurAccent);
    racine.style.setProperty('--accent-hover', branding.couleurAccentSurvol);
    racine.style.setProperty('--accent-light', branding.couleurAccentClair);
  }
}
