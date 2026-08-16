import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { NavItem } from '../../models/nav.model';
import { AuthService } from '../../services/auth.service';
import { ThemeService } from '../../services/theme.service';
import { BrandingService } from '../../services/branding.service';
import { APP_CONFIG } from '../../services/tokens';

/**
 * Ossature de l'application : barre laterale, barre superieure et zone de contenu.
 *
 * Les entrees de navigation viennent du jeton `APP_CONFIG`. Une entree portant un
 * `requiredRight` disparait pour qui ne detient pas ce droit ; ce masquage sert la lisibilite,
 * la protection reelle restant du ressort du back.
 *
 * Un contenu supplementaire peut etre projete dans la barre superieure :
 * `<a topbar-actions routerLink="/alertes">3</a>`.
 */
@Component({
  selector: 'socle-layout',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <div class="layout" [class.collapsed]="collapsed()">

      <aside class="sidebar">
        <div class="sidebar-header">
          @if (branding.logo()) {
            <img class="logo-image" [src]="branding.logo()" [alt]="branding.nom()" />
          } @else {
            <span class="logo-icon">{{ branding.initiale() }}</span>
          }
          @if (!collapsed()) {
            <span class="app-name">{{ branding.nom() }}</span>
          }
        </div>

        <nav class="nav">
          @for (item of visibleNavItems(); track item.route) {
            <a
              class="nav-item"
              [routerLink]="item.route"
              routerLinkActive="active"
              [title]="item.label">
              <span class="nav-icon" [innerHTML]="item.icon"></span>
              @if (!collapsed()) {
                <span class="nav-label">{{ item.label }}</span>
              }
              @if (item.badgeCount && item.badgeCount() > 0) {
                <span class="nav-badge">{{ item.badgeCount() }}</span>
              }
            </a>
          }
        </nav>

        <button class="collapse-btn" type="button" (click)="toggleCollapse()"
                [attr.aria-label]="collapsed() ? 'Deplier le menu' : 'Replier le menu'">
          {{ collapsed() ? '›' : '‹' }}
        </button>
      </aside>

      <div class="main">
        <header class="topbar">
          <div class="topbar-actions">
            <ng-content select="[topbar-actions]"></ng-content>
          </div>

          <button class="icon-btn" type="button" (click)="themeService.toggle()"
                  [attr.aria-label]="themeService.theme() === 'light' ? 'Mode sombre' : 'Mode clair'">
            {{ themeService.theme() === 'light' ? '☾' : '☀' }}
          </button>

          <div class="user-menu">
            <button class="user-btn" type="button" (click)="menuOpen.set(!menuOpen())">
              <span class="avatar">{{ authService.initials() }}</span>
              <span class="user-name">{{ authService.fullName() }}</span>
            </button>

            @if (menuOpen()) {
              <div class="user-dropdown">
                <span class="user-email">{{ authService.currentUser()?.email }}</span>
                @if (authService.currentUser()?.identityProvider === 'LOCAL') {
                  <a class="dropdown-item" routerLink="/changer-mot-de-passe"
                     (click)="menuOpen.set(false)">Changer le mot de passe</a>
                }
                <button class="dropdown-item" type="button" (click)="authService.logout()">
                  Se deconnecter
                </button>
              </div>
            }
          </div>
        </header>

        <main class="content">
          <router-outlet></router-outlet>
        </main>
      </div>
    </div>
  `,
  styles: [`
    .layout { display: flex; min-height: 100vh; background: var(--bg-primary); }

    .sidebar {
      width: 240px;
      background: var(--bg-sidebar);
      display: flex;
      flex-direction: column;
      transition: width 0.2s;
      flex-shrink: 0;
    }

    .collapsed .sidebar { width: 64px; }

    .sidebar-header {
      display: flex;
      align-items: center;
      gap: 0.6rem;
      padding: 1rem;
      min-height: 60px;
    }

    .logo-icon {
      width: 34px;
      height: 34px;
      flex-shrink: 0;
      background: var(--accent);
      color: var(--accent-text);
      border-radius: var(--radius-sm);
      display: flex;
      align-items: center;
      justify-content: center;
      font-weight: 800;
    }

    .logo-image { max-width: 150px; max-height: 34px; object-fit: contain; }
    .app-name { color: var(--text-sidebar-active); font-weight: 700; font-size: 0.95rem; }

    .nav { display: flex; flex-direction: column; gap: 0.15rem; padding: 0.5rem; flex: 1; }

    .nav-item {
      display: flex;
      align-items: center;
      gap: 0.7rem;
      padding: 0.6rem 0.75rem;
      border-radius: var(--radius-sm);
      color: var(--text-sidebar);
      text-decoration: none;
      font-size: 0.85rem;
      transition: background 0.15s, color 0.15s;
      position: relative;
    }

    .nav-item:hover { background: var(--bg-sidebar-hover); color: var(--text-sidebar-active); }

    .nav-item.active {
      background: var(--bg-sidebar-active);
      color: var(--text-sidebar-active);
      font-weight: 600;
    }

    .nav-icon { display: flex; flex-shrink: 0; }

    .nav-badge {
      margin-left: auto;
      background: var(--danger);
      color: #fff;
      font-size: 0.68rem;
      font-weight: 700;
      padding: 0.05rem 0.4rem;
      border-radius: var(--radius-full);
    }

    .collapse-btn {
      background: none;
      border: none;
      color: var(--text-sidebar);
      padding: 0.75rem;
      cursor: pointer;
      font-size: 1.1rem;
    }

    .collapse-btn:hover { color: var(--text-sidebar-active); }

    .main { flex: 1; display: flex; flex-direction: column; min-width: 0; }

    .topbar {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      padding: 0.6rem 1.25rem;
      background: var(--bg-secondary);
      border-bottom: 1px solid var(--border-color);
      min-height: 56px;
    }

    .topbar-actions { flex: 1; display: flex; align-items: center; gap: 0.5rem; }

    .icon-btn {
      background: none;
      border: none;
      color: var(--text-secondary);
      font-size: 1rem;
      padding: 0.35rem 0.5rem;
      border-radius: var(--radius-sm);
      cursor: pointer;
    }

    .icon-btn:hover { background: var(--bg-hover); color: var(--text-primary); }

    .user-menu { position: relative; }

    .user-btn {
      display: flex;
      align-items: center;
      gap: 0.5rem;
      background: none;
      border: none;
      cursor: pointer;
      padding: 0.25rem 0.4rem;
      border-radius: var(--radius-sm);
      color: var(--text-primary);
      font-size: 0.82rem;
    }

    .user-btn:hover { background: var(--bg-hover); }

    .avatar {
      width: 30px;
      height: 30px;
      border-radius: var(--radius-full);
      background: var(--accent);
      color: var(--accent-text);
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 0.72rem;
      font-weight: 700;
    }

    .user-dropdown {
      position: absolute;
      right: 0;
      top: calc(100% + 0.4rem);
      min-width: 220px;
      background: var(--bg-secondary);
      border: 1px solid var(--border-color);
      border-radius: var(--radius-md);
      box-shadow: var(--shadow-lg);
      padding: 0.4rem;
      display: flex;
      flex-direction: column;
      z-index: 100;
    }

    .user-email {
      padding: 0.5rem 0.6rem;
      font-size: 0.75rem;
      color: var(--text-tertiary);
      border-bottom: 1px solid var(--border-light);
      overflow-wrap: anywhere;
    }

    .dropdown-item {
      background: none;
      border: none;
      text-align: left;
      text-decoration: none;
      padding: 0.5rem 0.6rem;
      border-radius: var(--radius-sm);
      font-size: 0.82rem;
      color: var(--text-primary);
      cursor: pointer;
    }

    .dropdown-item:hover { background: var(--bg-hover); }

    .content { flex: 1; padding: 1.25rem; overflow-x: auto; }

    @media (max-width: 720px) {
      .sidebar { width: 64px; }
      .app-name, .nav-label { display: none; }
    }
  `]
})
export class SocleLayoutComponent {

  readonly authService = inject(AuthService);
  readonly themeService = inject(ThemeService);
  readonly appConfig = inject(APP_CONFIG);
  readonly branding = inject(BrandingService);

  readonly collapsed = signal(localStorage.getItem('socle-sidebar-collapsed') === 'true');
  readonly menuOpen = signal(false);

  readonly visibleNavItems = computed<NavItem[]>(() =>
    this.appConfig.navItems.filter(item =>
      !item.requiredRight || this.authService.hasRight(item.requiredRight)));

  toggleCollapse(): void {
    this.collapsed.set(!this.collapsed());
    localStorage.setItem('socle-sidebar-collapsed', String(this.collapsed()));
  }
}
