import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Instalacion } from '../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../catalogo/catalogo.service';
import { EstadoCarga } from '../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../catalogo/componentes/estado-error/estado-error';
import { TarjetaEspacio } from '../../catalogo/componentes/tarjeta-espacio/tarjeta-espacio';
import { accesoTexto } from '../../catalogo/formato';

/**
 * Página de instalaciones (CU-01; RF-18, RF-29; O-1): las zonas visibles del hotel,
 * en el orden de la API, con su foto, horario y a quién van dirigidas; una tarjeta
 * que remite al catálogo de salas y una salida final hacia la disponibilidad.
 */
@Component({
  selector: 'app-instalaciones',
  imports: [RouterLink, TarjetaEspacio, EstadoCarga, EstadoError],
  templateUrl: './instalaciones.html',
  styleUrl: './instalaciones.scss',
})
export class Instalaciones implements OnInit {
  private readonly catalogo = inject(CatalogoService);

  protected readonly instalaciones = signal<Instalacion[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);

  protected readonly accesoTexto = accesoTexto;

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set(false);
    this.catalogo.instalaciones().subscribe({
      next: (instalaciones) => {
        // La API ya omite las ocultas; se filtran también por si la sesión es del personal.
        this.instalaciones.set(instalaciones.filter((instalacion) => instalacion.activa));
        this.cargando.set(false);
      },
      error: () => {
        this.error.set(true);
        this.cargando.set(false);
      },
    });
  }

  protected foto(instalacion: Instalacion): string | null {
    const fotos = instalacion.fotos;
    return (fotos.find((foto) => foto.principal) ?? fotos[0])?.url ?? null;
  }
}
