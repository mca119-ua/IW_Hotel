import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface Hola {
  mensaje: string;
  springBoot: string;
  java: string;
  baseDatos: string;
  fecha: string;
}

/** Llama al endpoint de prueba del backend (a traves del proxy de desarrollo /api). */
@Injectable({ providedIn: 'root' })
export class HolaService {
  private readonly http = inject(HttpClient);

  hola(): Observable<Hola> {
    return this.http.get<Hola>('/api/hola');
  }
}
