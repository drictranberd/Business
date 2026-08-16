/**
 * Environnement de production.
 *
 * Les URL sont relatives et identiques : le front, l'API et l'authentification sont servis
 * par Caddy sous le meme domaine. C'est Caddy qui aiguille selon le chemin :
 *
 *   /api/auth/*     et  /api/oauth2/*   ->  auth-service
 *   /api/*          (le reste)          ->  API metier
 *
 * Cette origine unique evite toute configuration CORS et permet au cookie de session
 * de circuler sans domaine partage.
 *
 * appCode est remplace au moment de la construction :
 *   sed -i "s/__APP_CODE__/$APP_CODE/" src/environments/environment.production.ts
 */
export const environment = {
  production: true,
  authApiUrl: '/api',
  apiUrl: '/api',
  appCode: '__APP_CODE__'
};
