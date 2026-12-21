import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Observable, catchError, forkJoin, map, of } from 'rxjs';
import {
  DisponibilidadHabitaciones,
  DisponibilidadSalas,
  OpcionHabitacion,
  OpcionSala,
  Suplemento,
  Unidad,
} from '../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../catalogo/catalogo.service';
import { BuscadorDisponibilidad } from '../../catalogo/componentes/buscador-disponibilidad/buscador-disponibilidad';
import {
  BusquedaDisponibilidad,
  parametrosDeBusqueda,
} from '../../catalogo/componentes/buscador-disponibilidad/buscador-disponibilidad.modelos';
import { EstadoCarga } from '../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../catalogo/componentes/estado-error/estado-error';
import { euros, fecha, nochesEntre, rangoFechas, unidadTexto } from '../../catalogo/formato';
import { mensajeProblema } from '../../reservas/formato-reserva';
import { PasosReserva } from '../../reservas/componentes/pasos-reserva/pasos-reserva';
import { ReservaConfirmada } from '../../reservas/componentes/reserva-confirmada/reserva-confirmada';
import { MetodoPago, PeticionReserva, Reserva } from '../../reservas/reservas.modelos';
import { ReservasService } from '../../reservas/reservas.service';
import {
  SeleccionReserva,
  leerSeleccion,
  limiteCancelacion,
  parametrosBusquedaDeSeleccion,
  parametrosSeleccion,
} from '../../reservas/seleccion-reserva';
import { AuthService } from '../../seguridad/auth.service';

/** Una línea del desglose de precio calculado en el navegador. */
interface LineaPrecio {
  id: number;
  nombre: string;
  unidad: Unidad;
  cantidad: number;
  precioUnitario: number;
  importe: number;
}

function aQuery(parametros: Record<string, string | boolean>): string {
  return new URLSearchParams(
    Object.entries(parametros).map(([clave, valor]) => [clave, String(valor)]),
  ).toString();
}

/**
 * Flujo de reserva web con pago en el hotel o con tarjeta (CU-05; RF-03, RF-14, RF-15,
 * RF-22, RF-23, RF-24, RF-39 a RF-42). La selección viaja en la URL para no
 * perderla al identificarse, y el precio se vuelve a comprobar al confirmar.
 * Con tarjeta, la reserva queda retenida y se paga en `/reserva/{localizador}/pago`.
 */
@Component({
  selector: 'app-reserva',
  imports: [
    RouterLink,
    BuscadorDisponibilidad,
    EstadoCarga,
    EstadoError,
    PasosReserva,
    ReservaConfirmada,
  ],
  templateUrl: './reserva.html',
  styleUrl: './reserva.scss',
})
export class ReservaWeb {
  private readonly catalogo = inject(CatalogoService);
  private readonly reservas = inject(ReservasService);
  private readonly auth = inject(AuthService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  protected readonly seleccion = signal<SeleccionReserva | null>(null);
  protected readonly cargando = signal(false);
  protected readonly errorCarga = signal<string | null>(null);
  protected readonly opcionHabitacion = signal<OpcionHabitacion | null>(null);
  protected readonly opcionSala = signal<OpcionSala | null>(null);
  protected readonly horas = signal(0);
  protected readonly suplementos = signal<Suplemento[]>([]);
  protected readonly seleccionados = signal<number[]>([]);
  protected readonly enviando = signal(false);
  protected readonly errorConfirmacion = signal<string | null>(null);
  protected readonly sesionCaducada = signal(false);
  protected readonly creada = signal<Reserva | null>(null);
  protected readonly metodoPago = signal<MetodoPago>('EN_HOTEL');
  protected readonly tarjetaDisponible = signal(false);
  protected readonly minutosParaPagar = signal(10);

  protected readonly usuario = this.auth.usuario;
  protected readonly autenticado = computed(
    () => this.usuario() !== null && this.auth.token() !== null,
  );
  protected readonly activo = computed(() => this.usuario()?.estado === 'ACTIVO');
  protected readonly paso = computed(() => {
    if (!this.seleccion()) {
      return 1;
    }
    if (!this.autenticado() || !this.activo()) {
      return 2;
    }
    return this.creada() ? 4 : 3;
  });

  protected readonly volver = computed(() => {
    const seleccion = this.seleccion();
    return seleccion ? `/reserva?${aQuery(parametrosSeleccion(seleccion))}` : '/reserva';
  });

  protected readonly enlaceBusqueda = computed(() => {
    const seleccion = this.seleccion();
    return seleccion
      ? `/disponibilidad?${aQuery(parametrosBusquedaDeSeleccion(seleccion))}`
      : '/disponibilidad';
  });

  protected readonly resumen = computed(() => {
    const seleccion = this.seleccion();
    if (!seleccion) {
      return '';
    }
    if (seleccion.modo === 'habitacion') {
      const noches = nochesEntre(seleccion.entrada, seleccion.salida);
      return `${rangoFechas(seleccion.entrada, seleccion.salida)} · ${noches} ${
        noches === 1 ? 'noche' : 'noches'
      } · ${seleccion.huespedes} ${seleccion.huespedes === 1 ? 'huésped' : 'huéspedes'}`;
    }
    const horario = seleccion.diaCompleto
      ? 'día completo'
      : `${seleccion.horaInicio ?? '—'} – ${seleccion.horaFin ?? '—'}`;
    return `${fecha(seleccion.fecha)} · ${horario} · ${seleccion.asistentes} ${
      seleccion.asistentes === 1 ? 'asistente' : 'asistentes'
    }`;
  });

  protected readonly nombreEspacio = computed(
    () => this.opcionHabitacion()?.tipo.nombre ?? this.opcionSala()?.sala.nombre ?? 'Tu reserva',
  );

  protected readonly noches = computed(() => {
    const seleccion = this.seleccion();
    return seleccion?.modo === 'habitacion' ? nochesEntre(seleccion.entrada, seleccion.salida) : 0;
  });

  protected readonly personas = computed(() => {
    const seleccion = this.seleccion();
    if (!seleccion) {
      return 1;
    }
    return seleccion.modo === 'habitacion' ? seleccion.huespedes : seleccion.asistentes;
  });

  protected readonly lineaEspacio = computed(() => {
    const habitacion = this.opcionHabitacion();
    if (habitacion) {
      const noches = this.noches();
      return {
        concepto: `Habitación · ${noches} ${noches === 1 ? 'noche' : 'noches'}`,
        importe: habitacion.precioTotal,
      };
    }
    const sala = this.opcionSala();
    if (sala) {
      return { concepto: `Sala · ${this.horas()} h`, importe: sala.precioTotal };
    }
    return { concepto: 'Espacio', importe: 0 };
  });

  protected readonly lineas = computed<LineaPrecio[]>(() => {
    const elegidos = this.seleccionados();
    return this.suplementos()
      .filter((suplemento) => elegidos.includes(suplemento.id))
      .map((suplemento) => {
        const cantidad = this.cantidadDe(suplemento);
        return {
          id: suplemento.id,
          nombre: suplemento.nombre,
          unidad: suplemento.unidad,
          cantidad,
          precioUnitario: suplemento.precio,
          importe: Math.round(suplemento.precio * cantidad * 100) / 100,
        };
      });
  });

  protected readonly total = computed(
    () =>
      Math.round(
        (this.lineaEspacio().importe +
          this.lineas().reduce((suma, linea) => suma + linea.importe, 0)) *
          100,
      ) / 100,
  );

  protected readonly limite = computed(() => {
    const seleccion = this.seleccion();
    return seleccion ? limiteCancelacion(seleccion) : '';
  });

  protected readonly puedeConfirmar = computed(
    () =>
      !this.enviando() &&
      !this.cargando() &&
      this.errorCarga() === null &&
      (this.opcionHabitacion() !== null || this.opcionSala() !== null),
  );

  protected readonly textoConfirmar = computed(() => {
    if (this.metodoPago() === 'TARJETA_TPVV') {
      return this.enviando() ? 'Reservando…' : 'Reservar y pagar';
    }
    return this.enviando() ? 'Confirmando…' : 'Confirmar reserva';
  });

  protected readonly euros = euros;
  protected readonly unidadTexto = unidadTexto;

  constructor() {
    this.route.queryParamMap.pipe(takeUntilDestroyed()).subscribe((params) => {
      this.seleccion.set(leerSeleccion(params));
      this.creada.set(null);
      this.errorConfirmacion.set(null);
      this.sesionCaducada.set(false);
      this.suplementos.set([]);
      this.seleccionados.set([]);
      this.opcionHabitacion.set(null);
      this.opcionSala.set(null);
      this.errorCarga.set(null);
      this.cargarSiProcede();
    });
  }

  protected buscar(busqueda: BusquedaDisponibilidad): void {
    void this.router.navigate(['/disponibilidad'], {
      queryParams: parametrosDeBusqueda(busqueda),
    });
  }

  protected recargar(): void {
    this.cargarSiProcede();
  }

  /** Elige un régimen de habitación (como mucho uno) o lo quita con null. */
  protected elegirRegimen(id: number | null): void {
    this.seleccionados.set(id === null ? [] : [id]);
  }

  protected alternarServicio(id: number, marcado: boolean): void {
    this.seleccionados.update((ids) =>
      marcado
        ? [...ids.filter((actual) => actual !== id), id]
        : ids.filter((actual) => actual !== id),
    );
  }

  protected estaElegido(id: number): boolean {
    return this.seleccionados().includes(id);
  }

  protected cantidadDe(suplemento: Suplemento): number {
    switch (suplemento.unidad) {
      case 'NOCHE':
        return this.noches();
      case 'PERSONA':
        return this.personas();
      case 'HORA':
        return this.horas();
      default:
        return 1;
    }
  }

  protected confirmar(): void {
    if (!this.puedeConfirmar()) {
      return;
    }
    this.enviando.set(true);
    this.errorConfirmacion.set(null);
    this.sesionCaducada.set(false);

    this.comprobarDisponibilidad().subscribe({
      next: (disponible) => {
        if (disponible) {
          this.crear();
        } else {
          this.enviando.set(false);
        }
      },
      error: (error: unknown) => {
        this.enviando.set(false);
        this.errorConfirmacion.set(
          mensajeProblema(
            error,
            'No se ha podido comprobar la disponibilidad. Revisa tu conexión e inténtalo de nuevo.',
          ),
        );
      },
    });
  }

  private cargarSiProcede(): void {
    if (!this.seleccion() || !this.autenticado() || !this.activo()) {
      return;
    }
    this.consultarTarjeta();
    this.cargar();
  }

  /** Si no se puede consultar, se ofrece solo el pago en el hotel. */
  private consultarTarjeta(): void {
    this.reservas
      .pagoTarjeta()
      .pipe(catchError(() => of({ disponible: false, minutosParaPagar: 0 })))
      .subscribe(({ disponible, minutosParaPagar }) => {
        this.tarjetaDisponible.set(disponible);
        this.minutosParaPagar.set(minutosParaPagar);
        if (!disponible) {
          this.metodoPago.set('EN_HOTEL');
        }
      });
  }

  private cargar(): void {
    const seleccion = this.seleccion();
    if (!seleccion) {
      return;
    }

    this.cargando.set(true);
    this.errorCarga.set(null);
    this.errorConfirmacion.set(null);
    this.seleccionados.set([]);
    this.opcionHabitacion.set(null);
    this.opcionSala.set(null);

    if (seleccion.modo === 'habitacion') {
      this.horas.set(0);
      forkJoin({
        datos: this.catalogo.disponibilidadHabitaciones({
          entrada: seleccion.entrada,
          salida: seleccion.salida,
          huespedes: seleccion.huespedes,
          tipoId: seleccion.tipoHabitacionId,
        }),
        suplementos: this.catalogo
          .suplementos('HABITACION')
          .pipe(catchError(() => of([] as Suplemento[]))),
      }).subscribe({
        next: ({ datos, suplementos }) => {
          const opcion = datos.resultados.find(
            (resultado) => resultado.tipo.id === seleccion.tipoHabitacionId,
          );
          this.aplicarHabitacion(opcion ?? null, suplementos);
        },
        error: (error: unknown) => this.alFallarCarga(error),
      });
      return;
    }

    this.catalogo
      .disponibilidadSalas({
        fecha: seleccion.fecha,
        horaInicio: seleccion.diaCompleto ? undefined : (seleccion.horaInicio ?? undefined),
        horaFin: seleccion.diaCompleto ? undefined : (seleccion.horaFin ?? undefined),
        diaCompleto: seleccion.diaCompleto || undefined,
        asistentes: seleccion.asistentes,
      })
      .subscribe({
        next: (datos) => {
          const opcion = datos.resultados.find(
            (resultado) => resultado.sala.id === seleccion.salaId,
          );
          if (!opcion) {
            this.errorCarga.set(
              'La sala elegida ya no está disponible en esa franja. Vuelve a consultar la disponibilidad.',
            );
            this.cargando.set(false);
            return;
          }
          this.horas.set(datos.horasFacturadas);
          this.opcionSala.set(opcion);
          this.suplementos.set(opcion.sala.servicios);
          this.cargando.set(false);
        },
        error: (error: unknown) => this.alFallarCarga(error),
      });
  }

  private aplicarHabitacion(opcion: OpcionHabitacion | null, suplementos: Suplemento[]): void {
    if (!opcion) {
      this.errorCarga.set(
        'Ese tipo de habitación ya no está disponible para las fechas elegidas. Vuelve a consultar la disponibilidad.',
      );
      this.cargando.set(false);
      return;
    }
    this.opcionHabitacion.set(opcion);
    this.suplementos.set(suplementos);
    this.horas.set(0);
    this.cargando.set(false);
  }

  private alFallarCarga(error: unknown): void {
    this.cargando.set(false);
    this.errorCarga.set(
      mensajeProblema(
        error,
        'No se ha podido comprobar la disponibilidad. Comprueba tu conexión e inténtalo de nuevo.',
      ),
    );
  }

  private comprobarDisponibilidad(): Observable<boolean> {
    const seleccion = this.seleccion()!;
    if (seleccion.modo === 'habitacion') {
      return this.catalogo
        .disponibilidadHabitaciones({
          entrada: seleccion.entrada,
          salida: seleccion.salida,
          huespedes: seleccion.huespedes,
          tipoId: seleccion.tipoHabitacionId,
        })
        .pipe(
          map((datos: DisponibilidadHabitaciones) => {
            if (
              !datos.resultados.some(
                (resultado) => resultado.tipo.id === seleccion.tipoHabitacionId,
              )
            ) {
              this.errorConfirmacion.set(
                'Ese tipo de habitación se acaba de ocupar. Vuelve a consultar la disponibilidad y elige otra opción; conservamos tus fechas.',
              );
              return false;
            }
            return true;
          }),
        );
    }

    return this.catalogo
      .disponibilidadSalas({
        fecha: seleccion.fecha,
        horaInicio: seleccion.diaCompleto ? undefined : (seleccion.horaInicio ?? undefined),
        horaFin: seleccion.diaCompleto ? undefined : (seleccion.horaFin ?? undefined),
        diaCompleto: seleccion.diaCompleto || undefined,
        asistentes: seleccion.asistentes,
      })
      .pipe(
        map((datos: DisponibilidadSalas) => {
          if (!datos.resultados.some((resultado) => resultado.sala.id === seleccion.salaId)) {
            this.errorConfirmacion.set(
              'La sala se acaba de ocupar en esa franja. Vuelve a consultar la disponibilidad y elige otra opción; conservamos tu selección.',
            );
            return false;
          }
          return true;
        }),
      );
  }

  private crear(): void {
    this.reservas.crear(this.peticion()).subscribe({
      next: (reserva) => {
        if (reserva.estado === 'PENDIENTE_PAGO') {
          // Sin dejar el formulario en el historial: al volver atrás se crearía otra reserva
          void this.router.navigate(['/reserva', reserva.localizador, 'pago'], {
            replaceUrl: true,
          });
          return;
        }
        this.enviando.set(false);
        this.creada.set(reserva);
      },
      error: (error: unknown) => {
        this.enviando.set(false);
        if (error instanceof HttpErrorResponse && error.status === 401) {
          this.sesionCaducada.set(true);
        }
        this.errorConfirmacion.set(this.mensajeConfirmacion(error));
      },
    });
  }

  private peticion(): PeticionReserva {
    const seleccion = this.seleccion()!;
    const suplementos = this.seleccionados();
    const extras = {
      ...(suplementos.length > 0 ? { suplementos } : {}),
      ...(this.metodoPago() === 'TARJETA_TPVV' ? { metodoPago: this.metodoPago() } : {}),
    };

    if (seleccion.modo === 'habitacion') {
      return {
        tipoHabitacionId: seleccion.tipoHabitacionId,
        entrada: seleccion.entrada,
        salida: seleccion.salida,
        personas: seleccion.huespedes,
        ...extras,
      };
    }
    return {
      salaId: seleccion.salaId,
      fecha: seleccion.fecha,
      ...(seleccion.diaCompleto
        ? { diaCompleto: true }
        : {
            horaInicio: seleccion.horaInicio ?? undefined,
            horaFin: seleccion.horaFin ?? undefined,
          }),
      personas: seleccion.asistentes,
      ...extras,
    };
  }

  private mensajeConfirmacion(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      if (error.status === 409) {
        return 'El espacio se acaba de ocupar. Vuelve a consultar la disponibilidad y elige otra opción; no hemos perdido tus datos.';
      }
      if (error.status === 401) {
        return 'Tu sesión ha caducado. Vuelve a iniciar sesión para confirmar la reserva; conservamos tu selección.';
      }
      if (error.status === 422) {
        return mensajeProblema(error, 'No se puede confirmar la reserva con esos datos.');
      }
    }
    return mensajeProblema(
      error,
      'No se ha podido confirmar la reserva. Comprueba tu conexión e inténtalo de nuevo.',
    );
  }
}
