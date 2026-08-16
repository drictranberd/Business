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
            icon: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="20" height="20"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/></svg>',
            requiredRight: 'CLIENTS_LIRE'
          },
          {
            label: 'Administration',
            route: '/administration',
            icon: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="20" height="20"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06A1.65 1.65 0 0 0 9 4.6a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>',
            requiredRight: 'USERS_READ'
          }
          // Ajouter ici les autres ecrans. Une entree portant requiredRight
          // n'apparait que pour les utilisateurs detenant ce droit.
        ]
      }
    }
  ]
};
