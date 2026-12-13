import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'assess' },
  {
    path: 'assess',
    loadComponent: () =>
      import('./pages/assess/assess.component').then((m) => m.AssessComponent),
  },
  {
    path: 'admin',
    loadComponent: () =>
      import('./pages/admin/admin.component').then((m) => m.AdminComponent),
  },
  { path: '**', redirectTo: 'assess' },
];
