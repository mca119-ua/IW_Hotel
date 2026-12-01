import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  imports: [RouterLink],
  selector: 'app-no-encontrada',
  template: `
    <h1>Página no encontrada</h1>
    <p>La dirección que has abierto no existe.</p>
    <a routerLink="/">Volver al inicio</a>
  `,
})
export class NoEncontrada {}
