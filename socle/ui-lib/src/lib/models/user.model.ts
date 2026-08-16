/**
 * Identite de l'utilisateur connecte.
 * Ce contrat correspond exactement a `UserSessionResponse` cote auth-service.
 */
export interface UserSession {
  email: string;
  firstName: string | null;
  lastName: string | null;
  /** `LOCAL` ou `OIDC`. */
  identityProvider: string;
  /** Droits interpretes par le front pour afficher ou masquer des ecrans. */
  frontRightsCodes: string[];
  /** Droits interpretes par le back. Presents ici a titre informatif uniquement. */
  backRightsCodes: string[];
  /** Vrai tant que l'utilisateur n'a pas remplace le mot de passe qui lui a ete attribue. */
  mustChangePassword: boolean;
}

/** Utilisateur d'une application, tel qu'affiche dans un ecran d'administration. */
export interface AppUser {
  email: string;
  displayName: string;
  /** `LOCAL` si un mot de passe est defini, `SSO` sinon. */
  source: string;
  active: boolean;
}

/**
 * Modes de connexion proposes par l'application, renvoyes par `GET /api/oauth2/{app}/config`.
 *
 * - `LOCAL` vaut `enabled` : le front affiche le formulaire identifiant / mot de passe.
 * - `OIDC` contient l'URL vers laquelle envoyer le navigateur pour la connexion SSO.
 *
 * Les deux peuvent etre presents, ou un seul. La page de connexion s'adapte a ce contenu :
 * aucun mode n'est code en dur cote front.
 */
export type AuthProviders = Partial<Record<'LOCAL' | 'OIDC', string>>;
