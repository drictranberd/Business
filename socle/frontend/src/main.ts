import { bootstrapApplication } from '@angular/platform-browser';
import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { appConfig } from './app/app.config';

/**
 * Composant racine : il ne contient que la sortie du routeur.
 * L'ossature visible (barre laterale, barre superieure) est fournie par SocleLayoutComponent,
 * declare dans les routes.
 */
@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet],
  template: '<router-outlet></router-outlet>'
})
export class AppComponent {}

bootstrapApplication(AppComponent, appConfig)
  .catch(erreur => console.error(erreur));
