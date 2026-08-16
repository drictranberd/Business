import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  ConfigurationAdmin,
  ConnexionConfig,
  Module,
  UtilisateurAdmin
} from '../../models/admin.model';
import { AdminService } from '../../services/admin.service';
import { BrandingService } from '../../services/branding.service';
import { AuthService } from '../../services/auth.service';

type Onglet = 'utilisateurs' | 'connexion' | 'apparence';

/**
 * Écran d'administration de l'application.
 *
 * Trois volets : les utilisateurs et leurs droits par module, les modes de connexion, et
 * l'apparence.
 *
 * Les modules et leurs droits ne sont pas modifiables ici : ils sont déclarés par le code des
 * back métier et poussés au démarrage. L'administration attribue, elle n'invente pas — un
 * droit qui ne correspondrait à aucun `@PreAuthorize` ne protégerait rien.
 */
@Component({
  selector: 'socle-admin',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="page-header">
      <h1>Administration</h1>
      <div class="view-toggle">
        <button class="view-btn" type="button"
                [class.active]="onglet() === 'utilisateurs'"
                (click)="onglet.set('utilisateurs')">Utilisateurs</button>
        <button class="view-btn" type="button"
                [class.active]="onglet() === 'connexion'"
                (click)="onglet.set('connexion')">Connexion</button>
        <button class="view-btn" type="button"
                [class.active]="onglet() === 'apparence'"
                (click)="onglet.set('apparence')">Apparence</button>
      </div>
    </div>

    @if (message()) {
      <div class="alert-banner" role="status">{{ message() }}</div>
    }
    @if (erreur()) {
      <div class="alert-banner erreur" role="alert">{{ erreur() }}</div>
    }

    @if (chargement()) {
      <div class="card"><p class="empty-state">Chargement...</p></div>
    } @else {

      <!-- ============================ UTILISATEURS ============================ -->
      @if (onglet() === 'utilisateurs') {
        <div class="deux-colonnes">

          <div class="card">
            <div class="section-header">
              <h2>Utilisateurs</h2>
              <button class="btn btn-primary" type="button" (click)="ouvrirCreation()">
                Nouveau
              </button>
            </div>

            <div class="table-wrapper">
              <table class="data-table">
                <thead>
                  <tr>
                    <th>Adresse</th>
                    <th>Nom</th>
                    <th>Connexion</th>
                    <th>État</th>
                  </tr>
                </thead>
                <tbody>
                  @for (u of utilisateurs(); track u.id) {
                    <tr class="ligne" [class.selectionnee]="selection()?.id === u.id"
                        (click)="selectionner(u)">
                      <td>{{ u.email }}</td>
                      <td>{{ nomComplet(u) }}</td>
                      <td>
                        <span class="badge badge-muted">
                          {{ u.motDePasseDefini ? 'Mot de passe' : 'SSO' }}
                        </span>
                      </td>
                      <td>
                        <span class="badge" [class.badge-success]="u.actif"
                              [class.badge-danger]="!u.actif">
                          {{ u.actif ? 'Actif' : 'Désactivé' }}
                        </span>
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          </div>

          <!-- Droits de l'utilisateur sélectionné -->
          <div class="card">
            @if (!selection()) {
              <p class="empty-state">Sélectionner un utilisateur pour gérer ses droits.</p>
            } @else {
              <div class="section-header">
                <h2>{{ selection()!.email }}</h2>
                <button class="btn btn-primary" type="button"
                        [disabled]="occupe()" (click)="enregistrerUtilisateur()">
                  Enregistrer
                </button>
              </div>

              <div class="form-grid">
                <div class="form-field">
                  <label for="prenom">Prénom</label>
                  <input id="prenom" class="input" [(ngModel)]="prenom" name="prenom" />
                </div>
                <div class="form-field">
                  <label for="nom">Nom</label>
                  <input id="nom" class="input" [(ngModel)]="nom" name="nom" />
                </div>
              </div>

              <label class="case">
                <input type="checkbox" [(ngModel)]="actif" name="actif" />
                Compte actif
                <small class="aide">
                  Désactiver révoque immédiatement les sessions ouvertes.
                </small>
              </label>

              <div class="divider"><span>Droits par module</span></div>

              @for (module of modulesAvecDroits(); track module.id) {
                <div class="module">
                  <div class="module-entete">
                    <span class="module-titre">{{ module.libelle }}</span>
                    <div class="module-actions">
                      <button class="btn-link" type="button"
                              (click)="toutCocher(module, true)">tout</button>
                      <button class="btn-link" type="button"
                              (click)="toutCocher(module, false)">aucun</button>
                    </div>
                  </div>
                  @for (droit of module.droits; track droit.id) {
                    <label class="case droit" [class.inactif]="!droit.actif">
                      <input type="checkbox"
                             [checked]="droitsSelectionnes().has(droit.id)"
                             (change)="basculerDroit(droit.id)" />
                      <span class="droit-libelle">{{ droit.libelle }}</span>
                      <code class="droit-code">{{ droit.code }}</code>
                      <span class="badge"
                            [class.badge-accent]="droit.portee === 'BACK'"
                            [class.badge-muted]="droit.portee === 'FRONT'">
                        {{ droit.portee === 'BACK' ? 'protège' : 'affichage' }}
                      </span>
                      @if (!droit.actif) {
                        <span class="badge badge-warning">retiré du code</span>
                      }
                    </label>
                  }
                </div>
              }

              <div class="divider"><span>Mot de passe</span></div>
              <div class="ligne-action">
                <input class="input" type="password" placeholder="Nouveau mot de passe"
                       [(ngModel)]="nouveauMotDePasse" name="mdp" />
                <button class="btn btn-secondary" type="button"
                        [disabled]="occupe()" (click)="reinitialiser()">
                  Réinitialiser
                </button>
              </div>
              <small class="aide">
                12 caractères minimum. L'utilisateur devra le remplacer à sa prochaine
                connexion, et ses sessions en cours sont révoquées.
              </small>
            }
          </div>
        </div>
      }

      <!-- ============================ CONNEXION ============================ -->
      @if (onglet() === 'connexion') {
        <div class="card colonne">
          <div class="section-header">
            <h2>Modes de connexion</h2>
            <button class="btn btn-primary" type="button"
                    [disabled]="occupe()" (click)="enregistrerConnexion()">Enregistrer</button>
          </div>

          <label class="case">
            <input type="checkbox" [(ngModel)]="localActif" name="localActif" />
            Identifiant et mot de passe
          </label>

          <label class="case">
            <input type="checkbox" [(ngModel)]="ssoActif" name="ssoActif" />
            Compte de l'entreprise (OpenID Connect)
          </label>

          <small class="aide">
            Au moins un mode doit rester actif, sinon plus personne ne peut se connecter.
          </small>

          @if (ssoActif) {
            <div class="divider"><span>Fournisseur d'identité</span></div>

            <div class="form-field">
              <label for="emetteur">URL de l'émetteur</label>
              <input id="emetteur" class="input" [(ngModel)]="urlEmetteur" name="emetteur"
                     placeholder="https://login.microsoftonline.com/&lt;tenant&gt;/v2.0" />
              <small class="aide">
                Les points d'entrée sont découverts sur
                <code>/.well-known/openid-configuration</code> : rien d'autre à saisir.
              </small>
            </div>

            <div class="form-grid">
              <div class="form-field">
                <label for="clientId">Identifiant client</label>
                <input id="clientId" class="input" [(ngModel)]="clientId" name="clientId" />
              </div>
              <div class="form-field">
                <label for="secret">Secret client</label>
                <input id="secret" class="input" type="password" [(ngModel)]="clientSecret"
                       name="secret"
                       [placeholder]="secretDefini() ? 'Inchangé' : 'À renseigner'" />
                <small class="aide">
                  Laisser vide conserve le secret enregistré. Il n'est jamais réaffiché.
                </small>
              </div>
            </div>

            <div class="form-field">
              <label for="redirection">URI de redirection</label>
              <input id="redirection" class="input" [(ngModel)]="uriRedirection"
                     name="redirection" />
              <small class="aide">
                À déclarer à l'identique chez le fournisseur, au caractère près.
              </small>
            </div>

            <label class="case">
              <input type="checkbox" [(ngModel)]="creationAutomatique" name="auto" />
              Créer le compte à la première connexion
              <small class="aide">
                Sans cette option, seules les personnes déjà enregistrées ici peuvent entrer,
                même si le fournisseur les authentifie.
              </small>
            </label>
          }
        </div>
      }

      <!-- ============================ APPARENCE ============================ -->
      @if (onglet() === 'apparence') {
        <div class="card colonne">
          <div class="section-header">
            <h2>Apparence</h2>
            <button class="btn btn-primary" type="button"
                    [disabled]="occupe()" (click)="enregistrerApparence()">Enregistrer</button>
          </div>

          <div class="form-grid">
            <div class="form-field">
              <label for="appNom">Nom de l'application</label>
              <input id="appNom" class="input" [(ngModel)]="appNom" name="appNom" />
            </div>
            <div class="form-field">
              <label for="appSousTitre">Sous-titre</label>
              <input id="appSousTitre" class="input" [(ngModel)]="appSousTitre"
                     name="appSousTitre" />
            </div>
          </div>

          <div class="form-field">
            <label for="appLogo">Logo</label>
            <input id="appLogo" class="input" [(ngModel)]="appLogo" name="appLogo"
                   placeholder="https://... ou data:image/png;base64,..." />
            <small class="aide">
              Vide : la première lettre du nom sert de logo.
            </small>
          </div>

          <div class="form-field">
            <label for="appRoute">Écran d'accueil</label>
            <input id="appRoute" class="input" [(ngModel)]="appRoute" name="appRoute"
                   placeholder="/clients" />
          </div>

          <div class="divider"><span>Couleurs</span></div>

          <div class="couleurs">
            <label class="couleur">
              <span>Accent</span>
              <input type="color" [(ngModel)]="couleurAccent" name="c1"
                     (ngModelChange)="apercu()" />
              <code>{{ couleurAccent }}</code>
            </label>
            <label class="couleur">
              <span>Survol</span>
              <input type="color" [(ngModel)]="couleurSurvol" name="c2"
                     (ngModelChange)="apercu()" />
              <code>{{ couleurSurvol }}</code>
            </label>
            <label class="couleur">
              <span>Fond clair</span>
              <input type="color" [(ngModel)]="couleurClaire" name="c3"
                     (ngModelChange)="apercu()" />
              <code>{{ couleurClaire }}</code>
            </label>
          </div>

          <small class="aide">
            Les couleurs s'appliquent immédiatement à l'écran, avant même l'enregistrement.
            Quitter sans enregistrer les rétablit au prochain chargement.
          </small>
        </div>
      }
    }

    <!-- ============================ CRÉATION ============================ -->
    @if (creationOuverte()) {
      <div class="modal-overlay" (click)="creationOuverte.set(false)">
        <div class="modal-content" (click)="$event.stopPropagation()">
          <div class="modal-header">
            <h2>Nouvel utilisateur</h2>
            <button class="modal-close" type="button"
                    (click)="creationOuverte.set(false)">✕</button>
          </div>
          <div class="modal-body colonne">
            <div class="form-field">
              <label for="nEmail">Adresse e-mail</label>
              <input id="nEmail" class="input" type="email" [(ngModel)]="nEmail" name="nEmail" />
            </div>
            <div class="form-grid">
              <div class="form-field">
                <label for="nPrenom">Prénom</label>
                <input id="nPrenom" class="input" [(ngModel)]="nPrenom" name="nPrenom" />
              </div>
              <div class="form-field">
                <label for="nNom">Nom</label>
                <input id="nNom" class="input" [(ngModel)]="nNom" name="nNom" />
              </div>
            </div>
            <div class="form-field">
              <label for="nMdp">Mot de passe initial</label>
              <input id="nMdp" class="input" type="password" [(ngModel)]="nMotDePasse"
                     name="nMdp" />
              <small class="aide">
                12 caractères minimum. Laisser vide pour un compte en SSO uniquement.
                L'utilisateur devra le remplacer à sa première connexion.
              </small>
            </div>
          </div>
          <div class="modal-footer">
            <button class="btn btn-secondary" type="button"
                    (click)="creationOuverte.set(false)">Annuler</button>
            <button class="btn btn-primary" type="button"
                    [disabled]="occupe()" (click)="creer()">Créer</button>
          </div>
        </div>
      </div>
    }
  `,
  styles: [`
    .deux-colonnes {
      display: grid;
      grid-template-columns: minmax(0, 1fr) minmax(0, 1.2fr);
      gap: 1rem;
      align-items: start;
    }

    @media (max-width: 1000px) {
      .deux-colonnes { grid-template-columns: 1fr; }
    }

    .colonne { display: flex; flex-direction: column; gap: 0.9rem; }

    .alert-banner.erreur {
      background: var(--danger-light);
      color: var(--danger-text);
    }

    .ligne { cursor: pointer; }
    .ligne.selectionnee td { background: var(--accent-light); }

    .case {
      display: flex;
      align-items: center;
      flex-wrap: wrap;
      gap: 0.5rem;
      font-size: 0.85rem;
      color: var(--text-primary);
      cursor: pointer;
      padding: 0.25rem 0;
    }

    .case input[type="checkbox"] { width: 16px; height: 16px; cursor: pointer; }

    .aide {
      display: block;
      width: 100%;
      font-size: 0.75rem;
      color: var(--text-tertiary);
      line-height: 1.4;
    }

    .module {
      border: 1px solid var(--border-light);
      border-radius: var(--radius-sm);
      padding: 0.6rem 0.75rem;
      margin-bottom: 0.6rem;
    }

    .module-entete {
      display: flex;
      align-items: center;
      justify-content: space-between;
      margin-bottom: 0.35rem;
    }

    .module-titre { font-weight: 600; font-size: 0.85rem; }
    .module-actions { display: flex; gap: 0.6rem; }

    .droit.inactif { opacity: 0.55; }
    .droit-libelle { flex: 1; }

    .droit-code {
      font-size: 0.7rem;
      color: var(--text-tertiary);
      background: var(--bg-tertiary);
      padding: 0.1rem 0.35rem;
      border-radius: var(--radius-sm);
    }

    .ligne-action { display: flex; gap: 0.5rem; align-items: center; }
    .ligne-action .input { flex: 1; }

    .couleurs { display: flex; gap: 1.5rem; flex-wrap: wrap; }

    .couleur {
      display: flex;
      flex-direction: column;
      gap: 0.35rem;
      font-size: 0.78rem;
      color: var(--text-secondary);
    }

    .couleur input[type="color"] {
      width: 60px;
      height: 34px;
      border: 1px solid var(--border-color);
      border-radius: var(--radius-sm);
      background: none;
      cursor: pointer;
    }
  `]
})
export class SocleAdminComponent implements OnInit {

  private readonly adminService = inject(AdminService);
  private readonly brandingService = inject(BrandingService);
  private readonly authService = inject(AuthService);

  readonly onglet = signal<Onglet>('utilisateurs');
  readonly chargement = signal(true);
  readonly occupe = signal(false);
  readonly message = signal('');
  readonly erreur = signal('');

  private readonly configuration = signal<ConfigurationAdmin | null>(null);
  readonly utilisateurs = computed(() => this.configuration()?.utilisateurs ?? []);
  readonly selection = signal<UtilisateurAdmin | null>(null);
  readonly droitsSelectionnes = signal<Set<number>>(new Set());

  /** Les modules sans aucun droit ne sont pas affichés : il n'y aurait rien à cocher. */
  readonly modulesAvecDroits = computed<Module[]>(() =>
    (this.configuration()?.modules ?? []).filter(m => m.droits.length > 0));

  readonly secretDefini = signal(false);

  // Formulaire utilisateur
  prenom = '';
  nom = '';
  actif = true;
  nouveauMotDePasse = '';

  // Formulaire connexion
  localActif = true;
  ssoActif = false;
  urlEmetteur = '';
  clientId = '';
  clientSecret = '';
  uriRedirection = '';
  creationAutomatique = false;

  // Formulaire apparence
  appNom = '';
  appSousTitre = '';
  appLogo = '';
  appRoute = '';
  couleurAccent = '#4f6ef7';
  couleurSurvol = '#3b5ae0';
  couleurClaire = '#eef1fe';

  // Formulaire création
  readonly creationOuverte = signal(false);
  nEmail = '';
  nPrenom = '';
  nNom = '';
  nMotDePasse = '';

  async ngOnInit(): Promise<void> {
    await this.recharger();
  }

  private async recharger(): Promise<void> {
    this.chargement.set(true);
    this.erreur.set('');
    try {
      const configuration = await this.adminService.configuration();
      this.configuration.set(configuration);
      this.appliquerConnexion(configuration.connexion);
      this.appliquerApparence(configuration);

      // Conserver la sélection après un enregistrement, pour ne pas perdre le contexte.
      const courant = this.selection();
      if (courant) {
        const rafraichi = configuration.utilisateurs.find(u => u.id === courant.id);
        if (rafraichi) {
          this.selectionner(rafraichi);
        } else {
          this.selection.set(null);
        }
      }
    } catch (cause: any) {
      this.erreur.set(cause?.status === 403
        ? 'Le droit ADMIN est requis pour accéder à cet écran.'
        : "Impossible de charger la configuration.");
    } finally {
      this.chargement.set(false);
    }
  }

  private appliquerConnexion(connexion: ConnexionConfig): void {
    this.localActif = connexion.localActif;
    this.ssoActif = connexion.ssoActif;
    this.urlEmetteur = connexion.urlEmetteur ?? '';
    this.clientId = connexion.clientId ?? '';
    this.clientSecret = '';
    this.uriRedirection = connexion.uriRedirection ?? '';
    this.creationAutomatique = connexion.creationAutomatique;
    this.secretDefini.set(connexion.secretDefini);
  }

  private appliquerApparence(configuration: ConfigurationAdmin): void {
    const a = configuration.apparence;
    this.appNom = a.nom;
    this.appSousTitre = a.sousTitre ?? '';
    this.appLogo = a.logo ?? '';
    this.appRoute = a.routeParDefaut;
    this.couleurAccent = a.couleurAccent;
    this.couleurSurvol = a.couleurAccentSurvol;
    this.couleurClaire = a.couleurAccentClair;
  }

  nomComplet(u: UtilisateurAdmin): string {
    return `${u.prenom ?? ''} ${u.nom ?? ''}`.trim() || '—';
  }

  selectionner(u: UtilisateurAdmin): void {
    this.selection.set(u);
    this.prenom = u.prenom ?? '';
    this.nom = u.nom ?? '';
    this.actif = u.actif;
    this.nouveauMotDePasse = '';
    this.droitsSelectionnes.set(new Set(u.droits));
  }

  basculerDroit(id: number): void {
    const copie = new Set(this.droitsSelectionnes());
    if (copie.has(id)) {
      copie.delete(id);
    } else {
      copie.add(id);
    }
    this.droitsSelectionnes.set(copie);
  }

  toutCocher(module: Module, coche: boolean): void {
    const copie = new Set(this.droitsSelectionnes());
    for (const droit of module.droits) {
      if (coche) {
        copie.add(droit.id);
      } else {
        copie.delete(droit.id);
      }
    }
    this.droitsSelectionnes.set(copie);
  }

  async enregistrerUtilisateur(): Promise<void> {
    const u = this.selection();
    if (!u) {
      return;
    }
    await this.executer(async () => {
      await this.adminService.majUtilisateur(u.id, {
        prenom: this.prenom || null,
        nom: this.nom || null,
        actif: this.actif,
        droits: [...this.droitsSelectionnes()]
      });
      this.message.set('Utilisateur enregistré.');
    });
  }

  async reinitialiser(): Promise<void> {
    const u = this.selection();
    if (!u) {
      return;
    }
    if (this.nouveauMotDePasse.length < 12) {
      this.erreur.set('Le mot de passe doit contenir au moins 12 caractères.');
      return;
    }
    await this.executer(async () => {
      await this.adminService.reinitialiserMotDePasse(u.id, this.nouveauMotDePasse);
      this.nouveauMotDePasse = '';
      this.message.set('Mot de passe réinitialisé, sessions révoquées.');
    });
  }

  ouvrirCreation(): void {
    this.nEmail = '';
    this.nPrenom = '';
    this.nNom = '';
    this.nMotDePasse = '';
    this.creationOuverte.set(true);
  }

  async creer(): Promise<void> {
    if (this.nMotDePasse && this.nMotDePasse.length < 12) {
      this.erreur.set('Le mot de passe doit contenir au moins 12 caractères.');
      return;
    }
    await this.executer(async () => {
      await this.adminService.creerUtilisateur({
        email: this.nEmail,
        prenom: this.nPrenom || null,
        nom: this.nNom || null,
        motDePasse: this.nMotDePasse || null,
        droits: []
      });
      this.creationOuverte.set(false);
      this.message.set('Utilisateur créé. Ses droits restent à attribuer.');
    });
  }

  async enregistrerConnexion(): Promise<void> {
    await this.executer(async () => {
      await this.adminService.majConnexion({
        localActif: this.localActif,
        ssoActif: this.ssoActif,
        urlEmetteur: this.urlEmetteur || null,
        clientId: this.clientId || null,
        clientSecret: this.clientSecret || null,
        uriRedirection: this.uriRedirection || null,
        creationAutomatique: this.creationAutomatique
      });
      this.clientSecret = '';
      this.message.set('Modes de connexion enregistrés.');
    });
  }

  /** Applique les couleurs à l'écran sans attendre l'enregistrement. */
  apercu(): void {
    const racine = document.documentElement;
    racine.style.setProperty('--accent', this.couleurAccent);
    racine.style.setProperty('--accent-hover', this.couleurSurvol);
    racine.style.setProperty('--accent-light', this.couleurClaire);
  }

  async enregistrerApparence(): Promise<void> {
    await this.executer(async () => {
      await this.adminService.majApparence({
        nom: this.appNom,
        sousTitre: this.appSousTitre || null,
        logo: this.appLogo || null,
        couleurAccent: this.couleurAccent,
        couleurAccentSurvol: this.couleurSurvol,
        couleurAccentClair: this.couleurClaire,
        routeParDefaut: this.appRoute
      });
      await this.brandingService.charger();
      this.message.set('Apparence enregistrée.');
    });
  }

  /** Enveloppe commune : verrou, messages, rechargement, traduction des erreurs. */
  private async executer(action: () => Promise<void>): Promise<void> {
    this.occupe.set(true);
    this.message.set('');
    this.erreur.set('');
    try {
      await action();
      await this.recharger();
    } catch (cause: any) {
      this.erreur.set(cause?.error?.message
        ?? (cause?.status === 409
          ? 'Un utilisateur porte déjà cette adresse.'
          : "L'enregistrement a échoué."));
    } finally {
      this.occupe.set(false);
    }
  }

  /** Exposé pour un éventuel affichage conditionnel dans un gabarit applicatif. */
  peutAdministrer(): boolean {
    return this.authService.hasRight('USERS_READ');
  }
}
