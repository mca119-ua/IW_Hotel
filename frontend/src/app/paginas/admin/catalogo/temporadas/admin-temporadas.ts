import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { NivelTemporada, PeriodoTemporada, Temporada } from '../../../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../../../catalogo/catalogo.service';
import { fecha } from '../../../../catalogo/formato';
import { EstadoCarga } from '../../../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../../../catalogo/componentes/estado-error/estado-error';
import { errorAdmin, errorPeriodo } from '../../../../catalogo/formato-admin';

/** Temporadas (fijas: baja, media y alta) y mantenimiento de sus periodos de fechas (RF-11). */
@Component({
  selector: 'app-admin-temporadas',
  imports: [FormsModule, EstadoCarga, EstadoError],
  templateUrl: './admin-temporadas.html',
  styleUrl: './admin-temporadas.scss',
})
export class AdminTemporadas implements OnInit {
  private readonly catalogo = inject(CatalogoService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly fecha = fecha;

  protected readonly temporadas = signal<Temporada[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);
  /** Todos los periodos juntos, para comprobar solapes. */
  protected readonly periodos = computed(() => this.temporadas().flatMap((t) => t.periodos));

  protected readonly editando = signal<'nuevo' | number | null>(null);
  protected nivel: NivelTemporada = 'ALTA';
  protected inicio = '';
  protected fin = '';
  protected readonly enviando = signal(false);
  protected readonly errorForm = signal<string | null>(null);
  protected readonly errorFechas = signal<string | null>(null);

  protected readonly aviso = signal<string | null>(null);
  protected readonly errorBorrado = signal<string | null>(null);
  protected readonly confirmando = signal<number | null>(null);

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set(false);
    this.catalogo
      .temporadas()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (temporadas) => {
          this.temporadas.set(temporadas);
          this.cargando.set(false);
        },
        error: () => {
          this.error.set(true);
          this.cargando.set(false);
        },
      });
  }

  protected nuevo(nivel: NivelTemporada = 'ALTA'): void {
    this.abrir('nuevo', nivel, '', '');
  }

  protected editar(p: PeriodoTemporada): void {
    this.abrir(p.id, p.nivel, p.fechaInicio, p.fechaFin);
  }

  private abrir(id: 'nuevo' | number, nivel: NivelTemporada, inicio: string, fin: string): void {
    this.nivel = nivel;
    this.inicio = inicio;
    this.fin = fin;
    this.editando.set(id);
    this.errorForm.set(null);
    this.errorFechas.set(null);
    this.aviso.set(null);
    this.confirmando.set(null);
  }

  protected cancelar(): void {
    this.editando.set(null);
  }

  protected guardar(): void {
    const id = this.editando();
    const problema = errorPeriodo(
      this.inicio,
      this.fin,
      this.periodos(),
      id === 'nuevo' ? null : (id as number),
    );
    this.errorFechas.set(problema);
    if (problema) {
      this.errorForm.set('Revisa las fechas del periodo.');
      return;
    }
    const peticion = { nivel: this.nivel, fechaInicio: this.inicio, fechaFin: this.fin };
    this.enviando.set(true);
    this.errorForm.set(null);
    (id === 'nuevo'
      ? this.catalogo.crearPeriodo(peticion)
      : this.catalogo.actualizarPeriodo(id as number, peticion)
    )
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.enviando.set(false);
          this.editando.set(null);
          this.aviso.set(id === 'nuevo' ? 'Periodo creado.' : 'Periodo actualizado.');
          this.cargar();
        },
        error: (e: unknown) => {
          // Se conservan las fechas escritas (RNF-09)
          const resultado = errorAdmin(e, 'No se ha podido guardar el periodo.');
          this.errorForm.set(resultado.mensaje);
          this.enviando.set(false);
        },
      });
  }

  protected pedirBorrado(p: PeriodoTemporada): void {
    this.confirmando.set(p.id);
    this.errorBorrado.set(null);
  }

  protected cancelarBorrado(): void {
    this.confirmando.set(null);
  }

  protected borrar(p: PeriodoTemporada): void {
    this.enviando.set(true);
    this.catalogo
      .borrarPeriodo(p.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.enviando.set(false);
          this.confirmando.set(null);
          this.aviso.set(
            'Periodo eliminado. Esas fechas quedan sin precio hasta que otro periodo las cubra.',
          );
          this.cargar();
        },
        error: (e: unknown) => {
          this.enviando.set(false);
          this.confirmando.set(null);
          this.errorBorrado.set(errorAdmin(e, 'No se ha podido eliminar el periodo.').mensaje);
        },
      });
  }
}
