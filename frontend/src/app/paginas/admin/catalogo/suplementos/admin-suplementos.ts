import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import {
  Ambito,
  PeticionSuplemento,
  Suplemento,
  Unidad,
} from '../../../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../../../catalogo/catalogo.service';
import { EstadoCarga } from '../../../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../../../catalogo/componentes/estado-error/estado-error';
import { ambitoTexto, euros, unidadTexto } from '../../../../catalogo/formato';
import { errorAdmin } from '../../../../catalogo/formato-admin';

/** Aviso que acompaña a toda edición de suplementos (RF-27). */
export const AVISO_SUPLEMENTOS =
  'Los precios ya congelados en reservas existentes no cambian: modificar un suplemento solo afecta a las reservas nuevas.';

/** Mantenimiento de suplementos de habitación y de sala (CU-11; RF-08, RF-27, RF-41). */
@Component({
  selector: 'app-admin-suplementos',
  imports: [FormsModule, EstadoCarga, EstadoError],
  templateUrl: './admin-suplementos.html',
  styleUrl: './admin-suplementos.scss',
})
export class AdminSuplementos implements OnInit {
  private readonly catalogo = inject(CatalogoService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly euros = euros;
  protected readonly ambitoTexto = ambitoTexto;
  protected readonly unidadTexto = unidadTexto;
  protected readonly avisoSuplementos = AVISO_SUPLEMENTOS;

  protected readonly suplementos = signal<Suplemento[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);
  protected filtroAmbito: Ambito | '' = '';

  protected readonly editando = signal<'nuevo' | number | null>(null);
  protected ambito: Ambito = 'HABITACION';
  protected nombre = '';
  protected precio: number | null = null;
  protected unidad: Unidad = 'NOCHE';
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
      .suplementos(this.filtroAmbito || undefined)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (suplementos) => {
          this.suplementos.set(suplementos);
          this.cargando.set(false);
        },
        error: () => {
          this.error.set(true);
          this.cargando.set(false);
        },
      });
  }

  protected nuevo(): void {
    this.abrir('nuevo', {
      ambito: this.filtroAmbito || 'HABITACION',
      nombre: '',
      precio: null,
      unidad: 'NOCHE',
    });
  }

  protected editar(s: Suplemento): void {
    this.abrir(s.id, {
      ambito: s.ambito,
      nombre: s.nombre,
      precio: s.precio,
      unidad: s.unidad,
    });
  }

  private abrir(
    id: 'nuevo' | number,
    datos: {
      ambito: Ambito;
      nombre: string;
      precio: number | null;
      unidad: Unidad;
    },
  ): void {
    this.ambito = datos.ambito;
    this.nombre = datos.nombre;
    this.precio = datos.precio;
    this.unidad = datos.unidad;
    this.editando.set(id);
    this.errorForm.set(null);
    this.errores.set({});
    this.aviso.set(null);
    this.errorBorrado.set(null);
    this.confirmando.set(null);
  }

  protected cancelar(): void {
    this.editando.set(null);
  }

  private validar(): Record<string, string> {
    const errores: Record<string, string> = {};
    if (!this.nombre.trim()) {
      errores['nombre'] = 'Indica el nombre del suplemento.';
    }
    if (this.precio === null || Number.isNaN(this.precio)) {
      errores['precio'] = 'Indica el precio.';
    } else if (this.precio < 0) {
      errores['precio'] = 'El precio no puede ser negativo.';
    } else if (Math.round(this.precio * 100) / 100 !== this.precio) {
      errores['precio'] = 'Como mucho dos decimales.';
    }
    return errores;
  }

  protected guardar(): void {
    const errores = this.validar();
    this.errores.set(errores);
    if (Object.keys(errores).length > 0) {
      this.errorForm.set('Revisa los campos marcados.');
      return;
    }
    const peticion: PeticionSuplemento = {
      ambito: this.ambito,
      nombre: this.nombre.trim(),
      precio: this.precio!,
      unidad: this.unidad,
    };
    const id = this.editando();
    this.enviando.set(true);
    this.errorForm.set(null);
    (id === 'nuevo'
      ? this.catalogo.crearSuplemento(peticion)
      : this.catalogo.actualizarSuplemento(id as number, peticion)
    )
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (s) => {
          this.enviando.set(false);
          this.editando.set(null);
          this.aviso.set(
            id === 'nuevo'
              ? `Suplemento «${s.nombre}» creado.`
              : `Suplemento «${s.nombre}» actualizado. ${AVISO_SUPLEMENTOS}`,
          );
          this.cargar();
        },
        error: (e: unknown) => {
          // El formulario se queda como está para poder corregirlo (RNF-09)
          const problema = errorAdmin(e, 'No se ha podido guardar el suplemento.');
          this.errorForm.set(problema.mensaje);
          this.errores.set(problema.campos);
          this.enviando.set(false);
        },
      });
  }

  protected pedirBorrado(s: Suplemento): void {
    this.confirmando.set(s.id);
    this.errorBorrado.set(null);
  }

  protected cancelarBorrado(): void {
    this.confirmando.set(null);
  }

  protected borrar(s: Suplemento): void {
    this.enviando.set(true);
    this.catalogo
      .borrarSuplemento(s.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.enviando.set(false);
          this.confirmando.set(null);
          this.aviso.set(`Se ha eliminado el suplemento «${s.nombre}».`);
          this.cargar();
        },
        error: (e: unknown) => {
          this.enviando.set(false);
          this.confirmando.set(null);
          this.errorBorrado.set(errorAdmin(e, 'No se ha podido borrar el suplemento.').mensaje);
        },
      });
  }
}
