import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { parametros } from '../catalogo/catalogo.service';
import { RangoInforme, ResumenInformes } from './informes.modelos';

export const API_INFORMES = '/api/v1/informes';

/** Informes del webmaster (RF-09, RF-13): solo totales, sin datos de clientes. */
@Injectable({ providedIn: 'root' })
export class InformesService {
  private readonly http = inject(HttpClient);

  /** Ingresos, ocupación, reservas y uso de salas de un rango de fechas. */
  resumen({ desde, hasta }: RangoInforme): Observable<ResumenInformes> {
    return this.http.get<ResumenInformes>(`${API_INFORMES}/resumen`, {
      params: parametros({ desde, hasta }),
    });
  }
}
