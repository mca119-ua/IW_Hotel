import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface MensajeContactoPeticion {
  nombre: string;
  email: string;
  mensaje: string;
  privacidad: boolean;
}

export interface MensajeContacto {
  id: number;
  nombre: string;
  email: string;
  mensaje: string;
  enviadoEn: string;
}

/** Formulario de contacto del escaparate (RF-30). */
@Injectable({ providedIn: 'root' })
export class ContactoService {
  private readonly http = inject(HttpClient);

  enviar(peticion: MensajeContactoPeticion): Observable<MensajeContacto> {
    return this.http.post<MensajeContacto>('/api/v1/contacto', peticion);
  }
}
