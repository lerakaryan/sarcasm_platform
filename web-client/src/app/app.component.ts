import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <nav>
      <a routerLink="/assess" routerLinkActive="active">Разметка</a>
      <a routerLink="/admin" routerLinkActive="active">Админ-панель</a>
    </nav>
    <router-outlet />
  `,
})
export class AppComponent {}
