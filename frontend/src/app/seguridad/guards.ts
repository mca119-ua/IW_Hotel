import { inject } from '@angular/core';
import { CanActivateFn, Router, RouterStateSnapshot } from '@angular/router';
import { Rol } from './auth.modelos';
import { AuthService } from './auth.service';

/**
 * Protege una zona privada por rol (RF-03, RNF-04). Los roles son jerárquicos (RNF-02): el webmaster
 * entra en las tres zonas y recepción también en la de cliente.
 *
 * - Sin sesión → inicio de sesión, con «volver» para regresar aquí después.
 * - Con sesión pero un rol insuficiente → página «Acceso denegado».
 *
 * Se usa en canActivate y canActivateChild de la ruta de cada zona.
 */
export function conRol(rol: Rol): CanActivateFn {
  return (_ruta, estado: RouterStateSnapshot) => {
    const auth = inject(AuthService);
    const router = inject(Router);
    if (!auth.autenticado() || auth.token() === null) {
      return router.createUrlTree(['/iniciar-sesion'], { queryParams: { volver: estado.url } });
    }
    return auth.tieneRol(rol) ? true : router.createUrlTree(['/acceso-denegado']);
  };
}

/** Cualquier usuario con la sesión iniciada. */
export const autenticado: CanActivateFn = conRol('CLIENTE');
