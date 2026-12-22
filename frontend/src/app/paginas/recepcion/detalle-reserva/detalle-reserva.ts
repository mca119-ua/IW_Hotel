import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { RouterLink } from '@angular/router';
import { EstadoCarga } from '../../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../../catalogo/componentes/estado-error/estado-error';
import { euros, fecha as fechaLarga, sumarDias } from '../../../catalogo/formato';
import {
  efectoEnPagoTexto,
  estadoReservaTexto,
  fechaDe,
  horaDe,
  mensajeProblema,
  origenTexto,
  unidadSuplementoTexto,
} from '../../../reservas/formato-reserva';
import { PeticionFechas, ResultadoModificacion } from '../../../reservas/reservas.modelos';
import {
  espacioTexto,
  historial,
  nombreCompleto,
  pagoTexto,
} from '../../../recepcion/formato-recepcion';
import { ReservaRecepcion } from '../../../recepcion/recepcion.modelos';
import { RecepcionService } from '../../../recepcion/recepcion.service';
import { NavRecepcion } from '../nav-recepcion';

type Accion = 'modificar' | 'cancelar' | 'cobrar' | null;

/**
 * Detalle de una reserva para recepción (CU-15, CU-21, CU-22; RF-25, RF-26, RF-36, RF-37;
 * mockup 4, pantalla 6): cliente, estancia, precio, origen, quién la creó e historial. Recepción
 * puede modificar las fechas o cancelar en cualquier momento (sin el límite de 48 h del cliente)
 * y registrar el cobro en el hotel.
 */
@Component({
  selector: 'app-detalle-reserva',
  imports: [RouterLink, NavRecepcion, EstadoCarga, EstadoError],
  templateUrl: './detalle-reserva.html',
  styleUrl: './detalle-reserva.scss',
})
export class DetalleReserva {
  private readonly recepcion = inject(RecepcionService);

  /** Localizador, de la ruta `/recepcion/reservas/:localizador`. */
  readonly localizador = input.required<string>();

  protected readonly datos = signal<ReservaRecepcion | null>(null);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);
  protected readonly noEncontrada = signal(false);
  protected readonly accion = signal<Accion>(null);
  protected readonly enviando = signal(false);
  protected readonly errorAccion = signal<string | null>(null);
  protected readonly exito = signal<string | null>(null);

  // Modificar fechas
  protected readonly entrada = signal('');
  protected readonly salida = signal('');
  protected readonly fechaSala = signal('');
  protected readonly horaInicio = signal('09:00');
  protected readonly horaFin = signal('13:00');
  protected readonly diaCompleto = signal(false);
  protected readonly simulacion = signal<ResultadoModificacion | null>(null);

  // Cancelar y cobrar
  protected readonly motivo = signal('');
  protected readonly importe = signal('');

  protected readonly euros = euros;
  protected readonly efectoEnPagoTexto = efectoEnPagoTexto;
  protected readonly nombreCompleto = nombreCompleto;
  protected readonly estadoTexto = estadoReservaTexto;
  protected readonly origenTexto = origenTexto;
  protected readonly unidadTexto = unidadSuplementoTexto;
  protected readonly horaDe = horaDe;

  protected readonly reserva = computed(() => this.datos()?.reserva ?? null);
  protected readonly esHabitacion = computed(() => this.reserva()?.espacio.tipo === 'HABITACION');
  protected readonly activa = computed(() => {
    const reserva = this.reserva();
    return !!reserva && reserva.estado !== 'CANCELADA';
  });
  protected readonly eventos = computed(() => {
    const datos = this.datos();
    return datos ? historial(datos) : [];
  });

  constructor() {
    effect(() => {
      this.localizador();
      untracked(() => this.cargar());
    });
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set(false);
    this.noEncontrada.set(false);
    this.recepcion.reserva(this.localizador()).subscribe({
      next: (datos) => {
        this.datos.set(datos);
        this.noEncontrada.set(datos === null);
        this.cargando.set(false);
      },
      error: () => {
        this.error.set(true);
        this.cargando.set(false);
      },
    });
  }

  protected espacio(): string {
    const reserva = this.reserva();
    return reserva ? espacioTexto(reserva) : '';
  }

  protected pago(): string {
    const datos = this.datos();
    return datos ? pagoTexto(datos) : '';
  }

  protected fechaHora(iso: string): string {
    return `${fechaLarga(fechaDe(iso))}, ${horaDe(iso)}`;
  }

  protected fechaEvento(iso: string): string {
    const instante = new Date(iso);
    return new Intl.DateTimeFormat('es-ES', {
      day: 'numeric',
      month: 'short',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    }).format(instante);
  }

  // ───────────── Acciones ─────────────

  protected abrir(accion: Accion): void {
    const reserva = this.reserva();
    this.accion.set(accion);
    this.errorAccion.set(null);
    this.exito.set(null);
    this.simulacion.set(null);
    if (!reserva) {
      return;
    }
    if (accion === 'modificar') {
      this.entrada.set(fechaDe(reserva.inicio));
      this.salida.set(fechaDe(reserva.fin));
      this.fechaSala.set(fechaDe(reserva.inicio));
      this.diaCompleto.set(!!reserva.diaCompleto);
      if (!reserva.diaCompleto && reserva.espacio.tipo === 'SALA') {
        this.horaInicio.set(horaDe(reserva.inicio));
        this.horaFin.set(horaDe(reserva.fin));
      }
    } else if (accion === 'cancelar') {
      this.motivo.set('');
    } else if (accion === 'cobrar') {
      this.importe.set(String(this.datos()?.importePendiente ?? ''));
    }
  }

  protected valor(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected cambiarEntrada(valor: string): void {
    this.entrada.set(valor);
    if (valor && this.salida() <= valor) {
      this.salida.set(sumarDias(valor, 1));
    }
    this.simulacion.set(null);
  }

  protected cambiarFechaModificacion(
    campo: 'salida' | 'fechaSala' | 'horaInicio' | 'horaFin',
    valor: string,
  ): void {
    this[campo].set(valor);
    this.simulacion.set(null);
  }

  protected cambiarDiaCompleto(event: Event): void {
    this.diaCompleto.set((event.target as HTMLInputElement).checked);
    this.simulacion.set(null);
  }

  /** Primero se simula el cambio para ver la diferencia de precio; después se confirma. */
  protected simular(): void {
    this.modificar(true);
  }

  protected confirmarModificacion(): void {
    this.modificar(false);
  }

  protected confirmarCancelacion(): void {
    const datos = this.datos();
    if (!datos) {
      return;
    }
    this.empezar();
    this.recepcion
      .cancelarReserva(datos.reserva.localizador, this.motivo().trim() || undefined)
      .subscribe({
        next: () =>
          this.terminar(
            datos.reserva.estado === 'CONFIRMADA'
              ? 'Reserva cancelada. Se ha avisado al cliente por correo.'
              : 'Reserva cancelada.',
          ),
        error: (error: unknown) =>
          this.fallar(error, 'No se ha podido cancelar la reserva. Inténtalo de nuevo.'),
      });
  }

  protected confirmarCobro(): void {
    const datos = this.datos();
    if (!datos) {
      return;
    }
    const importe = Number(this.importe().replace(',', '.'));
    if (!Number.isFinite(importe) || importe <= 0) {
      this.errorAccion.set('Indica un importe mayor que 0.');
      return;
    }
    if (importe > datos.importePendiente) {
      this.errorAccion.set(
        `El importe no puede superar lo pendiente (${euros(datos.importePendiente)}).`,
      );
      return;
    }
    this.empezar();
    this.recepcion.registrarCobro(datos.reserva.localizador, importe).subscribe({
      next: (cobro) =>
        this.terminar(
          cobro.importePendiente > 0
            ? `Cobro de ${euros(cobro.importe)} registrado. Quedan ${euros(cobro.importePendiente)} pendientes.`
            : `Cobro de ${euros(cobro.importe)} registrado. La reserva está pagada.`,
        ),
      error: (error: unknown) =>
        this.fallar(error, 'No se ha podido registrar el cobro. Inténtalo de nuevo.'),
    });
  }

  private modificar(simular: boolean): void {
    const datos = this.datos();
    if (!datos) {
      return;
    }
    const fechas = this.fechasPedidas();
    if (!fechas) {
      return;
    }
    this.empezar();
    this.recepcion.modificarReserva(datos.reserva.localizador, fechas, simular).subscribe({
      next: (resultado) => {
        if (simular) {
          this.simulacion.set(resultado);
          this.enviando.set(false);
        } else {
          this.terminar('Fechas modificadas. Se ha avisado al cliente por correo.');
        }
      },
      error: (error: unknown) =>
        this.fallar(error, 'No se puede hacer ese cambio de fechas. Inténtalo de nuevo.'),
    });
  }

  /** Fechas del formulario de modificación, o null (con el error a la vista) si no son válidas. */
  private fechasPedidas(): PeticionFechas | null {
    if (this.esHabitacion()) {
      if (!this.entrada() || !this.salida() || this.salida() <= this.entrada()) {
        this.errorAccion.set('La salida debe ser posterior a la entrada.');
        return null;
      }
      return { entrada: this.entrada(), salida: this.salida() };
    }
    if (!this.fechaSala()) {
      this.errorAccion.set('Indica la fecha.');
      return null;
    }
    if (this.diaCompleto()) {
      return { fecha: this.fechaSala(), diaCompleto: true };
    }
    if (this.horaFin() <= this.horaInicio()) {
      this.errorAccion.set('La hora de fin debe ser posterior a la de inicio.');
      return null;
    }
    return { fecha: this.fechaSala(), horaInicio: this.horaInicio(), horaFin: this.horaFin() };
  }

  private empezar(): void {
    this.enviando.set(true);
    this.errorAccion.set(null);
  }

  private terminar(mensaje: string): void {
    this.enviando.set(false);
    this.accion.set(null);
    this.simulacion.set(null);
    this.exito.set(mensaje);
    this.cargar();
  }

  /** El error se explica sin cerrar el formulario ni borrar lo escrito (RNF-09). */
  private fallar(error: unknown, porDefecto: string): void {
    this.enviando.set(false);
    this.errorAccion.set(mensajeProblema(error, porDefecto));
  }
}
