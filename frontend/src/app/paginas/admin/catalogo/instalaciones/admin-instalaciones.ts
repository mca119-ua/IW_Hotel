import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import {
  AccesoInstalacion,
  Instalacion,
  PeticionInstalacion,
} from '../../../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../../../catalogo/catalogo.service';
import { EstadoCarga } from '../../../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../../../catalogo/componentes/estado-error/estado-error';
import { accesoTexto } from '../../../../catalogo/formato';
import { errorAdmin } from '../../../../catalogo/formato-admin';

/** Mantenimiento de instalaciones del escaparate; ocultar no borra (RF-08, RF-29). */
@Component({
  selector: 'app-admin-instalaciones',
  imports: [FormsModule, EstadoCarga, EstadoError],
  templateUrl: './admin-instalaciones.html',
  styleUrl: './admin-instalaciones.scss',
})
export class AdminInstalaciones implements OnInit {
  private readonly catalogo = inject(CatalogoService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly accesoTexto = accesoTexto;

  protected readonly instalaciones = signal<Instalacion[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);

  protected readonly editando = signal<'nueva' | number | null>(null);
  protected nombre = '';
  protected descripcion = '';
  protected horario = '';
  protected acceso: AccesoInstalacion = 'PUBLICO';
  protected orden: number | null = 0;
  protected activa = true;
  protected readonly enviando = signal(false);
  protected readonly errorForm = signal<string | null>(null);
  protected readonly errores = signal<Record<string, string>>({});

  protected readonly aviso = signal<string | null>(null);
  protected readonly errorAccion = signal<string | null>(null);

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set(false);
    this.catalogo
      .instalaciones(true)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (instalaciones) => {
          this.instalaciones.set(instalaciones);
          this.cargando.set(false);
        },
        error: () => {
          this.error.set(true);
          this.cargando.set(false);
        },
      });
  }

  protected nueva(): void {
    this.abrir('nueva', {
      nombre: '',
      descripcion: '',
      horario: '',
      acceso: 'PUBLICO',
      orden: 0,
      activa: true,
    });
  }

  protected editar(i: Instalacion): void {
    this.abrir(i.id, {
      nombre: i.nombre,
      descripcion: i.descripcion ?? '',
      horario: i.horario ?? '',
      acceso: i.acceso,
      orden: i.orden,
      activa: i.activa,
    });
  }

  private abrir(
    id: 'nueva' | number,
    datos: {
      nombre: string;
      descripcion: string;
      horario: string;
      acceso: AccesoInstalacion;
      orden: number | null;
      activa: boolean;
    },
  ): void {
    this.nombre = datos.nombre;
    this.descripcion = datos.descripcion;
    this.horario = datos.horario;
    this.acceso = datos.acceso;
    this.orden = datos.orden;
    this.activa = datos.activa;
    this.editando.set(id);
    this.errorForm.set(null);
    this.errores.set({});
    this.aviso.set(null);
    this.errorAccion.set(null);
  }

  protected cancelar(): void {
    this.editando.set(null);
  }

  private validar(): Record<string, string> {
    const errores: Record<string, string> = {};
    if (!this.nombre.trim()) {
      errores['nombre'] = 'Indica el nombre de la instalación.';
    }
    if (this.orden === null || this.orden < 0) {
      errores['orden'] = 'El orden debe ser un número mayor o igual que cero.';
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
    const peticion: PeticionInstalacion = {
      nombre: this.nombre.trim(),
      descripcion: this.descripcion.trim() || null,
      horario: this.horario.trim() || null,
      acceso: this.acceso,
      orden: this.orden!,
      activa: this.activa,
    };
    const id = this.editando();
    this.enviando.set(true);
    this.errorForm.set(null);
    (id === 'nueva'
      ? this.catalogo.crearInstalacion(peticion)
      : this.catalogo.actualizarInstalacion(id as number, peticion)
    )
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (i) => {
          this.enviando.set(false);
          this.editando.set(null);
          this.aviso.set(
            id === 'nueva'
              ? `Instalación «${i.nombre}» creada.`
              : `Instalación «${i.nombre}» actualizada.`,
          );
          this.cargar();
        },
        error: (e: unknown) => {
          // Se conserva lo escrito para corregirlo (RNF-09)
          const problema = errorAdmin(e, 'No se ha podido guardar la instalación.');
          this.errorForm.set(problema.mensaje);
          this.errores.set(problema.campos);
          this.enviando.set(false);
        },
      });
  }

  /** Oculta o vuelve a mostrar la instalación con un PUT, sin borrarla (RF-29). */
  protected alternarVisibilidad(i: Instalacion): void {
    const peticion = this.peticionDe(i, !i.activa);
    this.enviando.set(true);
    this.errorAccion.set(null);
    this.aviso.set(null);
    this.catalogo
      .actualizarInstalacion(i.id, peticion)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (actualizada) => {
          this.enviando.set(false);
          this.aviso.set(
            actualizada.activa
              ? `Instalación «${actualizada.nombre}» visible de nuevo en la web.`
              : `Instalación «${actualizada.nombre}» oculta: deja de verse en la web pública, pero no se ha borrado.`,
          );
          this.cargar();
        },
        error: (e: unknown) => {
          this.enviando.set(false);
          this.errorAccion.set(
            errorAdmin(e, 'No se ha podido cambiar la visibilidad de la instalación.').mensaje,
          );
        },
      });
  }

  private peticionDe(i: Instalacion, activa: boolean): PeticionInstalacion {
    return {
      nombre: i.nombre,
      descripcion: i.descripcion ?? null,
      horario: i.horario ?? null,
      acceso: i.acceso,
      orden: i.orden,
      activa,
    };
  }
}
