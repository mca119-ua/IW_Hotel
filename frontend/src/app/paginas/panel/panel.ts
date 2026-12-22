import { Component, DestroyRef, computed, effect, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { fecha, rangoFechas } from '../../catalogo/formato';
import { fechaDe, horaDe, mensajeProblema } from '../../reservas/formato-reserva';
import { MisReservas, Reserva } from '../../reservas/reservas.modelos';
import { ReservasService } from '../../reservas/reservas.service';
import { AuthService } from '../../seguridad/auth.service';
import { Acceso, AccesosArea } from './accesos-area/accesos-area';

export type Area = 'cliente' | 'recepcion' | 'admin';

interface ConfigArea {
  nombre: string;
  descripcion: string;
  accesos: Acceso[];
}

/** Contenido provisional de cada zona privada (RF-13). Se completa en los bloques siguientes. */
export const AREAS: Record<Area, ConfigArea> = {
  cliente: {
    nombre: 'Mi cuenta',
    descripcion: 'Tus reservas y tus datos.',
    accesos: [
      {
        titulo: 'Mis reservas',
        descripcion: 'Próximas, pasadas y canceladas, con su detalle.',
        ruta: '/mi-cuenta/reservas',
        disponible: true,
      },
      {
        titulo: 'Mi perfil',
        descripcion: 'Datos personales, contraseña, sesiones y ofertas.',
        ruta: '/mi-cuenta/perfil',
        disponible: true,
      },
      {
        titulo: 'Privacidad y datos',
        descripcion: 'Descarga tus datos o elimina tu cuenta.',
        ruta: '/mi-cuenta/privacidad',
        disponible: true,
      },
      {
        titulo: 'Reservar',
        descripcion: 'Busca habitaciones o salas disponibles.',
        ruta: '/disponibilidad',
        disponible: true,
      },
    ],
  },
  recepcion: {
    nombre: 'Recepción',
    descripcion: 'Llegadas, salidas, reservas y clientes del hotel.',
    accesos: [
      {
        titulo: 'Panel del día',
        descripcion: 'Llegadas, salidas, ocupación y bloqueos de hoy.',
        ruta: '/recepcion/hoy',
        disponible: true,
      },
      {
        titulo: 'Reservas',
        descripcion: 'Buscar, crear, modificar o cancelar reservas.',
        ruta: '/recepcion/reservas',
        disponible: true,
      },
      {
        titulo: 'Clientes',
        descripcion: 'Clientes alojados, directorio y cobros.',
        ruta: '/recepcion/clientes',
        disponible: true,
      },
      {
        titulo: 'Bloqueos',
        descripcion: 'Bloquear y desbloquear habitaciones y salas.',
        ruta: '/recepcion/bloqueos',
        disponible: true,
      },
    ],
  },
  admin: {
    nombre: 'Administración',
    descripcion: 'Mantenimiento del hotel e informes.',
    accesos: [
      {
        titulo: 'Catálogo',
        descripcion:
          'Habitaciones, salas, tarifas, temporadas, suplementos, instalaciones y fotos.',
        ruta: '/admin/catalogo',
        disponible: true,
      },
      {
        titulo: 'Usuarios',
        descripcion: 'Cuentas de clientes y del personal.',
        ruta: '/admin/usuarios',
        disponible: false,
      },
      {
        titulo: 'Informes',
        descripcion: 'Reservas, ocupación, ingresos y uso de salas.',
        ruta: '/admin/informes',
        disponible: true,
      },
      {
        titulo: 'Mensajes',
        descripcion: 'Lo que se envía desde el formulario de contacto.',
        ruta: '/admin/mensajes',
        disponible: true,
      },
      {
        titulo: 'Recepción',
        descripcion: 'El webmaster también puede hacer todo lo de recepción.',
        ruta: '/recepcion',
        disponible: true,
      },
    ],
  },
};

/**
 * Página principal de las zonas de cliente y recepción: saludo, fecha y accesos a sus secciones
 * (RF-13). La del webmaster es PanelAdmin.
 */
@Component({
  imports: [RouterLink, AccesosArea],
  selector: 'app-panel',
  styleUrl: './panel.scss',
  templateUrl: './panel.html',
})
export class Panel {
  /** Llega desde los datos de la ruta (withComponentInputBinding). */
  readonly area = input.required<Area>();

  private readonly reservasService = inject(ReservasService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly usuario = inject(AuthService).usuario;
  protected readonly config = computed(() => AREAS[this.area()]);
  protected readonly hoy = new Intl.DateTimeFormat('es-ES', {
    weekday: 'long',
    day: 'numeric',
    month: 'long',
    year: 'numeric',
  }).format(new Date());

  /** Resumen de reservas del cliente (RF-13). */
  protected readonly esCliente = computed(() => this.area() === 'cliente');
  protected readonly resumen = signal<MisReservas | null>(null);
  protected readonly cargandoResumen = signal(false);
  protected readonly errorResumen = signal<string | null>(null);
  protected readonly proxima = computed(() => this.resumen()?.futuras[0] ?? null);

  constructor() {
    effect(() => {
      if (this.area() !== 'cliente') {
        return;
      }
      this.cargarResumen();
    });
  }

  protected cargarResumen(): void {
    this.cargandoResumen.set(true);
    this.errorResumen.set(null);
    this.reservasService
      .misReservas()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (resumen) => {
          this.resumen.set(resumen);
          this.cargandoResumen.set(false);
        },
        error: (e: unknown) => {
          this.errorResumen.set(mensajeProblema(e, 'No se han podido cargar tus reservas.'));
          this.cargandoResumen.set(false);
        },
      });
  }

  protected fechasProxima(reserva: Reserva): string {
    if (reserva.espacio.tipo === 'HABITACION') {
      return rangoFechas(fechaDe(reserva.inicio), fechaDe(reserva.fin));
    }
    const horario =
      reserva.diaCompleto === true
        ? 'día completo'
        : `${horaDe(reserva.inicio)} – ${horaDe(reserva.fin)}`;
    return `${fecha(fechaDe(reserva.inicio))} · ${horario}`;
  }
}
