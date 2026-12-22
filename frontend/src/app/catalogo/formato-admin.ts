import { HttpErrorResponse } from '@angular/common/http';
import { ProblemaApi, Tarifas } from './catalogo.modelos';

/** Error de una operación de mantenimiento: mensaje para la pantalla y errores por campo. */
export interface ErrorAdmin {
  mensaje: string;
  /** Campo de la petición → qué está mal (400/422 con `errores`). */
  campos: Record<string, string>;
}

/**
 * Convierte un error de la API en un mensaje claro según su código (401/403/404/409/422), sin
 * tocar el formulario: quien escribe no pierde lo escrito (RNF-09).
 */
export function errorAdmin(error: unknown, porDefecto: string): ErrorAdmin {
  if (!(error instanceof HttpErrorResponse)) {
    return { mensaje: porDefecto, campos: {} };
  }
  const problema = (error.error ?? null) as ProblemaApi | null;
  const detalle = problema?.detail ?? problema?.title;
  const campos: Record<string, string> = {};
  for (const e of problema?.errores ?? []) {
    campos[e.campo] ??= e.mensaje;
  }
  switch (error.status) {
    case 0:
      return { mensaje: 'No hay conexión con el servidor. Inténtalo de nuevo.', campos };
    case 401:
      return {
        mensaje: 'Tu sesión ha caducado. Inicia sesión de nuevo; lo que has escrito sigue aquí.',
        campos,
      };
    case 403:
      return { mensaje: 'No tienes permiso para hacer este cambio.', campos };
    case 404:
      return {
        mensaje:
          detalle ?? 'Ya no existe: puede que lo haya eliminado otra persona. Recarga la lista.',
        campos,
      };
    case 409:
      return {
        mensaje: detalle ?? 'El cambio entra en conflicto con datos que ya existen.',
        campos,
      };
    case 400:
    case 422: {
      const lista = Object.entries(campos).map(([campo, texto]) => `${campo}: ${texto}`);
      return { mensaje: detalle ?? (lista.join('. ') || porDefecto), campos };
    }
    case 413:
      return {
        mensaje: detalle ?? 'El fichero supera el tamaño máximo permitido (5 MB).',
        campos,
      };
    case 415:
      return {
        mensaje: detalle ?? 'El fichero no es una imagen admitida: sube JPEG, PNG o WebP.',
        campos,
      };
    default:
      return { mensaje: detalle ?? porDefecto, campos };
  }
}

/** Texto de un resultado de baja: se ha borrado (null) o desactivado por tener reservas (RF-28). */
export function textoBaja(resultado: { mensaje: string } | null, eliminado: string): string {
  return resultado ? resultado.mensaje : `Se ha eliminado ${eliminado}.`;
}

/** Aviso que acompaña a toda edición de tarifas (RF-27). */
export const AVISO_TARIFAS =
  'Cambiar una tarifa no modifica las reservas ya hechas: conservan el precio con el que se reservaron.';

/** Precios del formulario; vacíos mientras se escribe. */
export interface TarifasFormulario {
  baja: number | null;
  media: number | null;
  alta: number | null;
}

export const NIVELES_TARIFA = ['baja', 'media', 'alta'] as const;

export function tarifasAFormulario(t: Tarifas): TarifasFormulario {
  return { baja: t.baja, media: t.media, alta: t.alta };
}

/**
 * Errores de unas tarifas (clave `{prefijo}.baja`…): obligatorias, no negativas y con como mucho
 * dos decimales, como valida la API.
 */
export function errorTarifas(t: TarifasFormulario, prefijo = 'tarifas'): Record<string, string> {
  const errores: Record<string, string> = {};
  for (const nivel of NIVELES_TARIFA) {
    const valor = t[nivel];
    if (valor === null || Number.isNaN(valor)) {
      errores[`${prefijo}.${nivel}`] = 'Indica el precio.';
    } else if (valor < 0) {
      errores[`${prefijo}.${nivel}`] = 'El precio no puede ser negativo.';
    } else if (Math.round(valor * 100) / 100 !== valor) {
      errores[`${prefijo}.${nivel}`] = 'Como mucho dos decimales.';
    }
  }
  return errores;
}

/** Tarifas ya validadas, listas para enviar. */
export function tarifasDeFormulario(t: TarifasFormulario): Tarifas {
  return { baja: t.baja ?? 0, media: t.media ?? 0, alta: t.alta ?? 0 };
}

/** Periodo con fechas AAAA-MM-DD, ambas incluidas. */
export interface RangoPeriodo {
  fechaInicio: string;
  fechaFin: string;
}

/**
 * Error de las fechas de un periodo: las dos, inicio no posterior al fin y sin solaparse con los
 * `otros` periodos. null si es válido (la API lo vuelve a comprobar).
 */
export function errorPeriodo(
  inicio: string,
  fin: string,
  otros: (RangoPeriodo & { id: number })[],
  editandoId: number | null,
): string | null {
  if (!inicio || !fin) {
    return 'Indica la fecha de inicio y la de fin.';
  }
  if (inicio > fin) {
    return 'La fecha de inicio no puede ser posterior a la de fin.';
  }
  const choca = otros.find(
    (p) => p.id !== editandoId && p.fechaInicio <= fin && inicio <= p.fechaFin,
  );
  return choca ? `Se solapa con otro periodo (${choca.fechaInicio} a ${choca.fechaFin}).` : null;
}
