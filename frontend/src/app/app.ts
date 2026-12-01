import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { Cabecera } from './layout/cabecera/cabecera';
import { Pie } from './layout/pie/pie';

/** Layout principal: cabecera, contenido de la ruta activa y pie. */
@Component({
  imports: [RouterOutlet, Cabecera, Pie],
  selector: 'app-root',
  styleUrl: './app.scss',
  templateUrl: './app.html',
})
export class App {}
