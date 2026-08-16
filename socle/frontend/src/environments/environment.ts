/**
 * Environnement de developpement.
 *
 * En production les trois services sont derriere le meme domaine grace a Caddy :
 * les URL deviennent relatives, voir environment.production.ts.
 */
export const environment = {
  production: false,
  authApiUrl: 'http://localhost:8080/api',
  apiUrl: 'http://localhost:8081/api',
  appCode: 'demo'
};
