import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { euros, fecha, hoyISO } from '../../../catalogo/formato';
import { EstadoCarga } from '../../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../../catalogo/componentes/estado-error/estado-error';
import {
  anchoBarra,
  errorRango,
  mesDe,
  numeroTexto,
  periodoTexto,
  porcentajeTexto,
  rotuloTexto,
  variacionPorcentaje,
} from '../../../informes/formato-informes';
import {
  Agrupacion,
  DesgloseReservas,
  FormatoExportacion,
  InformeIngresos,
  InformeOcupacion,
  InformeReservas,
  InformeSalas,
  RangoInforme,
  TipoInforme,
} from '../../../informes/informes.modelos';
import { InformesService } from '../../../informes/informes.service';
import { descargar, mensajeProblema } from '../../../reservas/formato-reserva';

interface Pestana {
  tipo: TipoInforme;
  titulo: string;
}

export const PESTANAS: Pestana[] = [
  { tipo: 'reservas', titulo: 'Reservas' },
  { tipo: 'ocupacion', titulo: 'Ocupación' },
  { tipo: 'ingresos', titulo: 'Ingresos' },
  { tipo: 'salas', titulo: 'Uso de salas' },
];

type Informe = InformeReservas | InformeOcupacion | InformeIngresos | InformeSalas;

/** Lo que dice una petición fallida con respuesta binaria: la API responde JSON aunque se pida un fichero. */
async function detalleDeBlob(error: unknown): Promise<string | null> {
  const cuerpo = (error as { error?: unknown } | null)?.error;
  if (!(cuerpo instanceof Blob)) {
    return null;
  }
  try {
    const problema = JSON.parse(await cuerpo.text()) as { detail?: string; title?: string };
    return problema.detail ?? problema.title ?? null;
  } catch {
    return null;
  }
}

/**
 * Informes del webmaster (CU-12 a CU-14, RF-09, RF-38): reservas, ocupación, ingresos y uso de
 * salas de un rango de fechas, con exportación a CSV y PDF. Solo totales, sin datos personales.
 */
@Component({
  selector: 'app-informes-admin',
  imports: [FormsModule, RouterLink, EstadoCarga, EstadoError],
  templateUrl: './informes-admin.html',
  styleUrl: './informes-admin.scss',
})
export class InformesAdmin implements OnInit {
  private readonly informes = inject(InformesService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly pestanas = PESTANAS;
  protected readonly euros = euros;
  protected readonly fecha = fecha;
  protected readonly numero = numeroTexto;
  protected readonly porcentaje = porcentajeTexto;
  protected readonly rotulo = rotuloTexto;
  protected readonly periodo = periodoTexto;
  protected readonly barra = anchoBarra;

  // Filtros del formulario y rango ya aplicado (el informe mostrado corresponde a este último)
  private readonly mes = mesDe(hoyISO());
  protected desde = this.mes.desde;
  protected hasta = this.mes.hasta;
  protected agrupacion: Agrupacion = 'DIA';
  protected readonly aplicado = signal<RangoInforme>(this.mes);
  protected readonly agrupacionAplicada = signal<Agrupacion>('DIA');

  protected readonly activa = signal<TipoInforme>('reservas');
  protected readonly errorFiltros = signal<string | null>(null);

  protected readonly reservas = signal<InformeReservas | null>(null);
  protected readonly ocupacion = signal<InformeOcupacion | null>(null);
  protected readonly ingresos = signal<InformeIngresos | null>(null);
  protected readonly salas = signal<InformeSalas | null>(null);
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);

  /** Descarga en curso («reservas-csv»), para deshabilitar los botones mientras se genera. */
  protected readonly exportando = signal<string | null>(null);
  protected readonly errorExportacion = signal<string | null>(null);

  /** La agrupación solo afecta al detalle por periodo; los ingresos siempre van por mes. */
  protected readonly admiteAgrupacion = computed(() => this.activa() !== 'ingresos');

  protected readonly informeActual = computed<Informe | null>(() => {
    switch (this.activa()) {
      case 'reservas':
        return this.reservas();
      case 'ocupacion':
        return this.ocupacion();
      case 'ingresos':
        return this.ingresos();
      default:
        return this.salas();
    }
  });

  protected readonly maxReservasPeriodo = computed(() =>
    Math.max(0, ...(this.reservas()?.porPeriodo.map((p) => p.total) ?? [])),
  );
  protected readonly maxNetoMes = computed(() =>
    Math.max(0, ...(this.ingresos()?.porMes.flatMap((m) => [m.neto, m.netoAnioAnterior]) ?? [])),
  );

  /** Cambio del neto respecto al año anterior; null si no hay con qué comparar (HU-14). */
  protected readonly cambioIngresos = computed(() => {
    const i = this.ingresos();
    if (!i || i.variacion === null) {
      return null;
    }
    const v = variacionPorcentaje(i.neto, i.netoAnioAnterior);
    return v ? { ...v, valor: i.variacion } : { sentido: 'igual' as const, texto: '0 %', valor: 0 };
  });

  ngOnInit(): void {
    this.cargar();
  }

  protected elegir(tipo: TipoInforme): void {
    this.activa.set(tipo);
    this.errorExportacion.set(null);
    if (!this.informeActual() && !this.cargando()) {
      this.cargar();
    }
  }

  /** Aplica los filtros: valida el rango y vuelve a pedir el informe visible. */
  protected aplicar(): void {
    const problema = errorRango(this.desde, this.hasta);
    this.errorFiltros.set(problema);
    if (problema) {
      return;
    }
    this.aplicado.set({ desde: this.desde, hasta: this.hasta });
    this.agrupacionAplicada.set(this.agrupacion);
    this.reservas.set(null);
    this.ocupacion.set(null);
    this.ingresos.set(null);
    this.salas.set(null);
    this.cargar();
  }

  protected cargar(): void {
    const rango = this.aplicado();
    const agrupacion = this.agrupacionAplicada();
    const tipo = this.activa();
    this.cargando.set(true);
    this.error.set(null);
    const alTerminar = { error: (e: unknown) => this.fallo(e) };
    switch (tipo) {
      case 'reservas':
        this.pedir(
          this.informes.reservas(rango, agrupacion),
          (d) => this.reservas.set(d),
          alTerminar,
        );
        break;
      case 'ocupacion':
        this.pedir(
          this.informes.ocupacion(rango, agrupacion),
          (d) => this.ocupacion.set(d),
          alTerminar,
        );
        break;
      case 'ingresos':
        this.pedir(this.informes.ingresos(rango), (d) => this.ingresos.set(d), alTerminar);
        break;
      case 'salas':
        this.pedir(this.informes.salas(rango, agrupacion), (d) => this.salas.set(d), alTerminar);
        break;
    }
  }

  private pedir<T>(
    peticion: Observable<T>,
    guardar: (datos: T) => void,
    { error }: { error: (e: unknown) => void },
  ): void {
    peticion.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (datos) => {
        guardar(datos);
        this.cargando.set(false);
      },
      error,
    });
  }

  private fallo(e: unknown): void {
    this.error.set(mensajeProblema(e, 'No se ha podido cargar el informe. Inténtalo de nuevo.'));
    this.cargando.set(false);
  }

  /** Descarga el informe visible con el rango aplicado (no con lo escrito sin aplicar). */
  protected exportar(formato: FormatoExportacion): void {
    const tipo = this.activa();
    this.exportando.set(`${tipo}-${formato}`);
    this.errorExportacion.set(null);
    this.informes
      .exportar(tipo, formato, this.aplicado(), this.agrupacionAplicada())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (fichero) => {
          descargar(fichero.blob, fichero.nombre);
          this.exportando.set(null);
        },
        error: async (e: unknown) => {
          const detalle = await detalleDeBlob(e);
          this.errorExportacion.set(
            detalle ??
              mensajeProblema(e, 'No se ha podido generar el fichero. Inténtalo de nuevo.'),
          );
          this.exportando.set(null);
        },
      });
  }

  protected total(desglose: DesgloseReservas[]): number {
    return desglose.reduce((suma, d) => suma + d.total, 0);
  }

  protected vacio(): boolean {
    const i = this.informeActual();
    if (!i) {
      return false;
    }
    switch (this.activa()) {
      case 'reservas':
        return (i as InformeReservas).total === 0;
      case 'ocupacion':
        return (i as InformeOcupacion).total.nochesOcupadas === 0;
      case 'ingresos':
        return (i as InformeIngresos).cobrado === 0 && (i as InformeIngresos).devuelto === 0;
      default:
        return (i as InformeSalas).total.reservas === 0;
    }
  }
}
