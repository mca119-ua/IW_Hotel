import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { forkJoin } from 'rxjs';
import { Sala, Tarifas, TipoHabitacion } from '../../../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../../../catalogo/catalogo.service';
import { EstadoCarga } from '../../../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../../../catalogo/componentes/estado-error/estado-error';
import { euros } from '../../../../catalogo/formato';
import {
  AVISO_TARIFAS,
  errorAdmin,
  errorTarifas,
  TarifasFormulario,
  tarifasAFormulario,
  tarifasDeFormulario,
} from '../../../../catalogo/formato-admin';
import { CamposTarifas } from '../campos-tarifas';

/** Qué fila de la matriz se está editando. */
interface Seleccion {
  tipo: 'tipo' | 'sala';
  id: number;
  nombre: string;
}

/**
 * Matriz de tarifas: tipos de habitación (por noche) y salas (por hora) por temporada (RF-11).
 * Cambiar una tarifa no toca las reservas ya hechas (RF-27).
 */
@Component({
  selector: 'app-admin-tarifas',
  imports: [CamposTarifas, EstadoCarga, EstadoError],
  templateUrl: './admin-tarifas.html',
  styleUrl: './admin-tarifas.scss',
})
export class AdminTarifas implements OnInit {
  private readonly catalogo = inject(CatalogoService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly euros = euros;
  protected readonly avisoTarifas = AVISO_TARIFAS;

  protected readonly tipos = signal<TipoHabitacion[]>([]);
  protected readonly salas = signal<Sala[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);

  protected readonly seleccion = signal<Seleccion | null>(null);
  protected readonly tarifas = signal<TarifasFormulario>({ baja: null, media: null, alta: null });
  protected readonly enviando = signal(false);
  protected readonly errorForm = signal<string | null>(null);
  protected readonly errores = signal<Record<string, string>>({});
  protected readonly aviso = signal<string | null>(null);

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set(false);
    forkJoin({
      tipos: this.catalogo.tiposHabitacion(),
      salas: this.catalogo.salas({ incluirInactivas: true }),
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ tipos, salas }) => {
          this.tipos.set(tipos);
          this.salas.set(salas);
          this.cargando.set(false);
        },
        error: () => {
          this.error.set(true);
          this.cargando.set(false);
        },
      });
  }

  protected editarTipo(t: TipoHabitacion): void {
    this.abrir({ tipo: 'tipo', id: t.id, nombre: t.nombre }, t.tarifas);
  }

  protected editarSala(s: Sala): void {
    this.abrir({ tipo: 'sala', id: s.id, nombre: s.nombre }, s.tarifas);
  }

  private abrir(seleccion: Seleccion, tarifas: Tarifas): void {
    this.seleccion.set(seleccion);
    this.tarifas.set(tarifasAFormulario(tarifas));
    this.errorForm.set(null);
    this.errores.set({});
    this.aviso.set(null);
  }

  protected cancelar(): void {
    this.seleccion.set(null);
  }

  protected guardar(): void {
    const elegido = this.seleccion();
    if (!elegido) {
      return;
    }
    const errores = errorTarifas(this.tarifas());
    this.errores.set(errores);
    if (Object.keys(errores).length > 0) {
      this.errorForm.set('Revisa los precios marcados.');
      return;
    }
    const tarifas = tarifasDeFormulario(this.tarifas());
    this.enviando.set(true);
    this.errorForm.set(null);
    (elegido.tipo === 'tipo'
      ? this.catalogo.cambiarTarifasTipo(elegido.id, tarifas)
      : this.catalogo.cambiarTarifasSala(elegido.id, tarifas)
    )
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.enviando.set(false);
          this.seleccion.set(null);
          this.aviso.set(`Tarifas de «${elegido.nombre}» actualizadas. ${AVISO_TARIFAS}`);
          this.cargar();
        },
        error: (e: unknown) => {
          const problema = errorAdmin(e, 'No se han podido guardar las tarifas.');
          this.errorForm.set(problema.mensaje);
          this.errores.set(problema.campos);
          this.enviando.set(false);
        },
      });
  }
}
