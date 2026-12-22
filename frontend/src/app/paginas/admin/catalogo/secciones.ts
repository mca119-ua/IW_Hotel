import { Type } from '@angular/core';
import { AdminFotos } from './fotos/admin-fotos';
import { AdminHabitaciones } from './habitaciones/admin-habitaciones';
import { AdminInstalaciones } from './instalaciones/admin-instalaciones';
import { AdminSalas } from './salas/admin-salas';
import { AdminSuplementos } from './suplementos/admin-suplementos';
import { AdminTarifas } from './tarifas/admin-tarifas';
import { AdminTemporadas } from './temporadas/admin-temporadas';
import { AdminTipos } from './tipos/admin-tipos';

/** Una pestaña del mantenimiento del catálogo. */
export interface SeccionCatalogo {
  /** Valor de `?seccion=` en la URL. */
  clave: string;
  titulo: string;
  componente: Type<unknown>;
}

/**
 * Pestañas de `/admin/catalogo`. Para añadir otra basta con un elemento más aquí: la página
 * contenedora no conoce los componentes de cada sección.
 */
export const SECCIONES_CATALOGO: SeccionCatalogo[] = [
  { clave: 'habitaciones', titulo: 'Habitaciones', componente: AdminHabitaciones },
  { clave: 'tipos', titulo: 'Tipos de habitación', componente: AdminTipos },
  { clave: 'salas', titulo: 'Salas', componente: AdminSalas },
  { clave: 'temporadas', titulo: 'Temporadas', componente: AdminTemporadas },
  { clave: 'tarifas', titulo: 'Tarifas', componente: AdminTarifas },
  { clave: 'suplementos', titulo: 'Suplementos', componente: AdminSuplementos },
  { clave: 'instalaciones', titulo: 'Instalaciones', componente: AdminInstalaciones },
  { clave: 'fotos', titulo: 'Fotos', componente: AdminFotos },
];
