import { Component, inject, OnInit, signal } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { API_URL } from '@drictranberd/socle-ui';

interface Client {
  id: number;
  nom: string;
  email: string | null;
  telephone: string | null;
  adresse: string | null;
  actif: boolean;
}

interface Page<T> {
  content: T[];
  totalElements: number;
}

/**
 * Ecran d'exemple, a remplacer par le domaine reel.
 *
 * Il montre la structure attendue : appel de l'API metier, etat porte par des signaux,
 * classes du design system pour la mise en forme.
 */
@Component({
  selector: 'app-clients',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="page-header">
      <h1>Clients</h1>
      <input class="input recherche" type="search" placeholder="Rechercher..."
             [(ngModel)]="recherche" (keyup.enter)="charger()" />
    </div>

    @if (erreur()) {
      <div class="alert-banner">{{ erreur() }}</div>
    }

    <div class="card">
      @if (chargement()) {
        <p class="empty-state">Chargement...</p>
      } @else if (clients().length === 0) {
        <p class="empty-state">Aucun client pour l'instant.</p>
      } @else {
        <div class="table-wrapper">
          <table class="data-table">
            <thead>
              <tr>
                <th>Nom</th>
                <th>Courriel</th>
                <th>Telephone</th>
                <th>Etat</th>
              </tr>
            </thead>
            <tbody>
              @for (client of clients(); track client.id) {
                <tr>
                  <td>{{ client.nom }}</td>
                  <td>{{ client.email || '—' }}</td>
                  <td>{{ client.telephone || '—' }}</td>
                  <td>
                    <span class="badge" [class.badge-success]="client.actif"
                          [class.badge-muted]="!client.actif">
                      {{ client.actif ? 'Actif' : 'Inactif' }}
                    </span>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>
  `,
  styles: [`
    .page-header { margin-bottom: 1rem; }
    .recherche { max-width: 260px; }
  `]
})
export class ClientsComponent implements OnInit {

  private readonly http = inject(HttpClient);
  private readonly apiUrl = inject(API_URL);

  recherche = '';
  readonly clients = signal<Client[]>([]);
  readonly chargement = signal(true);
  readonly erreur = signal('');

  ngOnInit(): void {
    void this.charger();
  }

  async charger(): Promise<void> {
    this.chargement.set(true);
    this.erreur.set('');
    try {
      // HttpParams plutot qu'un objet construit par condition : un objet dont une cle
      // vaut parfois undefined produit un type que HttpClient refuse.
      let parametres = new HttpParams();
      if (this.recherche.trim()) {
        parametres = parametres.set('recherche', this.recherche.trim());
      }

      const page = await firstValueFrom(
        this.http.get<Page<Client>>(`${this.apiUrl}/clients`, { params: parametres })
      );
      this.clients.set(page.content ?? []);
    } catch {
      this.erreur.set('Impossible de charger la liste des clients.');
    } finally {
      this.chargement.set(false);
    }
  }
}
