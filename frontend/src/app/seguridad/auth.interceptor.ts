import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { API_LOGOUT, API_TOKEN, AuthService } from './auth.service';

/**
 * Añade el token de la sesión a las llamadas a la API (Authorization: Bearer).
 *
 * Si la API responde 401 a una petición con token, la sesión ya no vale (se cerró, caducó o se cerró por
 * inactividad): se olvida y la petición se repite sin token, para que las páginas públicas sigan
 * funcionando. Si sin token también da 401, la operación necesita sesión: se lleva al inicio de sesión.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith('/api/') || req.url === API_TOKEN) {
    return next(req);
  }
  const auth = inject(AuthService);
  const router = inject(Router);
  const token = auth.token();
  if (!token) {
    return next(req);
  }

  return next(req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse) || error.status !== 401) {
        return throwError(() => error);
      }
      auth.olvidarSesion();
      if (req.url === API_LOGOUT) {
        return throwError(() => error);
      }
      return next(req).pipe(
        catchError((sinToken: unknown) => {
          if (sinToken instanceof HttpErrorResponse && sinToken.status === 401) {
            void router.navigate(['/iniciar-sesion'], {
              queryParams: { motivo: 'caducada', volver: router.url },
            });
          }
          return throwError(() => sinToken);
        }),
      );
    }),
  );
};
