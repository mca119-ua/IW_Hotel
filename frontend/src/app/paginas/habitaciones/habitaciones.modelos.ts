import { Habitacion, TipoHabitacion } from '../../catalogo/catalogo.modelos';

/** Filtros de la página de habitaciones; `null` = sin filtrar por ese campo. */
export interface FiltrosTipos {
  plazasMin: number | null;
  vistas: string | null;
  planta: number | null;
}

export const SIN_FILTROS: FiltrosTipos = { plazasMin: null, vistas: null, planta: null };

/**
 * Lo que se enseña de un tipo de habitación: sus datos y los de las habitaciones
 * de ese tipo que cumplen los filtros (el cliente reserva el tipo, no el número).
 */
export interface ResumenTipo {
  tipo: TipoHabitacion;
  plazasMin: number;
  plazasMax: number;
  vistas: string[];
  superficieMin: number;
  superficieMax: number;
  plantas: number[];
  /** URL de la foto principal de alguna habitación del tipo, o null. */
  foto: string | null;
}

/** Si una habitación cumple los filtros. */
export function cumpleFiltros(habitacion: Habitacion, filtros: FiltrosTipos): boolean {
  return (
    (filtros.plazasMin === null || habitacion.plazas >= filtros.plazasMin) &&
    (filtros.vistas === null || habitacion.vistas === filtros.vistas) &&
    (filtros.planta === null || habitacion.planta === filtros.planta)
  );
}

/**
 * Agrupa las habitaciones activas que cumplen los filtros por tipo, en el orden
 * de `tipos`. Un tipo sin ninguna habitación que los cumpla no aparece.
 */
export function resumirTipos(
  tipos: TipoHabitacion[],
  habitaciones: Habitacion[],
  filtros: FiltrosTipos = SIN_FILTROS,
): ResumenTipo[] {
  const visibles = habitaciones.filter((h) => h.activa && cumpleFiltros(h, filtros));
  const resumenes: ResumenTipo[] = [];
  for (const tipo of tipos) {
    const delTipo = visibles.filter((h) => h.tipo.id === tipo.id);
    if (delTipo.length === 0) {
      continue;
    }
    const plazas = delTipo.map((h) => h.plazas);
    const superficies = delTipo.map((h) => h.superficieM2);
    resumenes.push({
      tipo,
      plazasMin: Math.min(...plazas),
      plazasMax: Math.max(...plazas),
      vistas: distintos(delTipo.map((h) => h.vistas)),
      superficieMin: Math.min(...superficies),
      superficieMax: Math.max(...superficies),
      plantas: distintos(delTipo.map((h) => h.planta)),
      foto: fotoDelTipo(delTipo),
    });
  }
  return resumenes;
}

/** Valores de cada filtro que aparecen en las habitaciones activas, ordenados. */
export function opcionesFiltros(habitaciones: Habitacion[]): {
  plazas: number[];
  vistas: string[];
  plantas: number[];
} {
  const activas = habitaciones.filter((h) => h.activa);
  return {
    plazas: distintos(activas.map((h) => h.plazas)),
    vistas: distintos(activas.map((h) => h.vistas)),
    plantas: distintos(activas.map((h) => h.planta)),
  };
}

/** Características de un tipo en una línea, p. ej. «2–3 plazas · Mar · 28 m²». */
export function caracteristicas(resumen: ResumenTipo): string {
  const plazas =
    resumen.plazasMin === resumen.plazasMax
      ? `${resumen.plazasMin} ${resumen.plazasMin === 1 ? 'plaza' : 'plazas'}`
      : `${resumen.plazasMin}–${resumen.plazasMax} plazas`;
  const superficie =
    resumen.superficieMin === resumen.superficieMax
      ? `${resumen.superficieMin} m²`
      : `${resumen.superficieMin}–${resumen.superficieMax} m²`;
  return [plazas, resumen.vistas.join(', '), superficie].filter(Boolean).join(' · ');
}

/** Plantas en las que hay habitaciones del tipo, p. ej. «Planta 4» o «Plantas 1, 2 y 3». */
export function plantasTexto(plantas: number[]): string {
  if (plantas.length === 1) {
    return `Planta ${plantas[0]}`;
  }
  const ultima = plantas[plantas.length - 1];
  return `Plantas ${plantas.slice(0, -1).join(', ')} y ${ultima}`;
}

function fotoDelTipo(habitaciones: Habitacion[]): string | null {
  const fotos = habitaciones.flatMap((h) => h.fotos);
  return (fotos.find((foto) => foto.principal) ?? fotos[0])?.url ?? null;
}

function distintos<T extends string | number>(valores: T[]): T[] {
  return [...new Set(valores)].sort((a, b) =>
    typeof a === 'number' && typeof b === 'number' ? a - b : String(a).localeCompare(String(b)),
  );
}
