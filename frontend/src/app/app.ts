import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { Cabecera } from './layout/cabecera/cabecera';
import { Pie } from './layout/pie/pie';
import { AvisoInactividad } from './seguridad/aviso-inactividad/aviso-inactividad';

/** Layout principal: cabecera, contenido de la ruta activa, pie y aviso de inactividad. */
@Component({
  imports: [RouterOutlet, Cabecera, Pie, AvisoInactividad],
  selector: 'app-root',
  styleUrl: './app.scss',
  templateUrl: './app.html',
})
export class App {}
