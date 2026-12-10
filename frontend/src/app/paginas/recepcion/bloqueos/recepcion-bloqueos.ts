import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { Habitacion, Sala } from '../../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../../catalogo/catalogo.service';
import { EstadoCarga } from '../../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../../catalogo/componentes/estado-error/estado-error';
import { fecha as fechaLarga, hoyISO, sumarDias } from '../../../catalogo/formato';
import { fechaDe, horaDe, mensajeProblema } from '../../../reservas/formato-reserva';
import { TipoEspacio } from '../../../reservas/reservas.modelos';
import { errorPeriodoBloqueo, periodoBloqueo } from '../../../recepcion/formato-recepcion';
import { Bloqueo, ReservaAfectada } from '../../../recepcion/recepcion.modelos';
import { RecepcionService } from '../../../recepcion/recepcion.service';
import { NavRecepcion } from '../nav-recepcion';

interface OpcionEspacio {
  id: number;
  tipo: TipoEspacio;
  nombre: string;
}

interface ErroresBloqueo {
  espacio?: string;
  fechas?: string;
  motivo?: string;
}

/**
 * Bloqueos de habitaciones y salas (CU-09, CU-10; RF-07; mockup 4, pantalla 8): los activos en
 * un día, bloquear un espacio con fechas y motivo (si tiene reservas activas se listan y no se
 * bloquea) y desbloquearlo.
 */
@Component({
  selector: 'app-recepcion-bloqueos',
  imports: [RouterLink, NavRecepcion, EstadoCarga, EstadoError],
  templateUrl: './recepcion-bloqueos.html',
  styleUrl: './recepcion-bloqueos.scss',
})
export class RecepcionBloqueos implements OnInit {
  private readonly recepcion = inject(RecepcionService);
  private readonly catalogo = inject(CatalogoService);

  protected readonly hoy = hoyISO();
  protected readonly fecha = signal(this.hoy);
  protected readonly bloqueos = signal<Bloqueo[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);
  protected readonly exito = signal<string | null>(null);

  protected readonly habitaciones = signal<OpcionEspacio[]>([]);
  protected readonly salas = signal<OpcionEspacio[]>([]);

  // Formulario
  protected readonly espacioId = signal('');
  protected readonly desde = signal(this.hoy);
  protected readonly hasta = signal(sumarDias(this.hoy, 1));
  protected readonly motivo = signal('');
  protected readonly errores = signal<ErroresBloqueo>({});
  protected readonly enviando = signal(false);
  protected readonly errorEnvio = signal<string | null>(null);
  protected readonly afectadas = signal<ReservaAfectada[]>([]);

  // Desbloquear
  protected readonly liberando = signal<number | null>(null);
  protected readonly errorLiberar = signal<string | null>(null);

  protected readonly espacioElegido = computed(() => {
    const id = Number(this.espacioId());
    return [...this.habitaciones(), ...this.salas()].find((e) => e.id === id) ?? null;
  });

  protected readonly fechaTitulo = computed(() =>
    this.fecha() === this.hoy ? 'hoy' : `el ${fechaLarga(this.fecha())}`,
  );

  ngOnInit(): void {
    this.cargar();
    this.cargarEspacios();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set(false);
    this.recepcion.panel(this.fecha()).subscribe({
      next: (panel) => {
        this.bloqueos.set(panel.bloqueos);
        this.cargando.set(false);
      },
      error: () => {
        this.error.set(true);
        this.cargando.set(false);
      },
    });
  }

  protected elegirFecha(event: Event): void {
    const valor = (event.target as HTMLInputElement).value;
    if (valor) {
      this.fecha.set(valor);
      this.cargar();
    }
  }

  protected valor(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected cambiar(campo: 'espacioId' | 'desde' | 'hasta' | 'motivo', valor: string): void {
    this[campo].set(valor);
    this.afectadas.set([]);
    this.errorEnvio.set(null);
  }

  protected bloquear(event: Event): void {
    event.preventDefault();
    this.exito.set(null);
    const espacio = this.espacioElegido();
    const errores: ErroresBloqueo = {};
    if (!espacio) {
      errores.espacio = 'Elige el espacio que quieres bloquear.';
    }
    const errorFechas = errorPeriodoBloqueo(
      espacio?.tipo ?? 'HABITACION',
      this.desde(),
      this.hasta(),
    );
    if (errorFechas) {
      errores.fechas = errorFechas;
    }
    if (!this.motivo().trim()) {
      errores.motivo = 'Indica el motivo (por ejemplo, «Reparación del baño»).';
    }
    this.errores.set(errores);
    if (!espacio || Object.keys(errores).length > 0) {
      return;
    }

    this.enviando.set(true);
    this.errorEnvio.set(null);
    this.afectadas.set([]);
    this.recepcion
      .crearBloqueo({
        espacioId: espacio.id,
        ...periodoBloqueo(espacio.tipo, this.desde(), this.hasta()),
        motivo: this.motivo().trim(),
      })
      .subscribe({
        next: (bloqueo) => {
          this.enviando.set(false);
          this.exito.set(`${bloqueo.nombreEspacio} bloqueado: ${bloqueo.motivo}.`);
          this.motivo.set('');
          this.cargar();
        },
        error: (error: unknown) => {
          this.enviando.set(false);
          const afectadas =
            error instanceof HttpErrorResponse && error.status === 409
              ? ((error.error?.reservasAfectadas as ReservaAfectada[] | undefined) ?? [])
              : [];
          this.afectadas.set(afectadas);
          this.errorEnvio.set(
            afectadas.length > 0
              ? `No se puede bloquear ${espacio.nombre} del ${fechaLarga(this.desde())} al ${fechaLarga(
                  this.hasta(),
                )}: ${afectadas.length === 1 ? 'tiene 1 reserva activa' : `tiene ${afectadas.length} reservas activas`}.`
              : mensajeProblema(error, 'No se ha podido bloquear el espacio. Inténtalo de nuevo.'),
          );
        },
      });
  }

  protected pedirDesbloqueo(id: number): void {
    this.liberando.set(id);
    this.errorLiberar.set(null);
    this.exito.set(null);
  }

  protected desbloquear(bloqueo: Bloqueo): void {
    this.recepcion.desbloquear(bloqueo.id).subscribe({
      next: () => {
        this.liberando.set(null);
        this.exito.set(`${bloqueo.nombreEspacio} desbloqueado: vuelve a estar disponible.`);
        this.cargar();
      },
      error: (error: unknown) =>
        this.errorLiberar.set(mensajeProblema(error, 'No se ha podido desbloquear el espacio.')),
    });
  }

  protected momento(iso: string): string {
    return `${fechaLarga(fechaDe(iso))}, ${horaDe(iso)}`;
  }

  private cargarEspacios(): void {
    forkJoin({
      habitaciones: this.catalogo.habitaciones().pipe(catchError(() => of([] as Habitacion[]))),
      salas: this.catalogo.salas().pipe(catchError(() => of([] as Sala[]))),
    }).subscribe(({ habitaciones, salas }) => {
      this.habitaciones.set(
        [...habitaciones]
          .sort((a, b) => a.numero - b.numero)
          .map((h) => ({
            id: h.id,
            tipo: 'HABITACION' as const,
            nombre: `Habitación ${h.numero} (${h.tipo.nombre})`,
          })),
      );
      this.salas.set(salas.map((s) => ({ id: s.id, tipo: 'SALA' as const, nombre: s.nombre })));
    });
  }
}
