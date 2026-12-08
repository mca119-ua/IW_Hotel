import { Component, computed, input } from '@angular/core';
import { urlFoto } from '../../formato';

/**
 * Tarjeta reutilizable para habitaciones, salas e instalaciones: foto, título,
 * descripción, etiquetas y precio. El contenido extra (por ejemplo, un botón)
 * se proyecta dentro de `.cuerpo`.
 */
@Component({
  selector: 'app-tarjeta-espacio',
  templateUrl: './tarjeta-espacio.html',
  styleUrl: './tarjeta-espacio.scss',
})
export class TarjetaEspacio {
  /** Foto o URL; si falta, se usa la imagen provisional de la web. */
  readonly foto = input<string | null | undefined>(null);
  readonly titulo = input.required<string>();
  readonly subtitulo = input<string | null>(null);
  readonly descripcion = input<string | null>(null);
  readonly precio = input<string | null>(null);
  readonly etiquetas = input<string[]>([]);

  protected readonly imagen = computed(() => urlFoto(this.foto()));
}
