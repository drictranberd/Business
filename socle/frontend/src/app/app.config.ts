import { ApplicationConfig, provideBrowserGlobalErrorListeners, provideZonelessChangeDetection } from '@angular/core';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import {
  API_URL,
  APP_CODE,
  APP_CONFIG,
  AUTH_API_URL,
  DEFAULT_ROUTE,
  credentialsInterceptor,
  sessionExpiredInterceptor
} from '@drictranberd/socle-ui';

import { routes } from './app.routes';
import { environment } from '../environments/environment';

/**
 * Configuration de l'application.
 *
 * Les quatre jetons ci-dessous sont les seuls reglages obligatoires : la librairie
 * @socle/ui se charge du reste (connexion, session, theme, ossature).
 */
export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideZonelessChangeDetection(),
    provideRouter(routes, withComponentInputBinding()),
    provideHttpClient(
      withFetch(),
      // credentialsInterceptor joint le cookie de session aux appels vers nos serveurs.
      // sessionExpiredInterceptor renvoie vers la connexion quand la session a expire.
      withInterceptors([credentialsInterceptor, sessionExpiredInterceptor])
    ),

    { provide: AUTH_API_URL, useValue: environment.authApiUrl },
    { provide: API_URL, useValue: environment.apiUrl },
    { provide: APP_CODE, useValue: environment.appCode },
    { provide: DEFAULT_ROUTE, useValue: '/clients' },

    {
      provide: APP_CONFIG,
      useValue: {
        logoIcon: 'S',
        appName: 'Mon application',
        appSubtitle: 'Sous-titre affiche sur la page de connexion',
        defaultRoute: '/clients',
        navItems: [
          {
            label: 'Clients',
            route: '/clients',
            icon: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="20" height="20"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/></svg>'
          }
          // Ajouter ici les autres ecrans. Une entree portant requiredRight
          // n'apparait que pour les utilisateurs detenant ce droit.
        ]
      }
    }
  ]
};
