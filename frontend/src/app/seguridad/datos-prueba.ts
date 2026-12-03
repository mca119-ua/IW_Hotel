import { TokenRespuesta, UsuarioActual } from './auth.modelos';

/** Datos de prueba compartidos por las pruebas de la seguridad. */
export const LUCIA: UsuarioActual = {
  id: 7,
  nombre: 'Lucía',
  apellidos: 'Martínez Soler',
  email: 'lucia.martinez@example.com',
  rol: 'CLIENTE',
  estado: 'ACTIVO',
};

export function respuestaToken(recordar: boolean, usuario: UsuarioActual = LUCIA): TokenRespuesta {
  return {
    accessToken: 'token-de-prueba',
    tokenType: 'Bearer',
    expiresIn: 3600,
    usuario,
    sesion: {
      recordar,
      caducaEn: new Date(Date.now() + 3_600_000).toISOString(),
      inactividadMaximaSegundos: recordar ? null : 1800,
    },
  };
}
