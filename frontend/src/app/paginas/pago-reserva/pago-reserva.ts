import { HttpErrorResponse } from '@angular/common/http';
import {
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';
import { EstadoCarga } from '../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../catalogo/componentes/estado-error/estado-error';
import { euros, fecha, rangoFechas } from '../../catalogo/formato';
import { PasosReserva } from '../../reservas/componentes/pasos-reserva/pasos-reserva';
import { ReservaConfirmada } from '../../reservas/componentes/reserva-confirmada/reserva-confirmada';
import { fechaDe, horaDe, mensajeProblema } from '../../reservas/formato-reserva';
import { Reserva, TarjetaPrueba } from '../../reservas/reservas.modelos';
import { ReservasService } from '../../reservas/reservas.service';
import { parametrosSeleccion, seleccionDeReserva } from '../../reservas/seleccion-reserva';

/** Cada cuánto se consulta la reserva mientras no se sabe cómo ha acabado el pago. */
const REVISION_MS = 5000;

/**
 * Pago con tarjeta de una reserva retenida (CU-05; RF-15, RF-23, RF-24). El TPVV no tiene página de
 * pago: se elige una tarjeta de prueba y la API la cobra, sin pedir datos de tarjeta. Tiene su propia
 * dirección para poder recargarla o retomarla desde «Mis reservas» mientras dure la retención.
 */
@Component({
  selector: 'app-pago-reserva',
  imports: [RouterLink, EstadoCarga, EstadoError, PasosReserva, ReservaConfirmada],
  templateUrl: './pago-reserva.html',
  styleUrl: './pago-reserva.scss',
})
export class PagoReservaTarjeta {
  private readonly reservas = inject(ReservasService);

  /** Localizador, de la ruta `/reserva/:localizador/pago`. */
  readonly localizador = input.required<string>();

  protected readonly reserva = signal<Reserva | null>(null);
  protected readonly cargando = signal(true);
  protected readonly errorCarga = signal<string | null>(null);
  protected readonly tarjeta = signal<TarjetaPrueba>('ACEPTADA');
  protected readonly enviando = signal<'pago' | 'abandono' | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly sesionCaducada = signal(false);
  protected readonly abandonada = signal(false);
  /** El último cobro se quedó sin respuesta: puede acabar confirmándose solo. */
  private readonly sinRespuesta = signal(false);

  private readonly ahora = signal(Date.now());
  protected readonly segundos = computed(() => {
    const caducaEn = this.reserva()?.pago.caducaEn;
    return caducaEn ? Math.max(0, Math.ceil((Date.parse(caducaEn) - this.ahora()) / 1000)) : 0;
  });
  protected readonly reloj = computed(() => {
    const segundos = this.segundos();
    return `${Math.floor(segundos / 60)}:${String(segundos % 60).padStart(2, '0')}`;
  });

  protected readonly rechazada = computed(
    () => this.reserva()?.pago.estado === 'RECHAZADO' && this.enviando() !== 'pago',
  );

  /** Reserva cancelada sin haberse llegado a pagar. */
  protected readonly sinPagar = computed(() => this.reserva()?.pago.estado === 'CANCELADO');

  protected readonly otraVez = computed(() => {
    const reserva = this.reserva();
    return reserva ? parametrosSeleccion(seleccionDeReserva(reserva)) : {};
  });

  protected readonly fechas = computed(() => {
    const reserva = this.reserva();
    if (!reserva) {
      return '';
    }
    if (reserva.espacio.tipo === 'HABITACION') {
      return rangoFechas(fechaDe(reserva.inicio), fechaDe(reserva.fin));
    }
    const horario = reserva.diaCompleto
      ? 'día completo'
      : `${horaDe(reserva.inicio)} – ${horaDe(reserva.fin)}`;
    return `${fecha(fechaDe(reserva.inicio))} · ${horario}`;
  });

  protected readonly euros = euros;
  protected readonly horaDe = horaDe;

  private consulta?: Subscription;
  private ultimaConsulta = 0;

  constructor() {
    effect(() => {
      this.localizador();
      untracked(() => this.cargar());
    });
    const temporizador = setInterval(() => this.avanzar(), 1000);
    inject(DestroyRef).onDestroy(() => {
      clearInterval(temporizador);
      this.consulta?.unsubscribe();
    });
  }

  protected cargar(): void {
    this.reserva.set(null);
    this.cargando.set(true);
    this.errorCarga.set(null);
    this.error.set(null);
    this.abandonada.set(false);
    this.sinRespuesta.set(false);
    this.consultar((error) => {
      this.cargando.set(false);
      this.errorCarga.set(
        error instanceof HttpErrorResponse && error.status === 404
          ? `No tienes ninguna reserva con el localizador ${this.localizador()}.`
          : mensajeProblema(
              error,
              'No se ha podido cargar la reserva. Comprueba tu conexión e inténtalo de nuevo.',
            ),
      );
    });
  }

  protected pagar(): void {
    this.empezar('pago');
    this.reservas.pagar(this.localizador(), this.tarjeta()).subscribe({
      next: (reserva) => {
        this.sinRespuesta.set(false);
        this.terminar(reserva);
      },
      error: (error: unknown) => {
        const estado = error instanceof HttpErrorResponse ? error.status : 0;
        this.sinRespuesta.set(estado === 0 || estado >= 500);
        this.fallar(
          error,
          this.sinRespuesta()
            ? 'No hemos recibido respuesta del pago. Vuelve a intentarlo: aunque se hubiera cobrado, no se cobra dos veces.'
            : 'No se ha podido hacer el pago. Inténtalo de nuevo.',
        );
      },
    });
  }

  protected abandonar(): void {
    this.empezar('abandono');
    this.reservas.cancelar(this.localizador()).subscribe({
      next: (reserva) => {
        this.abandonada.set(true);
        this.terminar(reserva);
      },
      error: (error: unknown) =>
        this.fallar(error, 'No se ha podido cancelar la reserva. Inténtalo de nuevo.'),
    });
  }

  /** Cada segundo mueve la cuenta atrás y, si no se sabe cómo ha acabado el pago, lo consulta. */
  private avanzar(): void {
    this.ahora.set(Date.now());
    if (
      this.reserva()?.estado === 'PENDIENTE_PAGO' &&
      this.enviando() === null &&
      (this.segundos() === 0 || this.sinRespuesta()) &&
      Date.now() - this.ultimaConsulta >= REVISION_MS
    ) {
      this.consultar();
    }
  }

  private consultar(alFallar: (error: unknown) => void = () => undefined): void {
    this.ultimaConsulta = Date.now();
    this.consulta?.unsubscribe();
    this.consulta = this.reservas.consultar(this.localizador()).subscribe({
      next: (reserva) => {
        this.cargando.set(false);
        this.ahora.set(Date.now());
        this.reserva.set(reserva);
      },
      error: alFallar,
    });
  }

  private empezar(accion: 'pago' | 'abandono'): void {
    this.consulta?.unsubscribe();
    this.enviando.set(accion);
    this.error.set(null);
    this.sesionCaducada.set(false);
  }

  private terminar(reserva: Reserva): void {
    this.enviando.set(null);
    this.reserva.set(reserva);
  }

  private fallar(error: unknown, porDefecto: string): void {
    this.enviando.set(null);
    const estado = error instanceof HttpErrorResponse ? error.status : 0;
    if (estado === 401) {
      this.sesionCaducada.set(true);
      this.error.set('Tu sesión ha caducado. Vuelve a iniciar sesión para terminar el pago.');
      return;
    }
    this.error.set(estado === 0 || estado >= 500 ? porDefecto : mensajeProblema(error, porDefecto));
    if (estado === 409) {
      this.consultar(); // ha cambiado mientras tanto: se muestra cómo ha quedado
    }
  }
}
