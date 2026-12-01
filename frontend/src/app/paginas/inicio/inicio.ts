import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

/** Portada provisional: el buscador y el catálogo (mockup 1) llegan con la web pública. */
@Component({
  imports: [RouterLink],
  selector: 'app-inicio',
  styles: `
    :host {
      display: block;
      padding-block: 3rem;
      text-align: center;
    }

    h1 {
      font-size: clamp(2rem, 6vw, 3rem);
    }

    p {
      margin: 0 0 2rem;
      color: var(--color-gris);
    }
  `,
  template: `
    <h1>Descansa en el centro de la ciudad</h1>
    <p>Habitaciones y salas con vistas, a pasos de todo.</p>
    <a class="boton" routerLink="/habitaciones">Ver habitaciones</a>
  `,
})
export class Inicio {}
