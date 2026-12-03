import { Route, Routes } from '@angular/router';
import { EnConstruccion } from './paginas/en-construccion/en-construccion';
import { Estado } from './paginas/estado/estado';
import { IniciarSesion } from './paginas/iniciar-sesion/iniciar-sesion';
import { Inicio } from './paginas/inicio/inicio';
import { NoEncontrada } from './paginas/no-encontrada/no-encontrada';

const HOTEL = 'Hotel Imperial';

/** Sección pendiente: al implementarla, sustituir la ruta por la de su componente. */
function pendiente(path: string, titulo: string): Route {
  return { path, component: EnConstruccion, title: `${titulo} · ${HOTEL}`, data: { titulo } };
}

export const routes: Routes = [
  { path: '', component: Inicio, title: HOTEL },
  pendiente('habitaciones', 'Habitaciones'),
  pendiente('salas', 'Salas de conferencias'),
  pendiente('instalaciones', 'Instalaciones'),
  pendiente('contacto', 'Contacto'),
  { path: 'iniciar-sesion', component: IniciarSesion, title: `Iniciar sesión · ${HOTEL}` },
  pendiente('recuperar-contrasena', 'Recuperar acceso'),
  pendiente('registro', 'Registrarse'),
  pendiente('aviso-legal', 'Aviso legal'),
  pendiente('privacidad', 'Política de privacidad'),
  pendiente('cookies', 'Política de cookies'),
  // Paneles de cada rol (RF-13): el control de acceso y su contenido llegan en #11
  pendiente('mi-cuenta', 'Mi cuenta'),
  pendiente('recepcion', 'Recepción'),
  pendiente('admin', 'Administración'),
  { path: 'estado', component: Estado, title: `Estado del sistema · ${HOTEL}` },
  { path: '**', component: NoEncontrada, title: `Página no encontrada · ${HOTEL}` },
];
