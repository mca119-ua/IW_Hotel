import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../seguridad/auth.service';

/** Se llega aquí al abrir una zona privada de otro rol (RNF-04). */
@Component({
  imports: [RouterLink],
  selector: 'app-acceso-denegado',
  template: `
    <section class="aviso" aria-labelledby="titulo-denegado">
      <h1 id="titulo-denegado">Acceso denegado</h1>
      <p>Tu cuenta no tiene permiso para ver esta página.</p>
      <p>Si crees que es un error, pregunta en recepción.</p>
      <p class="acciones">
        <a class="boton" [routerLink]="auth.panel()">Ir a mi panel</a>
        <a routerLink="/">Volver al inicio</a>
      </p>
    </section>
  `,
  styles: `
    .aviso {
      max-width: 36rem;
      margin: 3rem auto;
      padding: 2rem;
      border: 1px solid var(--color-borde);
      border-radius: 10px;
      background: #fff;
    }
    .acciones {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 1.25rem;
      margin-top: 1.5rem;
    }
  `,
})
export class AccesoDenegado {
  protected readonly auth = inject(AuthService);
}
