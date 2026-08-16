import { InjectionToken } from '@angular/core';
import { AppConfig } from '../models/nav.model';

/** URL de base du service d'authentification, ex. `http://localhost:8080/api`. */
export const AUTH_API_URL = new InjectionToken<string>('AUTH_API_URL');

/** URL de base de l'API metier, ex. `http://localhost:8081/api`. */
export const API_URL = new InjectionToken<string>('API_URL');

/**
 * Code de l'application courante, ex. `suivi-chantier`.
 * Il doit correspondre au code enregistre dans le service d'authentification.
 */
export const APP_CODE = new InjectionToken<string>('APP_CODE');

/** Route rejointe apres connexion. */
export const DEFAULT_ROUTE = new InjectionToken<string>('DEFAULT_ROUTE', {
  providedIn: 'root',
  factory: () => '/tableau-de-bord'
});

/** Configuration de l'application : logo, nom, navigation. */
export const APP_CONFIG = new InjectionToken<AppConfig>('APP_CONFIG');
