import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Subject, Subscription, catchError, forkJoin, map, of, switchMap } from 'rxjs';
import {
  Habitacion,
  NivelTemporada,
  OpcionHabitacion,
  Suplemento,
  Temporada,
  TipoHabitacion,
} from '../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../catalogo/catalogo.service';
import { EstadoCarga } from '../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../catalogo/componentes/estado-error/estado-error';
import {
  euros,
  hoyISO,
  nivelTexto,
  precioEnTemporada,
  sumarDias,
  temporadaDe,
  urlFoto,
} from '../../catalogo/formato';
import { mensajeProblema } from '../../reservas/formato-reserva';
import { caracteristicas, plantasTexto, resumirTipos } from '../habitaciones/habitaciones.modelos';
import {
  ErroresFechas,
  anioDe,
  fotosGaleria,
  periodosTexto,
  tramosDesglose,
  validarFechas,
} from './detalle-habitacion.modelos';

const NIVELES: NivelTemporada[] = ['BAJA', 'MEDIA', 'ALTA'];

interface Consulta {
  entrada: string;
  salida: string;
  huespedes: number;
}

/** Resultado de comprobar la disponibilidad del tipo para unas fechas. */
type Comprobacion =
  | { estado: 'comprobando' }
  | { estado: 'disponible'; opcion: OpcionHabitacion; noches: number }
  | { estado: 'completo' }
  | { estado: 'error'; mensaje: string };

/**
 * Detalle de un tipo de habitación (CU-01, CU-04; RF-11, RF-16, RF-18, RF-22; O-1, O-2):
 * galería, características, tarifas por temporada con la actual resaltada, régimen
 * y una caja que comprueba la disponibilidad del tipo y estima el total de la estancia.
 */
@Component({
  selector: 'app-detalle-habitacion',
  imports: [RouterLink, EstadoCarga, EstadoError],
  templateUrl: './detalle-habitacion.html',
  styleUrl: './detalle-habitacion.scss',
})
export class DetalleHabitacion {
  private readonly catalogo = inject(CatalogoService);
  private readonly route = inject(ActivatedRoute);

  /** Id del tipo de habitación, de la ruta `/habitaciones/:id`. */
  readonly id = input.required<string>();

  protected readonly hoy = hoyISO();
  protected readonly tipo = signal<TipoHabitacion | null>(null);
  protected readonly habitaciones = signal<Habitacion[]>([]);
  protected readonly regimenes = signal<Suplemento[]>([]);
  protected readonly temporadas = signal<Temporada[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);
  protected readonly noEncontrada = signal(false);
  protected readonly fotoElegida = signal(0);

  protected readonly entrada = signal(this.hoy);
  protected readonly salida = signal(sumarDias(this.hoy, 3));
  protected readonly huespedes = signal(2);
  protected readonly errores = signal<ErroresFechas>({});
  protected readonly comprobacion = signal<Comprobacion | null>(null);

  protected readonly euros = euros;
  protected readonly nivelTexto = nivelTexto;
  protected readonly niveles = NIVELES;

  protected readonly resumen = computed(() => {
    const tipo = this.tipo();
    return tipo ? (resumirTipos([tipo], this.habitaciones())[0] ?? null) : null;
  });

  protected readonly fotos = computed(() => {
    const fotos = fotosGaleria(this.habitaciones());
    return fotos.length > 0 ? fotos : [urlFoto(null)];
  });

  protected readonly fotoPrincipal = computed(
    () => this.fotos()[this.fotoElegida()] ?? this.fotos()[0],
  );

  /** Temporada de hoy, o null si hoy no cae en ningún periodo. */
  protected readonly temporadaActual = computed(() => temporadaDe(this.hoy, this.temporadas()));

  protected readonly precioActual = computed(() => {
    const tipo = this.tipo();
    return tipo ? precioEnTemporada(tipo.tarifas, this.temporadaActual()) : 0;
  });

  protected readonly opcionesHuespedes = computed(() => {
    const maximo = this.resumen()?.plazasMax ?? 2;
    return Array.from({ length: maximo }, (_, i) => i + 1);
  });

  protected readonly comprobando = computed(() => this.comprobacion()?.estado === 'comprobando');
  protected readonly completo = computed(() => this.comprobacion()?.estado === 'completo');

  protected readonly disponible = computed(() => {
    const comprobacion = this.comprobacion();
    return comprobacion?.estado === 'disponible' ? comprobacion : null;
  });

  protected readonly errorConsulta = computed(() => {
    const comprobacion = this.comprobacion();
    return comprobacion?.estado === 'error' ? comprobacion.mensaje : null;
  });

  protected readonly tramos = computed(() => {
    const disponible = this.disponible();
    return disponible ? tramosDesglose(disponible.opcion.desglose) : [];
  });

  /** Parámetros de «Reservar», los mismos que usa la página de disponibilidad. */
  protected readonly parametrosReserva = computed(() => ({
    tipo: 'habitacion',
    entrada: this.entrada(),
    salida: this.salida(),
    huespedes: String(this.huespedes()),
    tipoHabitacionId: this.id(),
  }));

  private readonly consultas = new Subject<Consulta>();
  private carga?: Subscription;

  constructor() {
    const params = this.route.snapshot.queryParamMap;
    const entrada = params.get('entrada');
    const salida = params.get('salida');
    const huespedes = Number(params.get('huespedes'));
    if (entrada && salida) {
      this.entrada.set(entrada);
      this.salida.set(salida);
    }
    if (Number.isInteger(huespedes) && huespedes > 0) {
      this.huespedes.set(huespedes);
    }

    // Cada cambio de fechas o huéspedes cancela la consulta anterior.
    this.consultas
      .pipe(
        switchMap((consulta) => this.consultarDisponibilidad(consulta)),
        takeUntilDestroyed(),
      )
      .subscribe((comprobacion) => this.comprobacion.set(comprobacion));

    effect(() => {
      const id = Number(this.id());
      untracked(() => this.cargar(id));
    });
  }

  protected cargar(id = Number(this.id())): void {
    this.carga?.unsubscribe();
    this.cargando.set(true);
    this.error.set(false);
    this.noEncontrada.set(false);
    this.fotoElegida.set(0);
    this.comprobacion.set(null);

    if (!Number.isInteger(id) || id <= 0) {
      this.noEncontrada.set(true);
      this.cargando.set(false);
      return;
    }

    this.carga = forkJoin({
      tipo: this.catalogo.tipoHabitacion(id),
      habitaciones: this.catalogo.habitaciones({ tipoId: id }),
      // Sin régimen ni temporadas la página sigue sirviendo; solo se ocultan esas partes.
      regimenes: this.catalogo.suplementos('HABITACION').pipe(catchError(() => of([]))),
      temporadas: this.catalogo.temporadas().pipe(catchError(() => of([]))),
    }).subscribe({
      next: ({ tipo, habitaciones, regimenes, temporadas }) => {
        this.tipo.set(tipo);
        this.habitaciones.set(habitaciones.filter((h) => h.activa));
        this.regimenes.set(regimenes);
        this.temporadas.set(temporadas);
        this.cargando.set(false);
        this.ajustarHuespedes();
        this.comprobar();
      },
      error: (error: unknown) => {
        if (error instanceof HttpErrorResponse && error.status === 404) {
          this.noEncontrada.set(true);
        } else {
          this.error.set(true);
        }
        this.cargando.set(false);
      },
    });
  }

  protected cambiarEntrada(event: Event): void {
    const entrada = (event.target as HTMLInputElement).value;
    this.entrada.set(entrada);
    // Si la salida deja de ser posterior, se propone la noche siguiente.
    if (entrada && this.salida() <= entrada) {
      this.salida.set(sumarDias(entrada, 1));
    }
    this.comprobar();
  }

  protected cambiarSalida(event: Event): void {
    this.salida.set((event.target as HTMLInputElement).value);
    this.comprobar();
  }

  protected cambiarHuespedes(event: Event): void {
    this.huespedes.set(Number((event.target as HTMLSelectElement).value));
    this.comprobar();
  }

  /** Comprueba la disponibilidad con las fechas elegidas; no borra lo escrito si hay errores. */
  protected comprobar(): void {
    const errores = validarFechas(this.entrada(), this.salida(), this.hoy);
    this.errores.set(errores);
    if (Object.keys(errores).length > 0) {
      this.comprobacion.set(null);
      return;
    }
    this.comprobacion.set({ estado: 'comprobando' });
    this.consultas.next({
      entrada: this.entrada(),
      salida: this.salida(),
      huespedes: this.huespedes(),
    });
  }

  protected elegirFoto(indice: number): void {
    this.fotoElegida.set(indice);
  }

  protected precioDe(nivel: NivelTemporada): number {
    const tipo = this.tipo();
    return tipo ? precioEnTemporada(tipo.tarifas, nivel) : 0;
  }

  protected periodosDe(nivel: NivelTemporada): string {
    const temporada = this.temporadas().find((t) => t.nivel === nivel);
    return temporada ? periodosTexto(temporada, anioDe(this.hoy)) : '';
  }

  protected caracteristicasTexto(): string {
    const resumen = this.resumen();
    return resumen ? caracteristicas(resumen) : '';
  }

  protected plantas(): string {
    const resumen = this.resumen();
    return resumen ? plantasTexto(resumen.plantas) : '';
  }

  protected precioRegimen(regimen: Suplemento): string {
    return `+${euros(regimen.precio)} / noche`;
  }

  protected noches(n: number): string {
    return n === 1 ? '1 noche' : `${n} noches`;
  }

  private consultarDisponibilidad(consulta: Consulta) {
    return this.catalogo
      .disponibilidadHabitaciones({ ...consulta, tipoId: Number(this.id()) })
      .pipe(
        map((datos): Comprobacion => {
          const opcion = datos.resultados.find((r) => r.tipo.id === Number(this.id()));
          return opcion
            ? { estado: 'disponible', opcion, noches: datos.noches }
            : { estado: 'completo' };
        }),
        catchError((error: unknown) =>
          of<Comprobacion>({
            estado: 'error',
            mensaje:
              error instanceof HttpErrorResponse && error.status === 422
                ? mensajeProblema(error, 'No se puede consultar la disponibilidad con esas fechas.')
                : 'No se ha podido comprobar la disponibilidad. Inténtalo de nuevo.',
          }),
        ),
      );
  }

  /** Si el tipo admite menos huéspedes de los elegidos, se ajusta al máximo. */
  private ajustarHuespedes(): void {
    const maximo = this.resumen()?.plazasMax;
    if (maximo && this.huespedes() > maximo) {
      this.huespedes.set(maximo);
    }
  }
}
