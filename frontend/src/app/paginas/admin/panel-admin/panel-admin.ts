import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { catchError, forkJoin, of } from 'rxjs';
import { EstadoCarga } from '../../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../../catalogo/componentes/estado-error/estado-error';
import { euros, hoyISO } from '../../../catalogo/formato';
import {
  Variacion,
  mesAnterior,
  mesDe,
  nombreMes,
  numeroTexto,
  porcentajeTexto,
  variacionPorcentaje,
  variacionPuntos,
} from '../../../informes/formato-informes';
import { ResumenInformes } from '../../../informes/informes.modelos';
import { InformesService } from '../../../informes/informes.service';
import { AuthService } from '../../../seguridad/auth.service';
import { AccesosArea } from '../../panel/accesos-area/accesos-area';
import { AREAS } from '../../panel/panel';

interface Indicador {
  nombre: string;
  valor: string;
  detalle: string;
  /** null: no hay con qué comparar. */
  variacion: Variacion | null;
}

/**
 * Panel del webmaster (RF-13; mockup 5, pantalla 1): ingresos, ocupación, reservas y uso de salas
 * del mes en curso, comparados con el mes anterior, y accesos a sus secciones. Solo cifras
 * agregadas, sin datos de clientes (RNF-01).
 */
@Component({
  selector: 'app-panel-admin',
  imports: [AccesosArea, EstadoCarga, EstadoError],
  templateUrl: './panel-admin.html',
  styleUrl: './panel-admin.scss',
})
export class PanelAdmin implements OnInit {
  private readonly informes = inject(InformesService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly usuario = inject(AuthService).usuario;
  protected readonly accesos = AREAS.admin.accesos;

  private readonly mes = mesDe(hoyISO());
  private readonly previo = mesAnterior(this.mes);
  protected readonly nombreMes = nombreMes(this.mes.desde, true);
  protected readonly nombrePrevio = nombreMes(this.previo.desde);

  protected readonly resumen = signal<ResumenInformes | null>(null);
  /** Resumen del mes anterior; null si no se ha podido cargar. */
  protected readonly anterior = signal<ResumenInformes | null>(null);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);

  protected readonly sinActividad = computed(() => {
    const r = this.resumen();
    return (
      !!r && r.ingresos === 0 && r.nochesOcupadas === 0 && r.reservas === 0 && r.horasSalas === 0
    );
  });

  protected readonly indicadores = computed<Indicador[]>(() => {
    const r = this.resumen();
    if (!r) {
      return [];
    }
    const a = this.anterior();
    return [
      {
        nombre: 'Ingresos del mes',
        valor: euros(r.ingresos),
        detalle: 'Cobrado menos devuelto',
        variacion: a && variacionPorcentaje(r.ingresos, a.ingresos),
      },
      {
        nombre: 'Ocupación media',
        valor: porcentajeTexto(r.ocupacion),
        detalle: `${numeroTexto(r.nochesOcupadas)} de ${numeroTexto(r.nochesDisponibles)} noches`,
        variacion: a && variacionPuntos(r.ocupacion, a.ocupacion),
      },
      {
        nombre: 'Reservas del mes',
        valor: numeroTexto(r.reservas),
        detalle: `${numeroTexto(r.reservasCanceladas)} ${
          r.reservasCanceladas === 1 ? 'cancelada' : 'canceladas'
        }`,
        variacion: a && variacionPorcentaje(r.reservas, a.reservas),
      },
      {
        nombre: 'Uso de salas',
        valor: porcentajeTexto(r.usoSalas),
        detalle: `${numeroTexto(r.horasSalas)} ${
          r.horasSalas === 1 ? 'hora reservada' : 'horas reservadas'
        }`,
        variacion: a && variacionPuntos(r.usoSalas, a.usoSalas),
      },
    ];
  });

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set(false);
    forkJoin({
      resumen: this.informes.resumen(this.mes),
      anterior: this.informes.resumen(this.previo).pipe(catchError(() => of(null))),
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ resumen, anterior }) => {
          this.resumen.set(resumen);
          this.anterior.set(anterior);
          this.cargando.set(false);
        },
        error: () => {
          this.error.set(true);
          this.cargando.set(false);
        },
      });
  }

  /** «12 % más que en noviembre». La flecha y el color solo acompañan a este texto (RNF-09). */
  protected comparacion(variacion: Variacion): string {
    if (variacion.sentido === 'igual') {
      return `Igual que en ${this.nombrePrevio}`;
    }
    return `${variacion.texto} ${variacion.sentido === 'sube' ? 'más' : 'menos'} que en ${this.nombrePrevio}`;
  }
}
