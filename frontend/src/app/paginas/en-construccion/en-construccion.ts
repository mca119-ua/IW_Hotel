import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';

/** Marcador para las secciones que todavía no están implementadas. */
@Component({
  imports: [RouterLink],
  selector: 'app-en-construccion',
  template: `
    <h1>{{ titulo() }}</h1>
    <p>Esta sección está en construcción.</p>
    <a routerLink="/">Volver al inicio</a>
  `,
})
export class EnConstruccion {
  /** Llega desde los datos de la ruta (withComponentInputBinding). */
  readonly titulo = input.required<string>();
}
