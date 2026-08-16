import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { API_URL, AUTH_API_URL } from './tokens';

/**
 * Joint le cookie de session aux appels vers l'API metier et le service d'authentification.
 *
 * L'identite de l'appelant tient entierement dans ce cookie, que le navigateur protege et que
 * le back fait valider aupres du service d'authentification. Aucun en-tete d'identite n'est
 * ajoute ici : un en-tete pose par le front serait falsifiable par n'importe quel client et ne
 * prouverait rien.
 */
export const credentialsInterceptor: HttpInterceptorFn = (request, next) => {
  const apiUrl = inject(API_URL, { optional: true });
  const authApiUrl = inject(AUTH_API_URL, { optional: true });

  const concernsOurBackend =
    (apiUrl != null && request.url.startsWith(apiUrl)) ||
    (authApiUrl != null && request.url.startsWith(authApiUrl));

  return next(concernsOurBackend ? request.clone({ withCredentials: true }) : request);
};

/**
 * Renvoie vers la page de connexion des que le back signale une session absente ou expiree.
 * Evite les ecrans vides ou les messages d'erreur techniques a l'expiration d'une session.
 */
export const sessionExpiredInterceptor: HttpInterceptorFn = (request, next) => {
  const router = inject(Router);
  const authApiUrl = inject(AUTH_API_URL, { optional: true });

  return next(request).pipe(
    catchError(error => {
      // La verification de session renvoie legitimement 401 : elle sert justement a savoir
      // si l'on est connecte. La rediriger provoquerait une boucle.
      const isSessionCheck = authApiUrl != null && request.url.includes(`${authApiUrl}/auth/`);
      if (error?.status === 401 && !isSessionCheck) {
        router.navigate(['/login']);
      }
      return throwError(() => error);
    })
  );
};
