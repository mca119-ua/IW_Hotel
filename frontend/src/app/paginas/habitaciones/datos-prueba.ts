import { Habitacion, TipoHabitacion } from '../../catalogo/catalogo.modelos';

/** Catálogo de prueba de la página de habitaciones (como el de los mockups, más corto). */
export function tipo(id: number, nombre: string, media: number): TipoHabitacion {
  return {
    id,
    nombre,
    descripcion: `Descripción de ${nombre}.`,
    tarifas: { baja: media - 20, media, alta: media + 30 },
  };
}

export function habitacion(
  numero: number,
  deTipo: TipoHabitacion,
  plazas: number,
  vistas: string,
  superficieM2: number,
  extra: Partial<Habitacion> = {},
): Habitacion {
  return {
    id: numero,
    numero,
    planta: Math.floor(numero / 100),
    tipo: deTipo,
    plazas,
    vistas,
    superficieM2,
    activa: true,
    fotos: [],
    ...extra,
  };
}

export const JARDIN = tipo(1, 'Doble vista jardín', 95);
export const MAR = tipo(2, 'Doble vista mar', 120);
export const SUITE = tipo(4, 'Suite vista mar', 240);
export const TIPOS = [JARDIN, MAR, SUITE];

export const HABITACIONES: Habitacion[] = [
  habitacion(101, JARDIN, 2, 'Jardín', 24),
  habitacion(201, JARDIN, 2, 'Jardín', 24),
  habitacion(301, JARDIN, 2, 'Jardín', 24),
  habitacion(210, MAR, 2, 'Mar', 28, {
    fotos: [
      { id: 7, url: '/fotos/7', tipo: null, tamanoBytes: null, orden: 1, principal: false },
      { id: 8, url: '/fotos/8', tipo: null, tamanoBytes: null, orden: 0, principal: true },
    ],
  }),
  habitacion(401, MAR, 2, 'Mar', 28),
  habitacion(419, SUITE, 3, 'Mar', 52),
  habitacion(420, SUITE, 2, 'Mar', 48),
  habitacion(421, SUITE, 3, 'Mar', 52, { activa: false }),
];
