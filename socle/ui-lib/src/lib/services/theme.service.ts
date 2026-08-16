import { Injectable, signal } from '@angular/core';

const STORAGE_KEY = 'socle-theme';

export type Theme = 'light' | 'dark';

/**
 * Theme clair ou sombre, memorise dans le navigateur.
 * Sans choix enregistre, la preference du systeme d'exploitation s'applique.
 */
@Injectable({ providedIn: 'root' })
export class ThemeService {

  private readonly current = signal<Theme>(this.initial());
  readonly theme = this.current.asReadonly();

  constructor() {
    this.apply();
  }

  toggle(): void {
    this.current.set(this.current() === 'light' ? 'dark' : 'light');
    localStorage.setItem(STORAGE_KEY, this.current());
    this.apply();
  }

  set(theme: Theme): void {
    this.current.set(theme);
    localStorage.setItem(STORAGE_KEY, theme);
    this.apply();
  }

  apply(): void {
    document.documentElement.setAttribute('data-theme', this.current());
  }

  private initial(): Theme {
    const stored = localStorage.getItem(STORAGE_KEY);
    if (stored === 'light' || stored === 'dark') {
      return stored;
    }
    return window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
  }
}
