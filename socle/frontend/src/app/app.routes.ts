import { Routes } from '@angular/router';
import {
  SocleAdminComponent,
  SocleChangePasswordComponent,
  SocleLayoutComponent,
  SocleLoginComponent,
  authGuard,
  rightGuard
} from '@drictranberd/socle-ui';

/**
 * Arborescence des routes.
 *
 * Les ecrans metier sont enfants du layout et proteges par authGuard. La page de connexion
 * et le changement de mot de passe restent en dehors : ils doivent etre atteignables sans
 * session valide.
 */
export const routes: Routes = [
  {
    path: 'login',
    component: SocleLoginComponent
  },
  {
    path: 'changer-mot-de-passe',
    component: SocleChangePasswordComponent
  },
  {
    path: '',
    component: SocleLayoutComponent,
    canActivate: [authGuard],
    children: [
      { path: '', redirectTo: 'clients', pathMatch: 'full' },
      {
        path: 'clients',
        loadComponent: () =>
          import('./clients/clients.component').then(m => m.ClientsComponent)
      },
      {
        // Utilisateurs, droits par module, modes de connexion, apparence.
        // Le garde masque l'ecran ; c'est le serveur qui refuse reellement les appels
        // a qui n'a pas le droit ADMIN.
        path: 'administration',
        component: SocleAdminComponent,
        canActivate: [rightGuard('USERS_READ')]
      }
      // Ajouter ici les autres ecrans, en chargement differe pour ne pas alourdir
      // le fichier initial telecharge par le navigateur.
    ]
  },
  { path: '**', redirectTo: 'login' }
];
