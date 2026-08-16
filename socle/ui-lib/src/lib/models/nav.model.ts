/** Entree de la barre de navigation laterale. */
export interface NavItem {
  /** Texte affiche. */
  label: string;
  /** Route Angular, ex. `/tableau-de-bord`. */
  route: string;
  /** SVG en ligne, `viewBox="0 0 24 24"`, taille 20. */
  icon: string;
  /**
   * Compteur affiche en pastille. C'est une fonction pour rester reactif :
   * passer un signal, ex. `badgeCount: () => service.enRetard()`.
   */
  badgeCount?: () => number;
  /** Code de droit requis. L'entree est masquee si l'utilisateur ne l'a pas. */
  requiredRight?: string;
}

/** Configuration de l'application, fournie via le jeton `APP_CONFIG`. */
export interface AppConfig {
  /** Lettre affichee dans la pastille du logo, utilisee si aucune image n'est fournie. */
  logoIcon?: string;
  /** Image de logo, en URL ou en donnees encodees. Prioritaire sur `logoIcon`. */
  logoImage?: string;
  /** Nom de l'application, affiche dans la barre laterale et sur la page de connexion. */
  appName: string;
  /** Sous-titre affiche sur la page de connexion. */
  appSubtitle?: string;
  /** Route rejointe apres connexion. */
  defaultRoute: string;
  /** Entrees de la navigation laterale. */
  navItems: NavItem[];
}
