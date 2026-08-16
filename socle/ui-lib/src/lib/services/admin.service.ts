import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import {
  Branding,
  ConfigurationAdmin,
  ConnexionConfig,
  UtilisateurAdmin
} from '../models/admin.model';
import { APP_CODE, AUTH_API_URL } from './tokens';

/** Corps envoyés à l'API d'administration. */
export interface MajApparence {
  nom: string;
  sousTitre: string | null;
  logo: string | null;
  couleurAccent: string;
  couleurAccentSurvol: string;
  couleurAccentClair: string;
  routeParDefaut: string;
}

export interface MajConnexion {
  localActif: boolean;
  ssoActif: boolean;
  urlEmetteur: string | null;
  clientId: string | null;
  /** Laisser vide pour conserver le secret enregistré. */
  clientSecret: string | null;
  uriRedirection: string | null;
  creationAutomatique: boolean;
}

export interface CreationUtilisateur {
  email: string;
  prenom: string | null;
  nom: string | null;
  /** Vide pour un compte en SSO seul. Sinon 12 caractères minimum. */
  motDePasse: string | null;
  droits: number[];
}

export interface MajUtilisateur {
  prenom: string | null;
  nom: string | null;
  actif: boolean;
  droits: number[];
}

/**
 * Appels de l'écran d'administration.
 *
 * Chaque endpoint exige une session valide sur l'application et le droit `ADMIN`. Le contrôle
 * est fait côté serveur : masquer l'écran d'administration dans le menu ne protège rien.
 */
@Injectable({ providedIn: 'root' })
export class AdminService {

  private readonly http = inject(HttpClient);
  private readonly authApiUrl = inject(AUTH_API_URL);
  private readonly appCode = inject(APP_CODE);

  private url(suffix: string): string {
    return `${this.authApiUrl}/admin/${this.appCode}/${suffix}`;
  }

  /** Tout ce dont l'écran a besoin, en une requête. */
  configuration(): Promise<ConfigurationAdmin> {
    return firstValueFrom(this.http.get<ConfigurationAdmin>(this.url('configuration')));
  }

  majApparence(demande: MajApparence): Promise<Branding> {
    return firstValueFrom(this.http.put<Branding>(this.url('apparence'), demande));
  }

  majConnexion(demande: MajConnexion): Promise<ConnexionConfig> {
    return firstValueFrom(this.http.put<ConnexionConfig>(this.url('connexion'), demande));
  }

  creerUtilisateur(demande: CreationUtilisateur): Promise<UtilisateurAdmin> {
    return firstValueFrom(this.http.post<UtilisateurAdmin>(this.url('utilisateurs'), demande));
  }

  majUtilisateur(id: number, demande: MajUtilisateur): Promise<UtilisateurAdmin> {
    return firstValueFrom(
      this.http.put<UtilisateurAdmin>(this.url(`utilisateurs/${id}`), demande));
  }

  reinitialiserMotDePasse(id: number, motDePasse: string): Promise<void> {
    return firstValueFrom(
      this.http.post<void>(this.url(`utilisateurs/${id}/mot-de-passe`), { motDePasse }));
  }
}
