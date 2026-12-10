import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { EstadoCarga } from '../../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../../catalogo/componentes/estado-error/estado-error';
import { euros } from '../../../catalogo/formato';
import { estadoReservaTexto } from '../../../reservas/formato-reserva';
import { EstadoReserva, TipoEspacio } from '../../../reservas/reservas.modelos';
import {
  cobroTexto,
  espacioTexto,
  fechasTexto,
  filtrosDeBusqueda,
  nombreCompleto,
} from '../../../recepcion/formato-recepcion';
import { FiltrosReservas, ReservaRecepcion } from '../../../recepcion/recepcion.modelos';
import { RecepcionService } from '../../../recepcion/recepcion.service';
import { NavRecepcion } from '../nav-recepcion';

/**
 * Reservas del hotel para recepción (CU-21; RF-26, RF-36; mockup 4, pantalla 5): búsqueda por
 * localizador, cliente o teléfono y filtros por estado, entrada y tipo de espacio.
 */
@Component({
  selector: 'app-recepcion-reservas',
  imports: [RouterLink, NavRecepcion, EstadoCarga, EstadoError],
  templateUrl: './recepcion-reservas.html',
  styleUrl: './recepcion-reservas.scss',
})
export class RecepcionReservas implements OnInit {
  private readonly recepcion = inject(RecepcionService);

  /** Búsqueda que llega desde el panel del día (`?buscar=`). */
  readonly buscar = input<string>();

  protected readonly texto = signal('');
  protected readonly estado = signal<EstadoReserva | ''>('');
  protected readonly entrada = signal('');
  protected readonly tipo = signal<TipoEspacio | ''>('');
  protected readonly reservas = signal<ReservaRecepcion[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);

  protected readonly euros = euros;
  protected readonly espacioTexto = espacioTexto;
  protected readonly fechasTexto = fechasTexto;
  protected readonly nombreCompleto = nombreCompleto;
  protected readonly cobroTexto = cobroTexto;
  protected readonly estadoTexto = estadoReservaTexto;

  /** Ordenadas por entrada, la más próxima primero. */
  protected readonly ordenadas = computed(() =>
    [...this.reservas()].sort((a, b) => a.reserva.inicio.localeCompare(b.reserva.inicio)),
  );

  protected readonly hayFiltros = computed(
    () => !!this.texto().trim() || !!this.estado() || !!this.entrada() || !!this.tipo(),
  );

  ngOnInit(): void {
    this.texto.set(this.buscar() ?? '');
    this.cargar();
  }

  protected cargar(): void {
    const filtros: FiltrosReservas = {
      ...filtrosDeBusqueda(this.texto()),
      estado: this.estado() || undefined,
      entrada: this.entrada() || undefined,
      tipo: this.tipo() || undefined,
    };
    this.cargando.set(true);
    this.error.set(false);
    this.recepcion.buscarReservas(filtros).subscribe({
      next: (reservas) => {
        this.reservas.set(reservas);
        this.cargando.set(false);
      },
      error: () => {
        this.error.set(true);
        this.cargando.set(false);
      },
    });
  }

  protected escribir(event: Event): void {
    this.texto.set((event.target as HTMLInputElement).value);
  }

  protected enviar(event: Event): void {
    event.preventDefault();
    this.cargar();
  }

  protected cambiarEstado(event: Event): void {
    this.estado.set((event.target as HTMLSelectElement).value as EstadoReserva | '');
    this.cargar();
  }

  protected cambiarEntrada(event: Event): void {
    this.entrada.set((event.target as HTMLInputElement).value);
    this.cargar();
  }

  protected cambiarTipo(event: Event): void {
    this.tipo.set((event.target as HTMLSelectElement).value as TipoEspacio | '');
    this.cargar();
  }

  protected limpiar(): void {
    this.texto.set('');
    this.estado.set('');
    this.entrada.set('');
    this.tipo.set('');
    this.cargar();
  }

  protected claseEstado(r: ReservaRecepcion): string {
    if (r.reserva.estado === 'CANCELADA') {
      return 'mal';
    }
    return r.reserva.estado === 'CONFIRMADA' ? 'ok' : 'aviso';
  }

  protected claseCobro(r: ReservaRecepcion): string {
    return r.reserva.estado !== 'CANCELADA' && r.importePendiente > 0 ? 'aviso' : '';
  }
}
