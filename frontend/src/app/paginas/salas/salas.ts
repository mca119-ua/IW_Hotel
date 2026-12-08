import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { Sala, Suplemento } from '../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../catalogo/catalogo.service';
import { EstadoCarga } from '../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../catalogo/componentes/estado-error/estado-error';
import { TarjetaEspacio } from '../../catalogo/componentes/tarjeta-espacio/tarjeta-espacio';
import { euros, precioDesde, unidadTexto } from '../../catalogo/formato';
import { AuthService } from '../../seguridad/auth.service';

/**
 * Página de salas de conferencias (CU-01; RF-04, RF-17, RF-41): tarjetas con
 * fotos, aforo, equipamiento y tarifas, filtros por asistentes y equipamiento,
 * y explicación de la tarifa y los servicios opcionales.
 */
@Component({
  selector: 'app-salas',
  imports: [RouterLink, TarjetaEspacio, EstadoCarga, EstadoError],
  templateUrl: './salas.html',
  styleUrl: './salas.scss',
})
export class Salas implements OnInit {
  private readonly catalogo = inject(CatalogoService);
  protected readonly auth = inject(AuthService);

  protected readonly salas = signal<Sala[]>([]);
  protected readonly servicios = signal<Suplemento[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);
  protected readonly aforoMin = signal(0);
  protected readonly equipo = signal('');

  protected readonly euros = euros;
  protected readonly precioDesde = precioDesde;
  protected readonly unidadTexto = unidadTexto;

  protected readonly equipos = computed(() =>
    [...new Set(this.salas().flatMap((sala) => sala.equipamiento))].sort(),
  );

  protected readonly filtradas = computed(() => {
    const aforo = this.aforoMin();
    const equipo = this.equipo();
    return this.salas().filter(
      (sala) => sala.aforo >= aforo && (equipo === '' || sala.equipamiento.includes(equipo)),
    );
  });

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set(false);
    forkJoin({
      salas: this.catalogo.salas(),
      servicios: this.catalogo.suplementos('SALA'),
    }).subscribe({
      next: ({ salas, servicios }) => {
        this.salas.set(salas);
        this.servicios.set(servicios);
        this.cargando.set(false);
      },
      error: () => {
        this.error.set(true);
        this.cargando.set(false);
      },
    });
  }

  protected cambiarAforo(event: Event): void {
    this.aforoMin.set(Number((event.target as HTMLSelectElement).value));
  }

  protected cambiarEquipo(event: Event): void {
    this.equipo.set((event.target as HTMLSelectElement).value);
  }

  protected limpiarFiltros(): void {
    this.aforoMin.set(0);
    this.equipo.set('');
  }

  protected hayFiltros(): boolean {
    return this.aforoMin() > 0 || this.equipo() !== '';
  }

  protected foto(sala: Sala): string | null {
    return (sala.fotos.find((foto) => foto.principal) ?? sala.fotos[0])?.url ?? null;
  }

  protected precioDiaCompleto(sala: Sala): number {
    return precioDesde(sala.tarifas) * 8;
  }

  protected precioServicio(servicio: Suplemento): string {
    return servicio.precio === 0
      ? 'Incluido'
      : `${euros(servicio.precio)} / ${unidadTexto(servicio.unidad)}`;
  }
}
