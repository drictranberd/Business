import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

/**
 * Bloque l'acces aux routes protegees tant qu'aucune session valide n'est etablie.
 *
 * Ce controle sert le confort de navigation, pas la securite : c'est le back qui refuse
 * les donnees a un appelant non authentifie. Un garde cote front ne protege rien seul.
 */
export const authGuard: CanActivateFn = async () => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (authService.isAuthenticated()) {
    return true;
  }

  const connected = await authService.checkSession();
  if (!connected) {
    return router.createUrlTree(['/login']);
  }

  // Un mot de passe attribue par un administrateur doit etre remplace avant tout usage.
  if (authService.mustChangePassword()) {
    return router.createUrlTree(['/changer-mot-de-passe']);
  }
  return true;
};

/** Exige un droit precis en plus de la connexion. */
export function rightGuard(requiredRight: string): CanActivateFn {
  return async () => {
    const authService = inject(AuthService);
    const router = inject(Router);

    if (!authService.isAuthenticated() && !(await authService.checkSession())) {
      return router.createUrlTree(['/login']);
    }
    return authService.hasRight(requiredRight) ? true : router.createUrlTree(['/interdit']);
  };
}
