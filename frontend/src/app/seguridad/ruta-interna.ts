/**
 * El parámetro «volver» si es una ruta interna segura; si no, null. Así un enlace no puede llevar a otra web
 * después de entrar ni volver a las propias páginas de acceso.
 */
export function rutaInterna(volver: string | null | undefined): string | null {
  const segura =
    !!volver &&
    volver.startsWith('/') &&
    !volver.startsWith('//') &&
    !volver.startsWith('/\\') &&
    !volver.startsWith('/iniciar-sesion') &&
    !volver.startsWith('/registro');
  return segura ? volver : null;
}

/** Si la página a la que hay que volver es la reserva, con su selección en la URL. */
export function esRutaReserva(volver: string | null): boolean {
  return volver !== null && /^\/reserva(\?|$)/.test(volver);
}
