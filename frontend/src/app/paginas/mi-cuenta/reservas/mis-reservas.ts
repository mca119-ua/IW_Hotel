import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';
import { euros, fecha, rangoFechas } from '../../../catalogo/formato';
import { EstadoCarga } from '../../../catalogo/componentes/estado-carga/estado-carga';
import {
  MisReservas as DatosMisReservas,
  Reserva,
  ResultadoModificacion,
} from '../../../reservas/reservas.modelos';
import { ReservasService } from '../../../reservas/reservas.service';
import {
  descargar,
  efectoEnPagoTexto,
  estadoReservaTexto,
  fechaDe,
  horaDe,
  mensajeProblema,
  pagoReservaTexto,
  origenTexto,
  unidadSuplementoTexto,
} from '../../../reservas/formato-reserva';

type Pestana = 'futuras' | 'pasadas' | 'canceladas';

/**
 * Mis reservas (CU-16; RF-35): históricas separadas por estado, búsqueda por
 * localizador, detalle con desglose, justificante y calendario, y cambio de
 * fechas o cancelación hasta 48 h antes de la entrada (CU-15).
 */
@Component({
  imports: [ReactiveFormsModule, RouterLink, EstadoCarga],
  selector: 'app-mis-reservas',
  styleUrl: './mis-reservas.scss',
  templateUrl: './mis-reservas.html',
})
export class MisReservas implements OnInit {
  private readonly reservas = inject(ReservasService);

  protected readonly busqueda = inject(NonNullableFormBuilder).group({ localizador: [''] });
  protected readonly fechas = inject(NonNullableFormBuilder).group({
    entrada: [''],
    salida: [''],
    fecha: [''],
    horaInicio: [''],
    horaFin: [''],
    diaCompleto: [false],
  });
  protected readonly motivo = inject(NonNullableFormBuilder).control('');

  protected readonly datos = signal<DatosMisReservas | null>(null);
  protected readonly cargando = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);
  protected readonly pestana = signal<Pestana>('futuras');
  protected readonly pestanas = [
    { clave: 'futuras' as const, texto: 'Próximas' },
    { clave: 'pasadas' as const, texto: 'Pasadas' },
    { clave: 'canceladas' as const, texto: 'Canceladas' },
  ];

  protected readonly editando = signal<string | null>(null);
  protected readonly cambio = signal<ResultadoModificacion | null>(null);
  protected readonly guardandoCambio = signal(false);
  protected readonly cancelando = signal<string | null>(null);
  protected readonly guardandoCancelacion = signal(false);

  protected readonly euros = euros;
  protected readonly horaDe = horaDe;
  protected readonly fecha = fecha;
  protected readonly estadoReservaTexto = estadoReservaTexto;
  protected readonly pagoReservaTexto = pagoReservaTexto;
  protected readonly efectoEnPagoTexto = efectoEnPagoTexto;
  protected readonly origenTexto = origenTexto;
  protected readonly unidadSuplementoTexto = unidadSuplementoTexto;

  protected readonly visibles = computed(() => this.datos()?.[this.pestana()] ?? []);

  protected readonly totales = computed(() => {
    const datos = this.datos();
    return {
      futuras: datos?.futuras.length ?? 0,
      pasadas: datos?.pasadas.length ?? 0,
      canceladas: datos?.canceladas.length ?? 0,
    };
  });

  private peticion?: Subscription;

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(localizador?: string): void {
    const filtro = (localizador ?? this.busqueda.controls.localizador.value).trim();
    this.peticion?.unsubscribe();
    this.cargando.set(true);
    this.error.set(null);
    this.peticion = this.reservas.misReservas(filtro).subscribe({
      next: (datos) => {
        this.datos.set(datos);
        this.cargando.set(false);
        if (
          datos.futuras.length === 0 &&
          datos.pasadas.length === 0 &&
          datos.canceladas.length === 0
        ) {
          this.pestana.set('futuras');
        }
      },
      error: (e: unknown) => {
        this.error.set(
          mensajeProblema(
            e,
            'No se han podido cargar tus reservas. Comprueba tu conexión e inténtalo de nuevo.',
          ),
        );
        this.cargando.set(false);
      },
    });
  }

  protected buscar(): void {
    this.cargar();
  }

  protected limpiarBusqueda(): void {
    this.busqueda.reset({ localizador: '' });
    this.cargar('');
  }

  protected cambiarPestana(pestana: Pestana): void {
    this.pestana.set(pestana);
    this.cerrarPaneles();
  }

  protected editar(reserva: Reserva): void {
    this.cancelando.set(null);
    this.cambio.set(null);
    this.editando.set(reserva.localizador);
    this.fechas.reset({
      entrada: '',
      salida: '',
      fecha: '',
      horaInicio: '',
      horaFin: '',
      diaCompleto: false,
    });
    if (reserva.espacio.tipo === 'HABITACION') {
      this.fechas.patchValue({ entrada: fechaDe(reserva.inicio), salida: fechaDe(reserva.fin) });
    } else {
      this.fechas.patchValue({
        fecha: fechaDe(reserva.inicio),
        horaInicio: horaDe(reserva.inicio),
        horaFin: horaDe(reserva.fin),
        diaCompleto: reserva.diaCompleto === true,
      });
    }
  }

  protected calcularCambio(reserva: Reserva): void {
    const error = this.validarFechas(reserva);
    if (error) {
      this.error.set(error);
      return;
    }
    this.guardandoCambio.set(true);
    this.error.set(null);
    this.reservas.modificar(reserva.localizador, this.fechasDe(reserva), true).subscribe({
      next: (resultado) => {
        this.cambio.set(resultado);
        this.guardandoCambio.set(false);
      },
      error: (e: unknown) => {
        this.error.set(
          mensajeProblema(e, 'No se ha podido calcular el cambio. Inténtalo de nuevo.'),
        );
        this.guardandoCambio.set(false);
      },
    });
  }

  protected confirmarCambio(reserva: Reserva): void {
    const error = this.validarFechas(reserva);
    if (error) {
      this.error.set(error);
      return;
    }
    this.guardandoCambio.set(true);
    this.error.set(null);
    this.reservas.modificar(reserva.localizador, this.fechasDe(reserva), false).subscribe({
      next: () => {
        this.guardandoCambio.set(false);
        this.cerrarPaneles();
        this.aviso.set(`La reserva ${reserva.localizador} se ha actualizado.`);
        this.cargar();
      },
      error: (e: unknown) => {
        this.error.set(mensajeProblema(e, 'No se ha podido cambiar la reserva.'));
        this.guardandoCambio.set(false);
      },
    });
  }

  protected pedirCancelacion(reserva: Reserva): void {
    this.editando.set(null);
    this.cambio.set(null);
    this.motivo.reset('');
    this.cancelando.set(reserva.localizador);
  }

  protected confirmarCancelacion(reserva: Reserva): void {
    this.guardandoCancelacion.set(true);
    this.error.set(null);
    this.reservas.cancelar(reserva.localizador, this.motivo.value.trim() || undefined).subscribe({
      next: ({ pago }) => {
        this.guardandoCancelacion.set(false);
        this.cerrarPaneles();
        this.aviso.set(
          `La reserva ${reserva.localizador} se ha cancelado.` +
            (pago.enDevolucion > 0
              ? ` La devolución de ${euros(pago.enDevolucion)} a tu tarjeta está en curso.`
              : ''),
        );
        this.cargar();
      },
      error: (e: unknown) => {
        this.error.set(mensajeProblema(e, 'No se ha podido cancelar la reserva.'));
        this.guardandoCancelacion.set(false);
      },
    });
  }

  protected descargarJustificante(reserva: Reserva): void {
    this.reservas.justificante(reserva.localizador).subscribe({
      next: (blob) => descargar(blob, `justificante-${reserva.localizador}.pdf`),
      error: () => this.error.set('No se ha podido descargar el justificante. Inténtalo de nuevo.'),
    });
  }

  protected descargarCalendario(reserva: Reserva): void {
    this.reservas.calendario(reserva.localizador).subscribe({
      next: (blob) => descargar(blob, `reserva-${reserva.localizador}.ics`),
      error: () => this.error.set('No se ha podido descargar el calendario. Inténtalo de nuevo.'),
    });
  }

  protected cerrarPaneles(): void {
    this.editando.set(null);
    this.cambio.set(null);
    this.cancelando.set(null);
  }

  protected esHabitacion(reserva: Reserva): boolean {
    return reserva.espacio.tipo === 'HABITACION';
  }

  protected puedeGestionar(reserva: Reserva): boolean {
    return reserva.estado !== 'CANCELADA' && reserva.sePuedeCancelar;
  }

  protected resumenFechas(reserva: Reserva): string {
    if (reserva.espacio.tipo === 'HABITACION') {
      const noches = reserva.noches ?? 0;
      return `${rangoFechas(fechaDe(reserva.inicio), fechaDe(reserva.fin))} · ${noches} ${
        noches === 1 ? 'noche' : 'noches'
      }`;
    }
    const horario =
      reserva.diaCompleto === true
        ? 'día completo'
        : `${horaDe(reserva.inicio)} – ${horaDe(reserva.fin)}`;
    const horas = reserva.horas ?? 0;
    return `${fecha(fechaDe(reserva.inicio))} · ${horario} · ${horas} ${
      horas === 1 ? 'hora' : 'horas'
    }`;
  }

  protected fechaHora(iso: string): string {
    return `${fecha(fechaDe(iso))} a las ${horaDe(iso)}`;
  }

  protected diferencia(resultado: ResultadoModificacion): string {
    if (resultado.diferencia === 0) {
      return 'El precio no cambia.';
    }
    return resultado.diferencia > 0
      ? `Coste adicional: ${euros(resultado.diferencia)}.`
      : `Cuesta ${euros(Math.abs(resultado.diferencia))} menos.`;
  }

  private fechasDe(reserva: Reserva): {
    entrada?: string;
    salida?: string;
    fecha?: string;
    horaInicio?: string;
    horaFin?: string;
    diaCompleto?: boolean;
  } {
    const valores = this.fechas.getRawValue();
    if (reserva.espacio.tipo === 'HABITACION') {
      return { entrada: valores.entrada, salida: valores.salida };
    }
    if (valores.diaCompleto) {
      return { fecha: valores.fecha, diaCompleto: true };
    }
    return {
      fecha: valores.fecha,
      horaInicio: valores.horaInicio,
      horaFin: valores.horaFin,
    };
  }

  private validarFechas(reserva: Reserva): string | null {
    const valores = this.fechas.getRawValue();
    if (reserva.espacio.tipo === 'HABITACION') {
      if (!valores.entrada || !valores.salida) {
        return 'Indica la entrada y la salida.';
      }
      if (valores.salida <= valores.entrada) {
        return 'La salida debe ser posterior a la entrada.';
      }
      return null;
    }
    if (!valores.fecha) {
      return 'Indica la fecha de la sala.';
    }
    if (!valores.diaCompleto) {
      if (!valores.horaInicio || !valores.horaFin) {
        return 'Indica la hora de inicio y la de fin, o marca el día completo.';
      }
      if (valores.horaFin <= valores.horaInicio) {
        return 'La hora de fin debe ser posterior a la de inicio.';
      }
    }
    return null;
  }
}
