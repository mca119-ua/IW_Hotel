import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Subscription, catchError, map, of } from 'rxjs';
import { OpcionHabitacion, OpcionSala, Suplemento } from '../../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../../catalogo/catalogo.service';
import { BuscadorDisponibilidad } from '../../../catalogo/componentes/buscador-disponibilidad/buscador-disponibilidad';
import { BusquedaDisponibilidad } from '../../../catalogo/componentes/buscador-disponibilidad/buscador-disponibilidad.modelos';
import { EstadoCarga } from '../../../catalogo/componentes/estado-carga/estado-carga';
import { euros, fecha as fechaLarga, rangoFechas } from '../../../catalogo/formato';
import { fechaDe, mensajeProblema, unidadSuplementoTexto } from '../../../reservas/formato-reserva';
import { nombreCompleto } from '../../../recepcion/formato-recepcion';
import {
  ClienteRecepcion,
  DatosClienteRecepcion,
  ReservaCreada,
} from '../../../recepcion/recepcion.modelos';
import { RecepcionService } from '../../../recepcion/recepcion.service';
import { NavRecepcion } from '../nav-recepcion';
import {
  ErroresCliente,
  Seleccion,
  cantidadSuplemento,
  importeSuplemento,
  pareceCorreo,
  peticionReserva,
  precioEspacio,
  totalEstimado,
  validarCliente,
} from './nueva-reserva.modelos';

type Paso = 1 | 2 | 3;

/** Resultados del paso 1: tipos de habitación o salas libres, con su precio. */
type Resultados =
  | { modo: 'habitacion'; noches: number; opciones: OpcionHabitacion[] }
  | { modo: 'sala'; horas: number; opciones: OpcionSala[] };

const CLIENTE_VACIO: DatosClienteRecepcion = { nombre: '', apellidos: '', email: '', telefono: '' };

/**
 * Reserva presencial o telefónica en tres pasos (CU-06 a CU-08; RF-05, RF-24; mockup 4,
 * pantallas 2 a 4): espacio y fechas, cliente (se reutiliza su cuenta si ya existe o se da de alta
 * y recibe el enlace de activación) y confirmación con régimen o servicios y pago en el hotel.
 */
@Component({
  selector: 'app-nueva-reserva',
  imports: [RouterLink, NavRecepcion, BuscadorDisponibilidad, EstadoCarga],
  templateUrl: './nueva-reserva.html',
  styleUrl: './nueva-reserva.scss',
})
export class NuevaReserva {
  private readonly catalogo = inject(CatalogoService);
  private readonly recepcion = inject(RecepcionService);

  protected readonly paso = signal<Paso>(1);

  // Paso 1: espacio y fechas
  protected readonly busqueda = signal<BusquedaDisponibilidad | null>(null);
  protected readonly resultados = signal<Resultados | null>(null);
  protected readonly buscando = signal(false);
  protected readonly errorBusqueda = signal<string | null>(null);
  protected readonly seleccion = signal<Seleccion | null>(null);

  // Paso 2: cliente
  protected readonly textoCliente = signal('');
  protected readonly coincidencias = signal<ClienteRecepcion[] | null>(null);
  protected readonly buscandoCliente = signal(false);
  protected readonly errorCliente = signal<string | null>(null);
  protected readonly altaNueva = signal(false);
  protected readonly datosCliente = signal<DatosClienteRecepcion>({ ...CLIENTE_VACIO });
  protected readonly erroresCliente = signal<ErroresCliente>({});
  protected readonly cliente = signal<DatosClienteRecepcion | null>(null);
  /** El cliente elegido ya tenía cuenta (no recibirá correo de alta). */
  protected readonly clienteExistente = signal(false);

  // Paso 3: confirmar
  protected readonly suplementosDisponibles = signal<Suplemento[]>([]);
  protected readonly elegidos = signal<number[]>([]);
  protected readonly enviarCorreo = signal(true);
  protected readonly creando = signal(false);
  protected readonly errorCreacion = signal<string | null>(null);
  protected readonly creada = signal<ReservaCreada | null>(null);

  protected readonly euros = euros;
  protected readonly nombreCompleto = nombreCompleto;
  protected readonly unidadTexto = unidadSuplementoTexto;

  protected readonly suplementosElegidos = computed(() =>
    this.suplementosDisponibles().filter((s) => this.elegidos().includes(s.id)),
  );

  protected readonly total = computed(() => {
    const seleccion = this.seleccion();
    return seleccion ? totalEstimado(seleccion, this.suplementosElegidos()) : 0;
  });

  private peticion?: Subscription;

  // ───────────── Paso 1 ─────────────

  protected buscarDisponibilidad(busqueda: BusquedaDisponibilidad): void {
    this.busqueda.set(busqueda);
    this.resultados.set(null);
    this.errorBusqueda.set(null);
    this.buscando.set(true);
    this.peticion?.unsubscribe();

    const consulta =
      busqueda.modo === 'habitacion'
        ? this.catalogo
            .disponibilidadHabitaciones({
              entrada: busqueda.entrada,
              salida: busqueda.salida,
              huespedes: busqueda.huespedes,
            })
            .pipe(
              map((d): Resultados => ({
                modo: 'habitacion',
                noches: d.noches,
                opciones: d.resultados,
              })),
            )
        : this.catalogo
            .disponibilidadSalas({
              fecha: busqueda.fecha,
              horaInicio: busqueda.horaInicio ?? undefined,
              horaFin: busqueda.horaFin ?? undefined,
              diaCompleto: busqueda.diaCompleto || undefined,
              asistentes: busqueda.asistentes,
            })
            .pipe(
              map((d): Resultados => ({
                modo: 'sala',
                horas: d.horasFacturadas,
                opciones: d.resultados,
              })),
            );

    this.peticion = consulta.subscribe({
      next: (resultados) => {
        this.resultados.set(resultados);
        this.buscando.set(false);
      },
      error: (error: unknown) => {
        this.errorBusqueda.set(
          mensajeProblema(
            error,
            'No se ha podido consultar la disponibilidad. Inténtalo de nuevo.',
          ),
        );
        this.buscando.set(false);
      },
    });
  }

  protected elegirHabitacion(opcion: OpcionHabitacion): void {
    const busqueda = this.busqueda();
    const resultados = this.resultados();
    if (busqueda?.modo !== 'habitacion' || resultados?.modo !== 'habitacion') {
      return;
    }
    this.elegir({ modo: 'habitacion', busqueda, noches: resultados.noches, opcion });
  }

  protected elegirSala(opcion: OpcionSala): void {
    const busqueda = this.busqueda();
    const resultados = this.resultados();
    if (busqueda?.modo !== 'sala' || resultados?.modo !== 'sala') {
      return;
    }
    this.elegir({ modo: 'sala', busqueda, horas: resultados.horas, opcion });
  }

  private elegir(seleccion: Seleccion): void {
    this.seleccion.set(seleccion);
    this.elegidos.set([]);
    this.paso.set(this.cliente() ? 3 : 2);
    this.cargarSuplementos(seleccion);
  }

  private cargarSuplementos(seleccion: Seleccion): void {
    if (seleccion.modo === 'sala') {
      this.suplementosDisponibles.set(seleccion.opcion.sala.servicios);
      return;
    }
    this.catalogo
      .suplementos('HABITACION')
      .pipe(catchError(() => of([])))
      .subscribe((suplementos) => this.suplementosDisponibles.set(suplementos));
  }

  // ───────────── Paso 2 ─────────────

  protected escribirCliente(event: Event): void {
    this.textoCliente.set((event.target as HTMLInputElement).value);
  }

  protected buscarCliente(event: Event): void {
    event.preventDefault();
    const texto = this.textoCliente().trim();
    if (!texto) {
      this.errorCliente.set('Escribe el correo o el teléfono del cliente.');
      return;
    }
    this.errorCliente.set(null);
    this.altaNueva.set(false);
    this.buscandoCliente.set(true);
    this.recepcion.clientes(texto).subscribe({
      next: (clientes) => {
        this.coincidencias.set(clientes.slice(0, 5));
        this.buscandoCliente.set(false);
      },
      error: (error: unknown) => {
        this.errorCliente.set(mensajeProblema(error, 'No se ha podido buscar el cliente.'));
        this.buscandoCliente.set(false);
      },
    });
  }

  protected usarCliente(c: ClienteRecepcion): void {
    this.cliente.set({
      nombre: c.nombre,
      apellidos: c.apellidos,
      email: c.email,
      ...(c.telefono ? { telefono: c.telefono } : {}),
    });
    this.clienteExistente.set(true);
    this.paso.set(3);
  }

  protected abrirAlta(): void {
    const texto = this.textoCliente().trim();
    this.datosCliente.set({
      ...CLIENTE_VACIO,
      email: pareceCorreo(texto) ? texto : '',
      telefono: !pareceCorreo(texto) && /^\+?[\d\s()-]+$/.test(texto) ? texto : '',
    });
    this.erroresCliente.set({});
    this.altaNueva.set(true);
  }

  protected escribirDato(campo: keyof DatosClienteRecepcion, event: Event): void {
    const valor = (event.target as HTMLInputElement).value;
    this.datosCliente.update((datos) => ({ ...datos, [campo]: valor }));
  }

  protected confirmarAlta(event: Event): void {
    event.preventDefault();
    const datos = this.datosCliente();
    const errores = validarCliente(datos);
    this.erroresCliente.set(errores);
    if (Object.keys(errores).length > 0) {
      return;
    }
    const telefono = datos.telefono?.trim();
    this.cliente.set({
      nombre: datos.nombre.trim(),
      apellidos: datos.apellidos.trim(),
      email: datos.email.trim(),
      ...(telefono ? { telefono } : {}),
    });
    this.clienteExistente.set(false);
    this.paso.set(3);
  }

  // ───────────── Paso 3 ─────────────

  /** Régimen de habitación: como mucho uno. Servicios de sala: varios. */
  protected alternarSuplemento(suplemento: Suplemento, event: Event): void {
    const marcado = (event.target as HTMLInputElement).checked;
    if (this.seleccion()?.modo === 'habitacion') {
      this.elegidos.set(marcado ? [suplemento.id] : []);
      return;
    }
    this.elegidos.update((ids) =>
      marcado ? [...ids, suplemento.id] : ids.filter((id) => id !== suplemento.id),
    );
  }

  protected crear(): void {
    const seleccion = this.seleccion();
    const cliente = this.cliente();
    if (!seleccion || !cliente) {
      return;
    }
    this.creando.set(true);
    this.errorCreacion.set(null);
    this.recepcion
      .crearReserva(peticionReserva(seleccion, cliente, this.elegidos(), this.enviarCorreo()))
      .subscribe({
        next: (creada) => {
          this.creada.set(creada);
          this.creando.set(false);
        },
        error: (error: unknown) => {
          this.errorCreacion.set(
            mensajeProblema(error, 'No se ha podido crear la reserva. Inténtalo de nuevo.'),
          );
          this.creando.set(false);
        },
      });
  }

  protected irAPaso(paso: Paso): void {
    this.errorCreacion.set(null);
    this.paso.set(paso);
  }

  protected empezarOtra(): void {
    this.paso.set(1);
    this.busqueda.set(null);
    this.resultados.set(null);
    this.seleccion.set(null);
    this.cliente.set(null);
    this.clienteExistente.set(false);
    this.coincidencias.set(null);
    this.textoCliente.set('');
    this.altaNueva.set(false);
    this.elegidos.set([]);
    this.enviarCorreo.set(true);
    this.creada.set(null);
  }

  // ───────────── Textos ─────────────

  protected resumenSeleccion(): string {
    const seleccion = this.seleccion();
    if (!seleccion) {
      return '';
    }
    if (seleccion.modo === 'habitacion') {
      const b = seleccion.busqueda;
      return `${rangoFechas(b.entrada, b.salida)} · ${this.noches(seleccion.noches)} · ${b.huespedes} ${
        b.huespedes === 1 ? 'huésped' : 'huéspedes'
      }`;
    }
    const b = seleccion.busqueda;
    const franja = b.diaCompleto ? 'día completo' : `${b.horaInicio}–${b.horaFin}`;
    return `${fechaLarga(b.fecha)} · ${franja} · ${b.asistentes} asistentes`;
  }

  protected nombreEspacio(): string {
    const seleccion = this.seleccion();
    if (!seleccion) {
      return '';
    }
    return seleccion.modo === 'habitacion'
      ? seleccion.opcion.tipo.nombre
      : seleccion.opcion.sala.nombre;
  }

  protected precioEspacio(): number {
    const seleccion = this.seleccion();
    return seleccion ? precioEspacio(seleccion) : 0;
  }

  protected lineaSuplemento(suplemento: Suplemento): string {
    const seleccion = this.seleccion();
    if (!seleccion) {
      return '';
    }
    return `${cantidadSuplemento(suplemento, seleccion)} × ${euros(suplemento.precio)}`;
  }

  protected importe(suplemento: Suplemento): number {
    const seleccion = this.seleccion();
    return seleccion ? importeSuplemento(suplemento, seleccion) : 0;
  }

  protected noches(n: number): string {
    return n === 1 ? '1 noche' : `${n} noches`;
  }

  protected fechaReserva(iso: string): string {
    return fechaLarga(fechaDe(iso));
  }
}
