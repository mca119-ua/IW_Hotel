import { Component, input } from '@angular/core';

/** Aviso de carga reutilizable, con un texto configurable. */
@Component({
  selector: 'app-estado-carga',
  template: `
    <p class="cargando" role="status">
      <span class="spinner" aria-hidden="true"></span>
      {{ texto() }}
    </p>
  `,
  styles: `
    .cargando {
      display: flex;
      align-items: center;
      gap: 0.6rem;
      margin: 0;
      padding: 1rem 0;
      color: var(--color-gris);
    }

    .spinner {
      width: 1.1rem;
      height: 1.1rem;
      border: 2px solid var(--color-borde);
      border-top-color: var(--color-marino);
      border-radius: 50%;
      animation: girar 0.8s linear infinite;
    }

    @keyframes girar {
      to {
        transform: rotate(360deg);
      }
    }

    @media (prefers-reduced-motion: reduce) {
      .spinner {
        animation: none;
      }
    }
  `,
})
export class EstadoCarga {
  readonly texto = input('Cargando…');
}
