import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { EstadoCarga } from '../../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../../catalogo/componentes/estado-error/estado-error';
import { fecha as fechaLarga, hoyISO, sumarDias } from '../../../catalogo/formato';
import { fechaDe } from '../../../reservas/formato-reserva';
import {
  cobroTexto,
  espacioTexto,
  fechasTexto,
  nombreCompleto,
} from '../../../recepcion/formato-recepcion';
import { PanelDia, ReservaRecepcion } from '../../../recepcion/recepcion.modelos';
import { RecepcionService } from '../../../recepcion/recepcion.service';
import { NavRecepcion } from '../nav-recepcion';

/**
 * Panel del día de recepción (CU-21; RF-13; mockup 4, pantalla 1): llegadas, salidas, ocupación
 * y espacios bloqueados, comparados con el día anterior; búsqueda rápida y acciones principales.
 */
@Component({
  selector: 'app-recepcion-hoy',
  imports: [RouterLink, NavRecepcion, EstadoCarga, EstadoError],
  templateUrl: './recepcion-hoy.html',
  styleUrl: './recepcion-hoy.scss',
})
export class RecepcionHoy implements OnInit {
  private readonly recepcion = inject(RecepcionService);
  private readonly router = inject(Router);

  protected readonly hoy = hoyISO();
  protected readonly fecha = signal(this.hoy);
  protected readonly panel = signal<PanelDia | null>(null);
  /** Panel del día anterior, para comparar; null si no se ha podido cargar. */
  protected readonly anterior = signal<PanelDia | null>(null);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);
  protected readonly busqueda = signal('');

  protected readonly espacioTexto = espacioTexto;
  protected readonly fechasTexto = fechasTexto;
  protected readonly nombreCompleto = nombreCompleto;
  protected readonly cobroTexto = cobroTexto;

  protected readonly titulo = computed(() => {
    const texto = new Intl.DateTimeFormat('es-ES', {
      weekday: 'long',
      day: 'numeric',
      month: 'long',
      year: 'numeric',
    }).format(new Date(`${this.fecha()}T12:00:00`));
    return texto.charAt(0).toUpperCase() + texto.slice(1);
  });

  protected readonly porcentajeOcupacion = computed(() => {
    const ocupacion = this.panel()?.ocupacion;
    return ocupacion && ocupacion.habitacionesTotales > 0
      ? Math.round((ocupacion.habitacionesOcupadas / ocupacion.habitacionesTotales) * 100)
      : 0;
  });

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set(false);
    forkJoin({
      panel: this.recepcion.panel(this.fecha()),
      anterior: this.recepcion.panel(sumarDias(this.fecha(), -1)).pipe(catchError(() => of(null))),
    }).subscribe({
      next: ({ panel, anterior }) => {
        this.panel.set(panel);
        this.anterior.set(anterior);
        this.cargando.set(false);
      },
      error: () => {
        this.error.set(true);
        this.cargando.set(false);
      },
    });
  }

  protected cambiarDia(dias: number): void {
    this.irA(sumarDias(this.fecha(), dias));
  }

  protected elegirFecha(event: Event): void {
    const valor = (event.target as HTMLInputElement).value;
    if (valor) {
      this.irA(valor);
    }
  }

  protected volverAHoy(): void {
    this.irA(this.hoy);
  }

  protected escribirBusqueda(event: Event): void {
    this.busqueda.set((event.target as HTMLInputElement).value);
  }

  protected buscar(event: Event): void {
    event.preventDefault();
    const texto = this.busqueda().trim();
    void this.router.navigate(['/recepcion/reservas'], {
      queryParams: texto ? { buscar: texto } : {},
    });
  }

  /** Diferencia con el día anterior en texto: «+2 que ayer», «−1 que ayer» o «igual que ayer». */
  protected comparacion(actual: number, anterior: number | undefined): string | null {
    if (anterior === undefined) {
      return null;
    }
    const diferencia = actual - anterior;
    const dia = this.fecha() === this.hoy ? 'ayer' : 'el día anterior';
    if (diferencia === 0) {
      return `igual que ${dia}`;
    }
    return `${diferencia > 0 ? '+' : '−'}${Math.abs(diferencia)} que ${dia}`;
  }

  protected bloqueados(): number {
    const ocupacion = this.panel()?.ocupacion;
    return ocupacion ? ocupacion.habitacionesBloqueadas + ocupacion.salasBloqueadas : 0;
  }

  protected hastaTexto(iso: string): string {
    return fechaLarga(fechaDe(iso));
  }

  protected claseCobro(r: ReservaRecepcion): string {
    return r.importePendiente > 0 ? 'aviso' : 'ok';
  }

  private irA(fecha: string): void {
    this.fecha.set(fecha);
    this.cargar();
  }
}
