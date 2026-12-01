import { Route, Routes } from '@angular/router';
import { EnConstruccion } from './paginas/en-construccion/en-construccion';
import { Estado } from './paginas/estado/estado';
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
  pendiente('iniciar-sesion', 'Iniciar sesión'),
  pendiente('registro', 'Registrarse'),
  pendiente('aviso-legal', 'Aviso legal'),
  pendiente('privacidad', 'Política de privacidad'),
  pendiente('cookies', 'Política de cookies'),
  { path: 'estado', component: Estado, title: `Estado del sistema · ${HOTEL}` },
  { path: '**', component: NoEncontrada, title: `Página no encontrada · ${HOTEL}` },
];
