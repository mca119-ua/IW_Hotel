import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { Habitacion, Instalacion, Sala, TipoHabitacion } from '../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../catalogo/catalogo.service';
import { BuscadorDisponibilidad } from '../../catalogo/componentes/buscador-disponibilidad/buscador-disponibilidad';
import {
  BusquedaDisponibilidad,
  parametrosDeBusqueda,
} from '../../catalogo/componentes/buscador-disponibilidad/buscador-disponibilidad.modelos';
import { EstadoCarga } from '../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../catalogo/componentes/estado-error/estado-error';
import { TarjetaEspacio } from '../../catalogo/componentes/tarjeta-espacio/tarjeta-espacio';
import { euros, fotoPrincipal, precioDesde } from '../../catalogo/formato';

/**
 * Portada de la web pública (CU-01, CU-04; RF-12, RF-18): cabecera con el
 * buscador de disponibilidad y una selección de habitaciones, salas e
 * instalaciones cargada desde la API.
 */
@Component({
  selector: 'app-inicio',
  imports: [RouterLink, BuscadorDisponibilidad, TarjetaEspacio, EstadoCarga, EstadoError],
  templateUrl: './inicio.html',
  styleUrl: './inicio.scss',
})
export class Inicio implements OnInit {
  private readonly catalogo = inject(CatalogoService);
  private readonly router = inject(Router);

  protected readonly tipos = signal<TipoHabitacion[]>([]);
  /** Las fotos van en cada habitación, no en el tipo: se toman de ahí. */
  private readonly habitaciones = signal<Habitacion[]>([]);
  protected readonly fotosTipos = computed(() => {
    const fotos = new Map<number, string | null>();
    for (const tipo of this.tipos()) {
      const delTipo = this.habitaciones().filter((h) => h.activa && h.tipo.id === tipo.id);
      fotos.set(tipo.id, fotoPrincipal(delTipo.flatMap((h) => h.fotos)));
    }
    return fotos;
  });
  protected readonly salas = signal<Sala[]>([]);
  protected readonly instalaciones = signal<Instalacion[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);

  protected readonly euros = euros;
  protected readonly precioDesde = precioDesde;

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set(false);
    forkJoin({
      tipos: this.catalogo.tiposHabitacion(),
      // Solo aportan las fotos: si fallan, las tarjetas salen con la foto por defecto
      habitaciones: this.catalogo.habitaciones().pipe(catchError(() => of([]))),
      salas: this.catalogo.salas(),
      instalaciones: this.catalogo.instalaciones(),
    }).subscribe({
      next: ({ tipos, habitaciones, salas, instalaciones }) => {
        this.tipos.set(tipos);
        this.habitaciones.set(habitaciones);
        this.salas.set(salas);
        this.instalaciones.set(instalaciones);
        this.cargando.set(false);
      },
      error: () => {
        this.error.set(true);
        this.cargando.set(false);
      },
    });
  }

  protected buscar(busqueda: BusquedaDisponibilidad): void {
    void this.router.navigate(['/disponibilidad'], {
      queryParams: parametrosDeBusqueda(busqueda),
    });
  }

  protected accesoTexto(acceso: Instalacion['acceso']): string {
    return acceso === 'SOLO_ALOJADOS' ? 'Solo alojados' : 'Abierto al público';
  }
}
