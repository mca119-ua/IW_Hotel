import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { EstadoCarga } from '../../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../../catalogo/componentes/estado-error/estado-error';
import { euros, hoyISO } from '../../../catalogo/formato';
import { fechaDe, mensajeProblema } from '../../../reservas/formato-reserva';
import { Reserva } from '../../../reservas/reservas.modelos';
import { espacioTexto, fechasTexto, nombreCompleto } from '../../../recepcion/formato-recepcion';
import {
  ClienteAlojado,
  ClienteRecepcion,
  ReservaRecepcion,
} from '../../../recepcion/recepcion.modelos';
import { RecepcionService } from '../../../recepcion/recepcion.service';
import { NavRecepcion } from '../nav-recepcion';

type Pestana = 'alojados' | 'directorio' | 'pendientes';

/**
 * Clientes para recepción (CU-22; RF-37; mockup 4, pantalla 7): quién está alojado hoy, el
 * directorio de clientes y los pagos pendientes, donde se registra el cobro en el hotel.
 */
@Component({
  selector: 'app-recepcion-clientes',
  imports: [RouterLink, NavRecepcion, EstadoCarga, EstadoError],
  templateUrl: './recepcion-clientes.html',
  styleUrl: './recepcion-clientes.scss',
})
export class RecepcionClientes implements OnInit {
  private readonly recepcion = inject(RecepcionService);

  protected readonly hoy = hoyISO();
  protected readonly pestana = signal<Pestana>('alojados');
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);

  protected readonly alojados = signal<ClienteAlojado[]>([]);
  protected readonly directorio = signal<ClienteRecepcion[]>([]);
  protected readonly pendientes = signal<ReservaRecepcion[]>([]);
  protected readonly buscar = signal('');

  /** Localizador cuyo cobro se está confirmando o registrando. */
  protected readonly cobrando = signal<string | null>(null);
  protected readonly enviando = signal(false);
  protected readonly errorCobro = signal<string | null>(null);
  protected readonly exito = signal<string | null>(null);

  protected readonly euros = euros;
  protected readonly nombreCompleto = nombreCompleto;
  protected readonly espacioTexto = espacioTexto;
  protected readonly fechasTexto = fechasTexto;

  ngOnInit(): void {
    this.cargar();
  }

  protected elegir(pestana: Pestana): void {
    if (pestana === this.pestana()) {
      return;
    }
    this.pestana.set(pestana);
    this.exito.set(null);
    this.cancelarCobro();
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set(false);
    const fallo = () => {
      this.error.set(true);
      this.cargando.set(false);
    };
    switch (this.pestana()) {
      case 'alojados':
        this.recepcion.clientesAlojados().subscribe({
          next: (lista) => this.listo(() => this.alojados.set(lista)),
          error: fallo,
        });
        break;
      case 'directorio':
        this.recepcion.clientes(this.buscar().trim() || undefined).subscribe({
          next: (lista) => this.listo(() => this.directorio.set(lista)),
          error: fallo,
        });
        break;
      case 'pendientes':
        this.recepcion.pagosPendientes().subscribe({
          next: (lista) => this.listo(() => this.pendientes.set(lista)),
          error: fallo,
        });
        break;
    }
  }

  protected escribirBusqueda(event: Event): void {
    this.buscar.set((event.target as HTMLInputElement).value);
  }

  protected buscarClientes(event: Event): void {
    event.preventDefault();
    this.cargar();
  }

  /** Situación de la estancia hoy: «Llega hoy», «Sale hoy» o «En estancia». */
  protected estancia(reserva: Reserva): string {
    if (fechaDe(reserva.inicio) === this.hoy) {
      return 'Llega hoy';
    }
    if (fechaDe(reserva.fin) === this.hoy) {
      return 'Sale hoy';
    }
    return 'En estancia';
  }

  protected pedirCobro(localizador: string): void {
    this.cobrando.set(localizador);
    this.errorCobro.set(null);
    this.exito.set(null);
  }

  protected cancelarCobro(): void {
    this.cobrando.set(null);
    this.errorCobro.set(null);
  }

  /** Cobra todo lo pendiente de la reserva (pago en el hotel, RF-37). */
  protected confirmarCobro(r: ReservaRecepcion): void {
    this.enviando.set(true);
    this.errorCobro.set(null);
    this.recepcion.registrarCobro(r.reserva.localizador).subscribe({
      next: (cobro) => {
        this.enviando.set(false);
        this.cobrando.set(null);
        this.exito.set(
          `Cobro de ${euros(cobro.importe)} registrado en la reserva ${cobro.localizador}.`,
        );
        this.cargar();
      },
      error: (error: unknown) => {
        this.enviando.set(false);
        this.errorCobro.set(mensajeProblema(error, 'No se ha podido registrar el cobro.'));
      },
    });
  }

  private listo(asignar: () => void): void {
    asignar();
    this.cargando.set(false);
  }
}
