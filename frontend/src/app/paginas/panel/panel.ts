import { Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../seguridad/auth.service';

export type Area = 'cliente' | 'recepcion' | 'admin';

interface Acceso {
  titulo: string;
  descripcion: string;
  ruta: string;
  /** false: la sección llega en otro sprint y se marca como «Próximamente». */
  disponible: boolean;
}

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
      { titulo: 'Mis reservas', descripcion: 'Próximas, pasadas y canceladas, con su detalle.', ruta: '/mi-cuenta/reservas', disponible: false },
      { titulo: 'Mi perfil', descripcion: 'Datos personales, contraseña, sesiones y privacidad.', ruta: '/mi-cuenta/perfil', disponible: false },
      { titulo: 'Reservar', descripcion: 'Busca habitaciones o salas disponibles.', ruta: '/habitaciones', disponible: true },
    ],
  },
  recepcion: {
    nombre: 'Recepción',
    descripcion: 'Llegadas, salidas, reservas y clientes del hotel.',
    accesos: [
      { titulo: 'Panel del día', descripcion: 'Llegadas, salidas, ocupación y bloqueos de hoy.', ruta: '/recepcion/hoy', disponible: false },
      { titulo: 'Reservas', descripcion: 'Buscar, crear, modificar o cancelar reservas.', ruta: '/recepcion/reservas', disponible: false },
      { titulo: 'Clientes', descripcion: 'Clientes alojados, directorio y cobros.', ruta: '/recepcion/clientes', disponible: false },
      { titulo: 'Bloqueos', descripcion: 'Bloquear y desbloquear habitaciones y salas.', ruta: '/recepcion/bloqueos', disponible: false },
    ],
  },
  admin: {
    nombre: 'Administración',
    descripcion: 'Mantenimiento del hotel e informes.',
    accesos: [
      { titulo: 'Catálogo', descripcion: 'Habitaciones, salas, tarifas, temporadas, suplementos e instalaciones.', ruta: '/admin/catalogo', disponible: false },
      { titulo: 'Usuarios', descripcion: 'Cuentas de clientes y del personal.', ruta: '/admin/usuarios', disponible: false },
      { titulo: 'Informes', descripcion: 'Reservas, ocupación, ingresos y uso de salas.', ruta: '/admin/informes', disponible: false },
      { titulo: 'Recepción', descripcion: 'El webmaster también puede hacer todo lo de recepción.', ruta: '/recepcion', disponible: true },
    ],
  },
};

/** Página principal de una zona privada: saludo, fecha y accesos a sus secciones (RF-13). */
@Component({
  imports: [RouterLink],
  selector: 'app-panel',
  styleUrl: './panel.scss',
  templateUrl: './panel.html',
})
export class Panel {
  /** Llega desde los datos de la ruta (withComponentInputBinding). */
  readonly area = input.required<Area>();

  protected readonly usuario = inject(AuthService).usuario;
  protected readonly config = computed(() => AREAS[this.area()]);
  protected readonly hoy = new Intl.DateTimeFormat('es-ES', {
    weekday: 'long',
    day: 'numeric',
    month: 'long',
    year: 'numeric',
  }).format(new Date());
}
