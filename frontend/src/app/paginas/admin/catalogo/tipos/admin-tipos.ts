import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { TipoHabitacion } from '../../../../catalogo/catalogo.modelos';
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

const SIN_TARIFAS: TarifasFormulario = { baja: null, media: null, alta: null };

/** Mantenimiento de tipos de habitación con sus tarifas por temporada (RF-08, RF-11, RF-27). */
@Component({
  selector: 'app-admin-tipos',
  imports: [FormsModule, CamposTarifas, EstadoCarga, EstadoError],
  templateUrl: './admin-tipos.html',
  styleUrl: './admin-tipos.scss',
})
export class AdminTipos implements OnInit {
  private readonly catalogo = inject(CatalogoService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly euros = euros;
  protected readonly avisoTarifas = AVISO_TARIFAS;

  protected readonly tipos = signal<TipoHabitacion[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);

  protected readonly editando = signal<'nuevo' | number | null>(null);
  protected nombre = '';
  protected descripcion = '';
  protected readonly tarifas = signal<TarifasFormulario>({ ...SIN_TARIFAS });
  protected readonly enviando = signal(false);
  protected readonly errorForm = signal<string | null>(null);
  protected readonly errores = signal<Record<string, string>>({});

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
      .tiposHabitacion()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (tipos) => {
          this.tipos.set(tipos);
          this.cargando.set(false);
        },
        error: () => {
          this.error.set(true);
          this.cargando.set(false);
        },
      });
  }

  protected nuevo(): void {
    this.abrir('nuevo', '', '', { ...SIN_TARIFAS });
  }

  protected editar(t: TipoHabitacion): void {
    this.abrir(t.id, t.nombre, t.descripcion ?? '', tarifasAFormulario(t.tarifas));
  }

  private abrir(
    id: 'nuevo' | number,
    nombre: string,
    descripcion: string,
    t: TarifasFormulario,
  ): void {
    this.nombre = nombre;
    this.descripcion = descripcion;
    this.tarifas.set(t);
    this.editando.set(id);
    this.errorForm.set(null);
    this.errores.set({});
    this.aviso.set(null);
    this.confirmando.set(null);
  }

  protected cancelar(): void {
    this.editando.set(null);
  }

  protected guardar(): void {
    const errores = errorTarifas(this.tarifas());
    if (!this.nombre.trim()) {
      errores['nombre'] = 'Indica el nombre del tipo.';
    }
    this.errores.set(errores);
    if (Object.keys(errores).length > 0) {
      this.errorForm.set('Revisa los campos marcados.');
      return;
    }
    const peticion = {
      nombre: this.nombre.trim(),
      descripcion: this.descripcion.trim() || null,
      tarifas: tarifasDeFormulario(this.tarifas()),
    };
    const id = this.editando();
    this.enviando.set(true);
    this.errorForm.set(null);
    (id === 'nuevo'
      ? this.catalogo.crearTipoHabitacion(peticion)
      : this.catalogo.actualizarTipoHabitacion(id as number, peticion)
    )
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (t) => {
          this.enviando.set(false);
          this.editando.set(null);
          this.aviso.set(
            id === 'nuevo'
              ? `Tipo «${t.nombre}» creado.`
              : `Tipo «${t.nombre}» actualizado. ${AVISO_TARIFAS}`,
          );
          this.cargar();
        },
        error: (e: unknown) => {
          const problema = errorAdmin(e, 'No se ha podido guardar el tipo de habitación.');
          this.errorForm.set(problema.mensaje);
          this.errores.set(problema.campos);
          this.enviando.set(false);
        },
      });
  }

  protected pedirBorrado(t: TipoHabitacion): void {
    this.confirmando.set(t.id);
    this.errorBorrado.set(null);
  }

  protected cancelarBorrado(): void {
    this.confirmando.set(null);
  }

  protected borrar(t: TipoHabitacion): void {
    this.enviando.set(true);
    this.catalogo
      .borrarTipoHabitacion(t.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.enviando.set(false);
          this.confirmando.set(null);
          this.aviso.set(`Se ha eliminado el tipo «${t.nombre}».`);
          this.cargar();
        },
        error: (e: unknown) => {
          this.enviando.set(false);
          this.confirmando.set(null);
          this.errorBorrado.set(
            errorAdmin(e, 'No se ha podido eliminar el tipo de habitación.').mensaje,
          );
        },
      });
  }
}
