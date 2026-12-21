import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';

export interface Acceso {
  titulo: string;
  descripcion: string;
  ruta: string;
  /** false: la sección llega en otro sprint y se marca como «Próximamente». */
  disponible: boolean;
}

/** Tarjetas con los accesos a las secciones de una zona privada. */
@Component({
  selector: 'app-accesos-area',
  imports: [RouterLink],
  templateUrl: './accesos-area.html',
  styleUrl: './accesos-area.scss',
})
export class AccesosArea {
  readonly accesos = input.required<Acceso[]>();
}
