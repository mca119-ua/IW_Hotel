import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { Habitacion, NivelTemporada, TipoHabitacion } from '../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../catalogo/catalogo.service';
import { BuscadorDisponibilidad } from '../../catalogo/componentes/buscador-disponibilidad/buscador-disponibilidad';
import {
  BusquedaDisponibilidad,
  parametrosDeBusqueda,
} from '../../catalogo/componentes/buscador-disponibilidad/buscador-disponibilidad.modelos';
import { EstadoCarga } from '../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../catalogo/componentes/estado-error/estado-error';
import { TarjetaEspacio } from '../../catalogo/componentes/tarjeta-espacio/tarjeta-espacio';
import { euros, hoyISO, nivelTexto, precioEnTemporada, temporadaDe } from '../../catalogo/formato';
import {
  FiltrosTipos,
  SIN_FILTROS,
  caracteristicas,
  opcionesFiltros,
  plantasTexto,
  resumirTipos,
} from './habitaciones.modelos';

/**
 * Página de habitaciones (CU-01, CU-04; RF-04, RF-12, RF-18; O-1, O-2): los tipos
 * de habitación con foto, plazas, vistas, superficie y precio de la temporada actual,
 * filtros por plazas, vistas y planta, y el buscador de disponibilidad.
 */
@Component({
  selector: 'app-habitaciones',
  imports: [RouterLink, BuscadorDisponibilidad, TarjetaEspacio, EstadoCarga, EstadoError],
  templateUrl: './habitaciones.html',
  styleUrl: './habitaciones.scss',
})
export class Habitaciones implements OnInit {
  private readonly catalogo = inject(CatalogoService);
  private readonly router = inject(Router);

  protected readonly tipos = signal<TipoHabitacion[]>([]);
  protected readonly habitaciones = signal<Habitacion[]>([]);
  /** Temporada de hoy, o null si hoy no cae en ningún periodo. */
  protected readonly temporada = signal<NivelTemporada | null>(null);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);
  protected readonly filtros = signal<FiltrosTipos>(SIN_FILTROS);

  protected readonly euros = euros;
  protected readonly caracteristicas = caracteristicas;
  protected readonly plantasTexto = plantasTexto;

  protected readonly opciones = computed(() => opcionesFiltros(this.habitaciones()));

  protected readonly resumenes = computed(() =>
    resumirTipos(this.tipos(), this.habitaciones(), this.filtros()),
  );

  protected readonly hayFiltros = computed(() => {
    const filtros = this.filtros();
    return filtros.plazasMin !== null || filtros.vistas !== null || filtros.planta !== null;
  });

  protected readonly notaPrecios = computed(() => {
    const temporada = this.temporada();
    return temporada
      ? `Precios por habitación y noche, IVA incluido, en ${nivelTexto(temporada).toLowerCase()}.`
      : 'Precios por habitación y noche, IVA incluido.';
  });

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set(false);
    forkJoin({
      tipos: this.catalogo.tiposHabitacion(),
      habitaciones: this.catalogo.habitaciones(),
      // Sin temporadas la página sigue sirviendo: se anuncia el precio más bajo.
      temporadas: this.catalogo.temporadas().pipe(catchError(() => of([]))),
    }).subscribe({
      next: ({ tipos, habitaciones, temporadas }) => {
        this.tipos.set(tipos);
        this.habitaciones.set(habitaciones);
        this.temporada.set(temporadaDe(hoyISO(), temporadas));
        this.cargando.set(false);
      },
      error: () => {
        this.error.set(true);
        this.cargando.set(false);
      },
    });
  }

  protected precio(tipo: TipoHabitacion): string {
    return `Desde ${euros(precioEnTemporada(tipo.tarifas, this.temporada()))} / noche`;
  }

  protected cambiarPlazas(event: Event): void {
    this.filtrar({ plazasMin: numeroOpcional(event) });
  }

  protected cambiarVistas(event: Event): void {
    const valor = (event.target as HTMLSelectElement).value;
    this.filtrar({ vistas: valor === '' ? null : valor });
  }

  protected cambiarPlanta(event: Event): void {
    this.filtrar({ planta: numeroOpcional(event) });
  }

  protected limpiarFiltros(): void {
    this.filtros.set(SIN_FILTROS);
  }

  protected buscar(busqueda: BusquedaDisponibilidad): void {
    void this.router.navigate(['/disponibilidad'], {
      queryParams: parametrosDeBusqueda(busqueda),
    });
  }

  private filtrar(cambio: Partial<FiltrosTipos>): void {
    this.filtros.update((filtros) => ({ ...filtros, ...cambio }));
  }
}

function numeroOpcional(event: Event): number | null {
  const valor = (event.target as HTMLSelectElement).value;
  return valor === '' ? null : Number(valor);
}
