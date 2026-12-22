import {
  AccesoInstalacion,
  Ambito,
  Foto,
  NivelTemporada,
  Tarifas,
  Temporada,
  Unidad,
} from './catalogo.modelos';

/** Foto provisional que usa la web cuando un espacio no tiene fotos. */
export const FOTO_POR_DEFECTO = 'img/sin-foto.svg';

const EUROS = new Intl.NumberFormat('es-ES', { currency: 'EUR', style: 'currency' });
const FECHA = new Intl.DateTimeFormat('es-ES', { day: 'numeric', month: 'short', year: 'numeric' });
const FECHA_CORTA = new Intl.DateTimeFormat('es-ES', { day: 'numeric', month: 'short' });

const NIVELES: Record<NivelTemporada, string> = {
  BAJA: 'Temporada baja',
  MEDIA: 'Temporada media',
  ALTA: 'Temporada alta',
};

const UNIDADES: Record<Unidad, string> = { NOCHE: 'noche', PERSONA: 'persona', HORA: 'hora' };
const AMBITOS: Record<Ambito, string> = { HABITACION: 'habitación', SALA: 'sala' };
const ACCESOS: Record<AccesoInstalacion, string> = {
  PUBLICO: 'Abierto al público',
  SOLO_ALOJADOS: 'Solo clientes alojados',
};

/** Precio en euros, p. ej. «95,00 €». */
export function euros(valor: number): string {
  return EUROS.format(valor);
}

/** Fecha AAAA-MM-DD en español, p. ej. «28 jun 2027». */
export function fecha(iso: string): string {
  return FECHA.format(fechaLocal(iso));
}

/** Fecha AAAA-MM-DD sin el año, p. ej. «28 jun» (para el desglose por noche). */
export function fechaCorta(iso: string): string {
  return FECHA_CORTA.format(fechaLocal(iso));
}

/** Convierte AAAA-MM-DD en una fecha local, sin el desfase de tratarla como UTC. */
export function fechaLocal(iso: string): Date {
  const [anio, mes, dia] = iso.split('-').map(Number);
  return new Date(anio, mes - 1, dia);
}

/** Rango «28 jun – 2 jul 2027»; si cambia el año, se muestran los dos completos. */
export function rangoFechas(desde: string, hasta: string): string {
  const inicio = fechaLocal(desde);
  const fin = fechaLocal(hasta);
  if (inicio.getFullYear() === fin.getFullYear()) {
    return `${FECHA_CORTA.format(inicio)} – ${FECHA.format(fin)}`;
  }
  return `${FECHA.format(inicio)} – ${FECHA.format(fin)}`;
}

/** Fecha de hoy como AAAA-MM-DD, en hora local. */
export function hoyISO(): string {
  return aISO(new Date());
}

/** Suma (o resta, con un número negativo) días a una fecha AAAA-MM-DD. */
export function sumarDias(iso: string, dias: number): string {
  const dia = fechaLocal(iso);
  dia.setDate(dia.getDate() + dias);
  return aISO(dia);
}

/** Noches entre dos fechas AAAA-MM-DD; 0 si la salida no es posterior a la entrada. */
export function nochesEntre(entrada: string, salida: string): number {
  const milisegundos = fechaLocal(salida).getTime() - fechaLocal(entrada).getTime();
  return Math.max(0, Math.round(milisegundos / 86_400_000));
}

/** Temporada a la que pertenece una fecha, o null si no cae en ningún periodo. */
export function temporadaDe(dia: string, temporadas: Temporada[]): NivelTemporada | null {
  for (const temporada of temporadas) {
    const dentro = temporada.periodos.some((p) => dia >= p.fechaInicio && dia <= p.fechaFin);
    if (dentro) {
      return temporada.nivel;
    }
  }
  return null;
}

/** URL para un `<img>`: acepta una foto, una URL o nada (foto por defecto). */
export function urlFoto(foto: Foto | string | null | undefined): string {
  if (!foto) {
    return FOTO_POR_DEFECTO;
  }
  return typeof foto === 'string' ? foto : foto.url;
}

/** URL de la foto marcada como principal o, si no hay, de la primera; null si no hay fotos. */
export function fotoPrincipal(fotos: Foto[]): string | null {
  return (fotos.find((foto) => foto.principal) ?? fotos[0])?.url ?? null;
}

/** Precio más bajo de unas tarifas, para el «desde X €». */
export function precioDesde(tarifas: Tarifas): number {
  return Math.min(tarifas.baja, tarifas.media, tarifas.alta);
}

/**
 * Precio de unas tarifas en una temporada. Sin temporada (una fecha fuera de
 * todos los periodos), el precio más bajo, para no anunciar uno mayor del real.
 */
export function precioEnTemporada(tarifas: Tarifas, nivel: NivelTemporada | null): number {
  if (!nivel) {
    return precioDesde(tarifas);
  }
  const precios: Record<NivelTemporada, number> = {
    BAJA: tarifas.baja,
    MEDIA: tarifas.media,
    ALTA: tarifas.alta,
  };
  return precios[nivel];
}

/** Nombre legible de una temporada. */
export function nivelTexto(nivel: NivelTemporada): string {
  return NIVELES[nivel];
}

/** Nombre legible de una unidad de cobro («noche», «persona», «hora»). */
export function unidadTexto(unidad: Unidad): string {
  return UNIDADES[unidad];
}

/** A quién va dirigida una instalación («Abierto al público», «Solo clientes alojados»). */
export function accesoTexto(acceso: AccesoInstalacion): string {
  return ACCESOS[acceso];
}

/** Nombre legible del ámbito de un suplemento. */
export function ambitoTexto(ambito: Ambito): string {
  return AMBITOS[ambito];
}

/** Fecha local en AAAA-MM-DD, sin pasar por UTC. */
function aISO(dia: Date): string {
  const mes = String(dia.getMonth() + 1).padStart(2, '0');
  const numero = String(dia.getDate()).padStart(2, '0');
  return `${dia.getFullYear()}-${mes}-${numero}`;
}
