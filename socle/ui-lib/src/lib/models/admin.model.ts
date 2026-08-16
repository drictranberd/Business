/**
 * Apparence de l'application, servie par auth-service **sans authentification** :
 * la page de connexion doit s'afficher aux couleurs du client avant toute session.
 */
export interface Branding {
  code: string;
  nom: string;
  sousTitre: string | null;
  /** URL ou image encodée en données. Vide : la première lettre du nom est utilisée. */
  logo: string | null;
  couleurAccent: string;
  couleurAccentSurvol: string;
  couleurAccentClair: string;
  routeParDefaut: string;
}

/** Portée d'un droit. Seul `BACK` protège réellement une opération. */
export type PorteeDroit = 'FRONT' | 'BACK';

export interface Droit {
  id: number;
  code: string;
  libelle: string;
  portee: PorteeDroit;
  /** Faux quand le code ne déclare plus ce droit : il reste attribué mais sans effet. */
  actif: boolean;
}

/**
 * Module d'une application : une application sur mesure déployée chez le client.
 * Déclaré par le back métier concerné, jamais saisi — d'où l'absence d'écran de création.
 */
export interface Module {
  id: number;
  code: string;
  libelle: string;
  icone: string | null;
  route: string | null;
  position: number;
  /** Fourni par le socle, ex. le module d'administration. */
  systeme: boolean;
  actif: boolean;
  droits: Droit[];
}

export interface UtilisateurAdmin {
  id: number;
  email: string;
  prenom: string | null;
  nom: string | null;
  motDePasseDefini: boolean;
  doitChangerMotDePasse: boolean;
  actif: boolean;
  derniereConnexion: string | null;
  /** Identifiants des droits attribués, tous modules confondus. */
  droits: number[];
}

/** Configuration des modes de connexion. Le secret client n'est jamais renvoyé. */
export interface ConnexionConfig {
  localActif: boolean;
  ssoActif: boolean;
  urlEmetteur: string | null;
  clientId: string | null;
  secretDefini: boolean;
  uriRedirection: string | null;
  creationAutomatique: boolean;
}

export interface ConfigurationAdmin {
  apparence: Branding;
  connexion: ConnexionConfig;
  modules: Module[];
  utilisateurs: UtilisateurAdmin[];
}
