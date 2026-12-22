import { HttpClient, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { parametros } from '../catalogo/catalogo.service';
import {
  Agrupacion,
  FicheroInforme,
  FormatoExportacion,
  InformeIngresos,
  InformeOcupacion,
  InformeReservas,
  InformeSalas,
  RangoInforme,
  ResumenInformes,
  TipoInforme,
} from './informes.modelos';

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

  /** Reservas hechas en el rango por estado, origen, tipo de espacio y día o mes (CU-12). */
  reservas(rango: RangoInforme, agrupacion: Agrupacion): Observable<InformeReservas> {
    return this.http.get<InformeReservas>(`${API_INFORMES}/reservas`, {
      params: parametros({ ...rango, agrupacion }),
    });
  }

  /** Ocupación por día o mes, tipo y planta; las habitaciones bloqueadas se descuentan (CU-13, RF-38). */
  ocupacion(rango: RangoInforme, agrupacion: Agrupacion): Observable<InformeOcupacion> {
    return this.http.get<InformeOcupacion>(`${API_INFORMES}/ocupacion`, {
      params: parametros({ ...rango, agrupacion }),
    });
  }

  /** Ingresos por mes y método de pago, comparados con el año anterior (CU-14). */
  ingresos(rango: RangoInforme): Observable<InformeIngresos> {
    return this.http.get<InformeIngresos>(`${API_INFORMES}/ingresos`, {
      params: parametros({ ...rango }),
    });
  }

  /** Horas, ocupación e ingresos por sala (CU-14). */
  salas(rango: RangoInforme, agrupacion: Agrupacion): Observable<InformeSalas> {
    return this.http.get<InformeSalas>(`${API_INFORMES}/salas`, {
      params: parametros({ ...rango, agrupacion }),
    });
  }

  /** Descarga un informe con los mismos filtros que su consulta (HU-25). */
  exportar(
    tipo: TipoInforme,
    formato: FormatoExportacion,
    rango: RangoInforme,
    agrupacion: Agrupacion,
  ): Observable<FicheroInforme> {
    return this.http
      .get(`${API_INFORMES}/${tipo}/export`, {
        params: parametros({ formato, ...rango, agrupacion }),
        observe: 'response',
        responseType: 'blob',
      })
      .pipe(
        map((respuesta) => ({
          blob: respuesta.body as Blob,
          nombre: nombreFichero(
            respuesta,
            `informe-${tipo}-${rango.desde}-a-${rango.hasta}.${formato}`,
          ),
        })),
      );
  }
}

/** Nombre del fichero según `Content-Disposition`; si no viene, el de por defecto. */
export function nombreFichero(respuesta: HttpResponse<unknown>, porDefecto: string): string {
  const cabecera = respuesta.headers.get('Content-Disposition') ?? '';
  const codificado = /filename\*=UTF-8''([^;]+)/i.exec(cabecera)?.[1];
  if (codificado) {
    try {
      return decodeURIComponent(codificado);
    } catch {
      // Se prueba con el nombre sin codificar
    }
  }
  const simple = /filename="?([^";]+)"?/i.exec(cabecera)?.[1];
  return simple?.trim() || porDefecto;
}
