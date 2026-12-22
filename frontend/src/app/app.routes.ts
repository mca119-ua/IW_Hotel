import { Type } from '@angular/core';
import { Route, Routes } from '@angular/router';
import { AccesoDenegado } from './paginas/acceso-denegado/acceso-denegado';
import { Contacto } from './paginas/contacto/contacto';
import { ElegirContrasena } from './paginas/elegir-contrasena/elegir-contrasena';
import { EnConstruccion } from './paginas/en-construccion/en-construccion';
import { Estado } from './paginas/estado/estado';
import { IniciarSesion } from './paginas/iniciar-sesion/iniciar-sesion';
import { Inicio } from './paginas/inicio/inicio';
import { Instalaciones } from './paginas/instalaciones/instalaciones';
import { AvisoLegal } from './paginas/legal/aviso-legal';
import { Cookies } from './paginas/legal/cookies';
import { Privacidad } from './paginas/legal/privacidad';
import { MiPerfil } from './paginas/mi-cuenta/perfil/mi-perfil';
import { MiPrivacidad } from './paginas/mi-cuenta/privacidad/mi-privacidad';
import { MisReservas } from './paginas/mi-cuenta/reservas/mis-reservas';
import { NoEncontrada } from './paginas/no-encontrada/no-encontrada';
import { Area, AREAS, Panel } from './paginas/panel/panel';
import { RecuperarContrasena } from './paginas/recuperar-contrasena/recuperar-contrasena';
import { Registro } from './paginas/registro/registro';
import { Salas } from './paginas/salas/salas';
import { Rol } from './seguridad/auth.modelos';
import { autenticado, conRol } from './seguridad/guards';

const HOTEL = 'Hotel Imperial';

/** Sección pendiente: al implementarla, sustituir la ruta por la de su componente. */
function pendiente(path: string, titulo: string): Route {
  return { path, component: EnConstruccion, title: `${titulo} · ${HOTEL}`, data: { titulo } };
}

/** Secciones ya implementadas de las zonas privadas; el resto se marcan como «Próximamente». */
const SECCIONES_IMPLEMENTADAS: Record<string, Type<unknown>> = {
  '/mi-cuenta/reservas': MisReservas,
  '/mi-cuenta/perfil': MiPerfil,
  '/mi-cuenta/privacidad': MiPrivacidad,
};

type Cargador = () => Promise<Type<unknown>>;

/** Secciones implementadas que se cargan bajo demanda (no engordan el bundle inicial). */
const SECCIONES_DIFERIDAS: Record<string, Cargador> = {
  '/recepcion/hoy': () =>
    import('./paginas/recepcion/hoy/recepcion-hoy').then((m) => m.RecepcionHoy),
  '/recepcion/reservas': () =>
    import('./paginas/recepcion/reservas/recepcion-reservas').then((m) => m.RecepcionReservas),
  '/recepcion/clientes': () =>
    import('./paginas/recepcion/clientes/recepcion-clientes').then((m) => m.RecepcionClientes),
  '/recepcion/bloqueos': () =>
    import('./paginas/recepcion/bloqueos/recepcion-bloqueos').then((m) => m.RecepcionBloqueos),
  '/admin/mensajes': () =>
    import('./paginas/admin/mensajes/mensajes-contacto').then((m) => m.MensajesContacto),
  '/admin/informes': () =>
    import('./paginas/admin/informes/informes-admin').then((m) => m.InformesAdmin),
  '/admin/catalogo': () =>
    import('./paginas/admin/catalogo/catalogo-admin').then((m) => m.CatalogoAdmin),
  '/admin/usuarios': () =>
    import('./paginas/admin/usuarios/usuarios-admin').then((m) => m.UsuariosAdmin),
};

/** Página principal del webmaster, en lugar del panel común. */
const cargarPanelAdmin: Cargador = () =>
  import('./paginas/admin/panel-admin/panel-admin').then((m) => m.PanelAdmin);

/** Páginas de recepción que no están en el panel pero viven en su zona (mismo guard). */
const RUTAS_RECEPCION: Route[] = [
  {
    path: 'reservas/nueva',
    loadComponent: () =>
      import('./paginas/recepcion/nueva-reserva/nueva-reserva').then((m) => m.NuevaReserva),
    title: `Nueva reserva · ${HOTEL}`,
  },
  {
    path: 'reservas/:localizador',
    loadComponent: () =>
      import('./paginas/recepcion/detalle-reserva/detalle-reserva').then((m) => m.DetalleReserva),
    title: `Reserva · ${HOTEL}`,
  },
];

/**
 * Zona privada de un rol (RF-03, RF-13): su panel y sus secciones, todas protegidas por el mismo guard.
 * Las secciones aún no implementadas se marcan como «Próximamente» en el panel.
 */
function zonaPrivada(
  path: string,
  area: Area,
  rol: Rol,
  { extra = [], inicio }: { extra?: Route[]; inicio?: Cargador } = {},
): Route {
  const config = AREAS[area];
  const secciones: Route[] = config.accesos
    .filter((a) => a.ruta.startsWith(`/${path}/`))
    .map((a) => {
      const relativa = a.ruta.slice(path.length + 2);
      const componente = SECCIONES_IMPLEMENTADAS[a.ruta];
      const cargador = SECCIONES_DIFERIDAS[a.ruta];
      const comun = { path: relativa, title: `${a.titulo} · ${HOTEL}`, data: { titulo: a.titulo } };
      if (componente) {
        return { ...comun, component: componente };
      }
      return cargador ? { ...comun, loadComponent: cargador } : pendiente(relativa, a.titulo);
    });
  return {
    path,
    canActivate: [conRol(rol)],
    canActivateChild: [conRol(rol)],
    children: [
      {
        path: '',
        title: `${config.nombre} · ${HOTEL}`,
        ...(inicio ? { loadComponent: inicio } : { component: Panel, data: { area } }),
      },
      ...extra,
      ...secciones,
    ],
  };
}

export const routes: Routes = [
  // ───────────── Web pública: accesible sin iniciar sesión (RF-12) ─────────────
  { path: '', component: Inicio, title: HOTEL },
  {
    path: 'habitaciones',
    loadComponent: () => import('./paginas/habitaciones/habitaciones').then((m) => m.Habitaciones),
    title: `Habitaciones · ${HOTEL}`,
  },
  {
    path: 'habitaciones/:id',
    loadComponent: () =>
      import('./paginas/detalle-habitacion/detalle-habitacion').then((m) => m.DetalleHabitacion),
    title: `Habitación · ${HOTEL}`,
  },
  { path: 'salas', component: Salas, title: `Salas de conferencias · ${HOTEL}` },
  { path: 'instalaciones', component: Instalaciones, title: `Instalaciones · ${HOTEL}` },
  {
    path: 'disponibilidad',
    loadComponent: () =>
      import('./paginas/disponibilidad/disponibilidad').then((m) => m.Disponibilidad),
    title: `Disponibilidad · ${HOTEL}`,
  },
  {
    path: 'reserva',
    loadComponent: () => import('./paginas/reserva/reserva').then((m) => m.ReservaWeb),
    title: `Reserva · ${HOTEL}`,
  },
  {
    path: 'reserva/:localizador/pago',
    canActivate: [autenticado],
    loadComponent: () =>
      import('./paginas/pago-reserva/pago-reserva').then((m) => m.PagoReservaTarjeta),
    title: `Pago de la reserva · ${HOTEL}`,
  },
  { path: 'contacto', component: Contacto, title: `Contacto · ${HOTEL}` },
  { path: 'iniciar-sesion', component: IniciarSesion, title: `Iniciar sesión · ${HOTEL}` },
  {
    path: 'recuperar-contrasena',
    component: RecuperarContrasena,
    title: `Recuperar acceso · ${HOTEL}`,
  },
  {
    path: 'activar',
    component: ElegirContrasena,
    title: `Activar cuenta · ${HOTEL}`,
    data: { modo: 'activacion' },
  },
  {
    path: 'nueva-contrasena',
    component: ElegirContrasena,
    title: `Nueva contraseña · ${HOTEL}`,
    data: { modo: 'recuperacion' },
  },
  { path: 'registro', component: Registro, title: `Registrarse · ${HOTEL}` },
  { path: 'aviso-legal', component: AvisoLegal, title: `Aviso legal · ${HOTEL}` },
  { path: 'privacidad', component: Privacidad, title: `Política de privacidad · ${HOTEL}` },
  { path: 'cookies', component: Cookies, title: `Política de cookies · ${HOTEL}` },
  { path: 'estado', component: Estado, title: `Estado del sistema · ${HOTEL}` },

  // ───────────── Zonas privadas, por rol (RNF-02, RNF-04) ─────────────
  zonaPrivada('mi-cuenta', 'cliente', 'CLIENTE'),
  zonaPrivada('recepcion', 'recepcion', 'RECEPCION', { extra: RUTAS_RECEPCION }),
  zonaPrivada('admin', 'admin', 'WEBMASTER', { inicio: cargarPanelAdmin }),
  { path: 'acceso-denegado', component: AccesoDenegado, title: `Acceso denegado · ${HOTEL}` },

  { path: '**', component: NoEncontrada, title: `Página no encontrada · ${HOTEL}` },
];
