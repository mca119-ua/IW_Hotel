import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { parametros } from '../catalogo/catalogo.service';
import { EstadoUsuario } from '../seguridad/auth.modelos';
import { FiltroUsuarios, PeticionUsuario, Usuario } from './usuarios.modelos';

export const API_USUARIOS = '/api/v1/usuarios';

/** Mantenimiento de las cuentas por el webmaster (CU-11, RF-08, RF-28). */
@Injectable({ providedIn: 'root' })
export class UsuariosService {
  private readonly http = inject(HttpClient);

  /** Por apellidos y nombre. */
  listar(filtro: FiltroUsuarios = {}): Observable<Usuario[]> {
    return this.http.get<Usuario[]>(API_USUARIOS, {
      params: parametros({ ...filtro, buscar: filtro.buscar?.trim() || undefined }),
    });
  }

  /** Crea la cuenta pendiente de activar y envía el enlace para elegir la contraseña. */
  crear(peticion: PeticionUsuario): Observable<Usuario> {
    return this.http.post<Usuario>(API_USUARIOS, peticion);
  }

  actualizar(id: number, peticion: PeticionUsuario): Observable<Usuario> {
    return this.http.put<Usuario>(`${API_USUARIOS}/${id}`, peticion);
  }

  cambiarEstado(
    id: number,
    estado: Exclude<EstadoUsuario, 'PENDIENTE_ACTIVACION'>,
  ): Observable<Usuario> {
    return this.http.patch<Usuario>(`${API_USUARIOS}/${id}/estado`, { estado });
  }

  /** Enlace de activación o de cambio de contraseña, según el estado de la cuenta. */
  enviarEnlace(id: number): Observable<void> {
    return this.http.post<void>(`${API_USUARIOS}/${id}/enlace`, null);
  }

  /** Solo si nunca ha tenido reservas ni bloqueos; si no, responde 409 y hay que desactivarla. */
  borrar(id: number): Observable<void> {
    return this.http.delete<void>(`${API_USUARIOS}/${id}`);
  }
}
