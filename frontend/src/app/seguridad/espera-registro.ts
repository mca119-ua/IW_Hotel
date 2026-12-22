import { esRutaReserva, rutaInterna } from './ruta-interna';

/** Registro hecho durante una reserva, mientras se espera a que el cliente active la cuenta (RF-42). */
export interface EsperaRegistro {
  correo: string;
  /** El que devolvió la API: se canjea una sola vez por la sesión. */
  identificador: string;
  /** Ruta de la reserva, con la selección. */
  volver: string;
}

export const CLAVE_ESPERA = 'hotel-imperial.espera-registro';

/**
 * Se guarda solo en esta pestaña: en el móvil, el navegador puede recargarla al volver de la aplicación de
 * correo, y sin esto se perdería la reserva.
 */
export function guardarEspera(espera: EsperaRegistro): void {
  sessionStorage.setItem(CLAVE_ESPERA, JSON.stringify(espera));
}

export function olvidarEspera(): void {
  sessionStorage.removeItem(CLAVE_ESPERA);
}

export function leerEspera(): EsperaRegistro | null {
  try {
    const espera = JSON.parse(
      sessionStorage.getItem(CLAVE_ESPERA) ?? 'null',
    ) as EsperaRegistro | null;
    return espera?.correo && espera.identificador && esRutaReserva(rutaInterna(espera.volver))
      ? espera
      : null;
  } catch {
    return null;
  }
}
