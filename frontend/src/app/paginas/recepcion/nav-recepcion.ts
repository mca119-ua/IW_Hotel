import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

/** Menú de recepción (mockup 4): las tareas del mostrador a un clic. */
@Component({
  selector: 'app-nav-recepcion',
  imports: [RouterLink, RouterLinkActive],
  template: `
    <nav aria-label="Recepción">
      <a routerLink="/recepcion/hoy" routerLinkActive="activo" ariaCurrentWhenActive="page">
        Panel del día
      </a>
      <a
        routerLink="/recepcion/reservas/nueva"
        routerLinkActive="activo"
        ariaCurrentWhenActive="page"
      >
        + Nueva reserva
      </a>
      <a
        routerLink="/recepcion/reservas"
        routerLinkActive="activo"
        [routerLinkActiveOptions]="{ exact: true }"
        ariaCurrentWhenActive="page"
      >
        Reservas
      </a>
      <a routerLink="/recepcion/clientes" routerLinkActive="activo" ariaCurrentWhenActive="page">
        Clientes
      </a>
      <a routerLink="/recepcion/bloqueos" routerLinkActive="activo" ariaCurrentWhenActive="page">
        Bloqueos
      </a>
    </nav>
  `,
  styles: `
    nav {
      display: flex;
      flex-wrap: wrap;
      gap: 0.25rem;
      margin-bottom: 1.5rem;
      border-bottom: 1px solid var(--color-borde);
    }

    a {
      padding: 0.6rem 0.9rem;
      border-bottom: 3px solid transparent;
      color: var(--color-gris);
      font-weight: 600;
      text-decoration: none;
    }

    a.activo {
      border-bottom-color: var(--color-dorado);
      color: var(--color-marino);
    }
  `,
})
export class NavRecepcion {}
