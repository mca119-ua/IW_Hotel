import { Component, input, output } from '@angular/core';

/**
 * Aviso de error reutilizable. Si `reintentable` es true, muestra un botón
 * «Reintentar» que emite el evento para que la página vuelva a pedir los datos.
 */
@Component({
  selector: 'app-estado-error',
  template: `
    <div class="error" role="alert">
      <p>{{ mensaje() }}</p>
      @if (reintentable()) {
        <button type="button" class="boton" (click)="reintentar.emit()">Reintentar</button>
      }
    </div>
  `,
  styles: `
    .error {
      padding: 1rem 1.25rem;
      border: 1px solid var(--color-error);
      border-radius: 8px;
      background: #fbe9e7;
      color: #7a1c16;
    }

    p {
      margin: 0 0 0.75rem;
    }

    p:last-child {
      margin-bottom: 0;
    }
  `,
})
export class EstadoError {
  readonly mensaje = input('No se ha podido cargar. Inténtalo de nuevo.');
  readonly reintentable = input(true);
  readonly reintentar = output<void>();
}
