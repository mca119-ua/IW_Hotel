import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';
import {
  DisponibilidadHabitaciones,
  DisponibilidadSalas,
  OpcionHabitacion,
  OpcionSala,
  ProblemaApi,
  Sala,
} from '../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../catalogo/catalogo.service';
import { BuscadorDisponibilidad } from '../../catalogo/componentes/buscador-disponibilidad/buscador-disponibilidad';
import {
  BusquedaDisponibilidad,
  BusquedaSala,
  parametrosDeBusqueda,
} from '../../catalogo/componentes/buscador-disponibilidad/buscador-disponibilidad.modelos';
import { EstadoCarga } from '../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../catalogo/componentes/estado-error/estado-error';
import {
  euros,
  fecha,
  fechaCorta,
  hoyISO,
  nivelTexto,
  nochesEntre,
  rangoFechas,
  urlFoto,
} from '../../catalogo/formato';
import { leerBusqueda, leerSalaElegida, leerSalaSinFecha } from './disponibilidad.modelos';

type OrdenPrecio = 'asc' | 'desc';

interface FiltrosHabitacion {
  vistas: string;
  planta: string;
  precioMax: string;
}

/**
 * Resultados de la búsqueda de disponibilidad (CU-04; RF-04, RF-16, RF-17,
 * RF-19, RF-20). Los parámetros viajan en la URL para poder compartir la
 * búsqueda o volver atrás; los filtros se aplican en el servidor.
 */
@Component({
  selector: 'app-disponibilidad',
  imports: [RouterLink, BuscadorDisponibilidad, EstadoCarga, EstadoError],
  templateUrl: './disponibilidad.html',
  styleUrl: './disponibilidad.scss',
})
export class Disponibilidad {
  private readonly catalogo = inject(CatalogoService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  protected readonly busqueda = signal<BusquedaDisponibilidad | null>(null);
  protected readonly datosHabitaciones = signal<DisponibilidadHabitaciones | null>(null);
  protected readonly datosSalas = signal<DisponibilidadSalas | null>(null);
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly errorValidacion = signal(false);
  protected readonly editando = signal(false);

  protected readonly filtros = signal<FiltrosHabitacion>({ vistas: '', planta: '', precioMax: '' });
  protected readonly equipamiento = signal<string[]>([]);
  protected readonly orden = signal<OrdenPrecio>('asc');
  protected readonly vistas = signal<string[]>([]);
  protected readonly plantas = signal<number[]>([]);
  protected readonly equipos = signal<string[]>([]);

  /** Búsqueda de salas a falta de la fecha, para abrir el buscador ya relleno. */
  protected readonly sinFecha = signal<BusquedaSala | null>(null);
  /** Sala que el cliente eligió en la página de salas: sale la primera en los resultados. */
  private readonly salaElegidaId = signal<number | null>(null);
  private readonly salas = signal<Sala[]>([]);
  protected readonly salaElegida = computed(
    () => this.salas().find((sala) => sala.id === this.salaElegidaId()) ?? null,
  );

  protected readonly euros = euros;
  protected readonly fecha = fecha;
  protected readonly fechaCorta = fechaCorta;
  protected readonly nivelTexto = nivelTexto;
  protected readonly rangoFechas = rangoFechas;
  protected readonly urlFoto = urlFoto;

  protected readonly resumen = computed(() => {
    const busqueda = this.busqueda();
    if (!busqueda) {
      return '';
    }
    if (busqueda.modo === 'habitacion') {
      const noches = nochesEntre(busqueda.entrada, busqueda.salida);
      return `${rangoFechas(busqueda.entrada, busqueda.salida)} · ${noches} ${
        noches === 1 ? 'noche' : 'noches'
      } · ${busqueda.huespedes} ${busqueda.huespedes === 1 ? 'huésped' : 'huéspedes'}`;
    }
    const horario = busqueda.diaCompleto
      ? 'día completo'
      : `${busqueda.horaInicio ?? '—'} – ${busqueda.horaFin ?? '—'}`;
    return `${fecha(busqueda.fecha)} · ${horario} · ${busqueda.asistentes} ${
      busqueda.asistentes === 1 ? 'asistente' : 'asistentes'
    }`;
  });

  protected readonly habitacionesOrdenadas = computed(() =>
    this.ordenar(this.datosHabitaciones()?.resultados ?? [], (opcion) => opcion.precioTotal),
  );

  protected readonly salasOrdenadas = computed(() => {
    const opciones = this.ordenar(
      this.datosSalas()?.resultados ?? [],
      (opcion) => opcion.precioTotal,
    );
    return [
      ...opciones.filter((opcion) => this.esElegida(opcion)),
      ...opciones.filter((opcion) => !this.esElegida(opcion)),
    ];
  });

  /** La sala elegida no está entre las libres con esta búsqueda: se avisa y se ofrecen las demás. */
  protected readonly elegidaNoLibre = computed(() => {
    const datos = this.datosSalas();
    const sala = this.salaElegida();
    return datos && sala && !datos.resultados.some((opcion) => this.esElegida(opcion))
      ? sala
      : null;
  });

  protected readonly hayFiltros = computed(() => {
    const filtros = this.filtros();
    return (
      Boolean(filtros.vistas || filtros.planta || filtros.precioMax) ||
      this.equipamiento().length > 0
    );
  });

  private peticion?: Subscription;
  private opcionesHabitacionesCargadas = false;
  private opcionesSalasCargadas = false;

  constructor() {
    this.route.queryParamMap.pipe(takeUntilDestroyed()).subscribe((params) => {
      const busqueda = leerBusqueda(params);
      this.busqueda.set(busqueda);
      this.filtros.set({ vistas: '', planta: '', precioMax: '' });
      this.equipamiento.set(params.get('tipo') === 'sala' ? params.getAll('equipamiento') : []);
      this.salaElegidaId.set(leerSalaElegida(params));
      this.sinFecha.set(leerSalaSinFecha(params));
      this.editando.set(false);

      if (!busqueda) {
        this.datosHabitaciones.set(null);
        this.datosSalas.set(null);
        this.error.set(null);
        this.cargando.set(false);
        if (this.salaElegidaId()) {
          this.cargarOpcionesSalas(); // para mostrar el nombre de la sala
        }
        return;
      }
      this.cargar();
    });
  }

  protected alternarEdicion(): void {
    this.editando.update((editando) => !editando);
  }

  protected buscar(busqueda: BusquedaDisponibilidad): void {
    this.editando.set(false);
    void this.router.navigate(['/disponibilidad'], {
      queryParams: {
        ...parametrosDeBusqueda(busqueda),
        // Se conservan la sala elegida y el equipamiento exigido al poner o cambiar la fecha
        ...(busqueda.modo === 'sala'
          ? { salaId: this.salaElegidaId(), equipamiento: this.equipamiento() }
          : {}),
      },
    });
  }

  protected esElegida(opcion: OpcionSala): boolean {
    return opcion.sala.id === this.salaElegidaId();
  }

  /** Parámetros del botón «Reservar» de un tipo de habitación. */
  protected reservaHabitacion(opcion: OpcionHabitacion): Record<string, string> {
    const busqueda = this.busqueda();
    return busqueda
      ? { ...parametrosDeBusqueda(busqueda), tipoHabitacionId: String(opcion.tipo.id) }
      : {};
  }

  /** Parámetros del botón «Reservar sala» de una sala. */
  protected reservaSala(opcion: OpcionSala): Record<string, string> {
    const busqueda = this.busqueda();
    return busqueda ? { ...parametrosDeBusqueda(busqueda), salaId: String(opcion.sala.id) } : {};
  }

  protected recargar(): void {
    this.cargar();
  }

  protected cambiarVistas(event: Event): void {
    this.filtros.update((filtros) => ({
      ...filtros,
      vistas: (event.target as HTMLSelectElement).value,
    }));
    this.cargar();
  }

  protected cambiarPlanta(event: Event): void {
    this.filtros.update((filtros) => ({
      ...filtros,
      planta: (event.target as HTMLSelectElement).value,
    }));
    this.cargar();
  }

  protected cambiarPrecioMax(event: Event): void {
    this.filtros.update((filtros) => ({
      ...filtros,
      precioMax: (event.target as HTMLInputElement).value,
    }));
    this.cargar();
  }

  protected cambiarOrden(event: Event): void {
    this.orden.set((event.target as HTMLSelectElement).value === 'desc' ? 'desc' : 'asc');
  }

  protected alternarEquipamiento(nombre: string, marcado: boolean): void {
    this.equipamiento.update((equipamiento) =>
      marcado ? [...equipamiento, nombre] : equipamiento.filter((equipo) => equipo !== nombre),
    );
    this.cargar();
  }

  protected limpiarFiltros(): void {
    this.filtros.set({ vistas: '', planta: '', precioMax: '' });
    this.equipamiento.set([]);
    this.cargar();
  }

  private cargar(): void {
    const busqueda = this.busqueda();
    if (!busqueda) {
      return;
    }

    const errorValidacion = this.validar(busqueda);
    this.errorValidacion.set(errorValidacion !== null);
    if (errorValidacion) {
      this.error.set(errorValidacion);
      this.cargando.set(false);
      this.editando.set(true);
      return;
    }

    this.peticion?.unsubscribe();
    this.error.set(null);
    this.cargando.set(true);

    if (busqueda.modo === 'habitacion') {
      this.datosSalas.set(null);
      this.cargarOpcionesHabitaciones();
      const filtros = this.filtros();
      this.peticion = this.catalogo
        .disponibilidadHabitaciones({
          entrada: busqueda.entrada,
          salida: busqueda.salida,
          huespedes: busqueda.huespedes,
          vistas: filtros.vistas || undefined,
          planta: filtros.planta ? Number(filtros.planta) : undefined,
          precioMax: filtros.precioMax ? Number(filtros.precioMax) : undefined,
        })
        .subscribe({
          next: (datos) => {
            this.datosHabitaciones.set(datos);
            this.cargando.set(false);
          },
          error: (error: unknown) => {
            this.alFallar(error);
          },
        });
      return;
    }

    this.datosHabitaciones.set(null);
    this.cargarOpcionesSalas();
    this.peticion = this.catalogo
      .disponibilidadSalas({
        fecha: busqueda.fecha,
        horaInicio: busqueda.diaCompleto ? undefined : (busqueda.horaInicio ?? undefined),
        horaFin: busqueda.diaCompleto ? undefined : (busqueda.horaFin ?? undefined),
        diaCompleto: busqueda.diaCompleto || undefined,
        asistentes: busqueda.asistentes,
        equipamiento: this.equipamiento().length > 0 ? this.equipamiento() : undefined,
      })
      .subscribe({
        next: (datos) => {
          this.datosSalas.set(datos);
          this.cargando.set(false);
        },
        error: (error: unknown) => {
          this.alFallar(error);
        },
      });
  }

  private validar(busqueda: BusquedaDisponibilidad): string | null {
    if (busqueda.modo === 'habitacion') {
      if (busqueda.entrada < hoyISO()) {
        return 'La entrada no puede ser anterior a hoy.';
      }
      if (busqueda.salida <= busqueda.entrada) {
        return 'La salida debe ser posterior a la entrada.';
      }
      if (nochesEntre(busqueda.entrada, busqueda.salida) > 60) {
        return 'La estancia no puede superar las 60 noches.';
      }
      return null;
    }

    if (busqueda.fecha < hoyISO()) {
      return 'La fecha no puede ser anterior a hoy.';
    }
    if (
      !busqueda.diaCompleto &&
      busqueda.horaInicio &&
      busqueda.horaFin &&
      busqueda.horaFin <= busqueda.horaInicio
    ) {
      return 'La hora de fin debe ser posterior a la de inicio.';
    }
    return null;
  }

  private cargarOpcionesHabitaciones(): void {
    if (this.opcionesHabitacionesCargadas) {
      return;
    }
    this.opcionesHabitacionesCargadas = true;
    this.catalogo.habitaciones().subscribe({
      next: (habitaciones) => {
        this.vistas.set([...new Set(habitaciones.map((habitacion) => habitacion.vistas))].sort());
        this.plantas.set(
          [...new Set(habitaciones.map((habitacion) => habitacion.planta))].sort((a, b) => a - b),
        );
      },
      error: () => {
        this.opcionesHabitacionesCargadas = false;
      },
    });
  }

  private cargarOpcionesSalas(): void {
    if (this.opcionesSalasCargadas) {
      return;
    }
    this.opcionesSalasCargadas = true;
    this.catalogo.salas().subscribe({
      next: (salas) => {
        this.salas.set(salas);
        this.equipos.set([...new Set(salas.flatMap((sala) => sala.equipamiento))].sort());
      },
      error: () => {
        this.opcionesSalasCargadas = false;
      },
    });
  }

  private ordenar<T>(opciones: T[], precio: (opcion: T) => number): T[] {
    const orden = this.orden();
    return [...opciones].sort((a, b) =>
      orden === 'asc' ? precio(a) - precio(b) : precio(b) - precio(a),
    );
  }

  private alFallar(error: unknown): void {
    this.error.set(this.mensajeError(error));
    this.cargando.set(false);
    if (error instanceof HttpErrorResponse && error.status === 422) {
      this.editando.set(true);
    }
  }

  private mensajeError(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      const problema = error.error as ProblemaApi | null;
      if (error.status === 422) {
        const detalle =
          problema?.detail ?? problema?.title ?? problema?.errores?.[0]?.mensaje ?? null;
        return detalle
          ? `No se puede buscar esa disponibilidad: ${detalle}`
          : 'No se puede buscar esa disponibilidad con esos datos.';
      }
      return 'No se ha podido consultar la disponibilidad. Comprueba tu conexión e inténtalo de nuevo.';
    }
    return 'No se ha podido consultar la disponibilidad. Inténtalo de nuevo.';
  }
}
