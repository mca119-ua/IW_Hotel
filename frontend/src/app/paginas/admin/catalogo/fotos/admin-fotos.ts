import {
  Component,
  DestroyRef,
  ElementRef,
  OnInit,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { forkJoin } from 'rxjs';
import { Foto, Habitacion, Instalacion, Sala } from '../../../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../../../catalogo/catalogo.service';
import { EstadoCarga } from '../../../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../../../catalogo/componentes/estado-error/estado-error';
import { errorAdmin } from '../../../../catalogo/formato-admin';

type TipoDestino = 'instalacion' | 'habitacion' | 'sala';

interface OpcionDestino {
  id: number;
  nombre: string;
}

/** Tipos y tamaño que admite la API; el backend vuelve a comprobarlos por el contenido. */
const TIPOS_IMAGEN = ['image/jpeg', 'image/png', 'image/webp'];
const TAMANO_MAXIMO = 5 * 1024 * 1024;

/**
 * Fotos de instalaciones y espacios (CU-11; O-1, RF-29, RF-41): elegir el elemento, subir una
 * imagen, cambiar orden o principal, borrar y previsualizar. Los errores de tipo o tamaño no
 * vacían el formulario (RNF-09).
 */
@Component({
  selector: 'app-admin-fotos',
  imports: [FormsModule, EstadoCarga, EstadoError],
  templateUrl: './admin-fotos.html',
  styleUrl: './admin-fotos.scss',
})
export class AdminFotos implements OnInit {
  private readonly catalogo = inject(CatalogoService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly inputArchivo = viewChild<ElementRef<HTMLInputElement>>('archivo');

  protected readonly instalaciones = signal<Instalacion[]>([]);
  protected readonly habitaciones = signal<Habitacion[]>([]);
  protected readonly salas = signal<Sala[]>([]);

  protected readonly cargandoDestinos = signal(true);
  protected readonly errorDestinos = signal(false);
  protected readonly tipoDestino = signal<TipoDestino>('instalacion');
  protected readonly destinoId = signal<number | null>(null);

  protected readonly opciones = computed<OpcionDestino[]>(() => {
    switch (this.tipoDestino()) {
      case 'instalacion':
        return this.instalaciones().map((i) => ({
          id: i.id,
          nombre: i.nombre + (i.activa ? '' : ' (oculta)'),
        }));
      case 'habitacion':
        return this.habitaciones().map((h) => ({
          id: h.id,
          nombre: `Habitación ${h.numero} · ${h.tipo.nombre}` + (h.activa ? '' : ' (inactiva)'),
        }));
      default:
        return this.salas().map((s) => ({
          id: s.id,
          nombre: s.nombre + (s.activa ? '' : ' (inactiva)'),
        }));
    }
  });

  protected readonly etiquetaDestino = computed(() => {
    switch (this.tipoDestino()) {
      case 'instalacion':
        return 'Instalación';
      case 'habitacion':
        return 'Habitación';
      default:
        return 'Sala';
    }
  });

  protected readonly pluralDestino = computed(() => {
    switch (this.tipoDestino()) {
      case 'instalacion':
        return 'instalaciones';
      case 'habitacion':
        return 'habitaciones';
      default:
        return 'salas';
    }
  });

  protected readonly nombreDestino = computed(
    () => this.opciones().find((o) => o.id === this.destinoId())?.nombre ?? '',
  );

  protected readonly fotos = signal<Foto[]>([]);
  protected readonly cargandoFotos = signal(false);
  protected readonly errorFotos = signal(false);

  // Subida
  protected archivo: File | null = null;
  protected ordenSubida: number | null = 0;
  protected principalSubida = false;
  protected readonly vistaPrevia = signal<string | null>(null);
  protected readonly enviandoSubida = signal(false);
  protected readonly errorSubida = signal<string | null>(null);
  protected readonly erroresSubida = signal<Record<string, string>>({});

  // Edición de orden / principal y borrado
  protected readonly editandoFoto = signal<number | null>(null);
  protected ordenEdicion: number | null = null;
  protected principalEdicion = false;
  protected readonly errorEdicion = signal<string | null>(null);
  protected readonly confirmandoFoto = signal<number | null>(null);

  protected readonly trabajando = signal(false);
  protected readonly aviso = signal<string | null>(null);
  protected readonly errorAccion = signal<string | null>(null);

  ngOnInit(): void {
    this.cargarDestinos();
  }

  protected cargarDestinos(): void {
    this.cargandoDestinos.set(true);
    this.errorDestinos.set(false);
    forkJoin({
      instalaciones: this.catalogo.instalaciones(true),
      habitaciones: this.catalogo.habitaciones({ incluirInactivas: true }),
      salas: this.catalogo.salas({ incluirInactivas: true }),
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ instalaciones, habitaciones, salas }) => {
          this.instalaciones.set(instalaciones);
          this.habitaciones.set(habitaciones);
          this.salas.set(salas);
          this.cargandoDestinos.set(false);
          this.elegirPrimerDestino();
        },
        error: () => {
          this.cargandoDestinos.set(false);
          this.errorDestinos.set(true);
        },
      });
  }

  private elegirPrimerDestino(): void {
    const tipos: TipoDestino[] = ['instalacion', 'habitacion', 'sala'];
    for (const tipo of tipos) {
      this.tipoDestino.set(tipo);
      const primero = this.opciones()[0];
      if (primero) {
        this.destinoId.set(primero.id);
        this.cargarFotos();
        return;
      }
    }
    this.tipoDestino.set('instalacion');
    this.destinoId.set(null);
  }

  protected cambiarTipo(tipo: TipoDestino): void {
    if (tipo === this.tipoDestino()) {
      return;
    }
    this.limpiarCambioDestino();
    this.tipoDestino.set(tipo);
    this.destinoId.set(this.opciones()[0]?.id ?? null);
    this.cargarFotos();
  }

  protected cambiarDestino(id: number | null): void {
    if (id === this.destinoId()) {
      return;
    }
    this.limpiarCambioDestino();
    this.destinoId.set(id);
    this.cargarFotos();
  }

  private limpiarCambioDestino(): void {
    this.editandoFoto.set(null);
    this.confirmandoFoto.set(null);
    this.errorEdicion.set(null);
    this.errorAccion.set(null);
    this.aviso.set(null);
    this.limpiarFormularioSubida();
  }

  protected cargarFotos(): void {
    const id = this.destinoId();
    if (id === null) {
      this.fotos.set([]);
      return;
    }
    this.cargandoFotos.set(true);
    this.errorFotos.set(false);
    const peticion =
      this.tipoDestino() === 'instalacion'
        ? this.catalogo.fotosInstalacion(id)
        : this.catalogo.fotosEspacio(id);
    peticion.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (fotos) => {
        this.fotos.set(fotos);
        this.cargandoFotos.set(false);
      },
      error: () => {
        this.errorFotos.set(true);
        this.cargandoFotos.set(false);
      },
    });
  }

  private limpiarFormularioSubida(): void {
    this.archivo = null;
    this.ordenSubida = 0;
    this.principalSubida = false;
    this.errorSubida.set(null);
    this.erroresSubida.set({});
    this.liberarVistaPrevia();
    const input = this.inputArchivo();
    if (input) {
      input.nativeElement.value = '';
    }
  }

  protected elegirArchivo(evento: Event): void {
    const input = evento.target as HTMLInputElement;
    const fichero = input.files?.[0] ?? null;
    this.errorSubida.set(null);
    this.erroresSubida.set({});
    this.liberarVistaPrevia();
    this.archivo = fichero;
    if (fichero && typeof URL.createObjectURL === 'function') {
      this.vistaPrevia.set(URL.createObjectURL(fichero));
    }
  }

  private liberarVistaPrevia(): void {
    const url = this.vistaPrevia();
    if (url && typeof URL.revokeObjectURL === 'function') {
      URL.revokeObjectURL(url);
    }
    this.vistaPrevia.set(null);
  }

  private validarSubida(): Record<string, string> {
    const errores: Record<string, string> = {};
    if (!this.archivo) {
      errores['fichero'] = 'Selecciona una imagen para subir.';
    } else if (!TIPOS_IMAGEN.includes(this.archivo.type)) {
      errores['fichero'] = 'Solo se admiten imágenes JPEG, PNG o WebP.';
    } else if (this.archivo.size === 0) {
      errores['fichero'] = 'El fichero está vacío.';
    } else if (this.archivo.size > TAMANO_MAXIMO) {
      errores['fichero'] = 'La imagen no puede superar los 5 MB.';
    }
    if (this.ordenSubida === null || this.ordenSubida < 0) {
      errores['orden'] = 'El orden debe ser un número mayor o igual que cero.';
    }
    return errores;
  }

  protected subir(): void {
    const destinoId = this.destinoId();
    const errores = this.validarSubida();
    if (destinoId === null) {
      errores['fichero'] = errores['fichero'] ?? 'Elige primero una instalación o espacio.';
    }
    this.erroresSubida.set(errores);
    if (Object.keys(errores).length > 0) {
      this.errorSubida.set('Revisa los campos marcados.');
      return;
    }
    const fichero = this.archivo!;
    const datos = {
      orden: this.ordenSubida,
      principal: this.principalSubida,
    };
    this.enviandoSubida.set(true);
    this.errorSubida.set(null);
    this.aviso.set(null);
    this.errorAccion.set(null);
    const peticion =
      this.tipoDestino() === 'instalacion'
        ? this.catalogo.subirFotoInstalacion(destinoId!, fichero, datos)
        : this.catalogo.subirFotoEspacio(destinoId!, fichero, datos);
    peticion.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => {
        this.enviandoSubida.set(false);
        this.limpiarFormularioSubida();
        this.aviso.set('Foto subida correctamente.');
        this.cargarFotos();
      },
      error: (e: unknown) => {
        // Se conserva la imagen elegida, el orden y el formulario (RNF-09)
        const problema = errorAdmin(e, 'No se ha podido subir la foto.');
        this.errorSubida.set(problema.mensaje);
        this.erroresSubida.set({ ...this.erroresSubida(), ...problema.campos });
        this.enviandoSubida.set(false);
      },
    });
  }

  protected iniciarEdicion(f: Foto): void {
    this.editandoFoto.set(f.id);
    this.ordenEdicion = f.orden;
    this.principalEdicion = f.principal;
    this.errorEdicion.set(null);
    this.confirmandoFoto.set(null);
    this.aviso.set(null);
    this.errorAccion.set(null);
  }

  protected cancelarEdicion(): void {
    this.editandoFoto.set(null);
    this.errorEdicion.set(null);
  }

  protected guardarEdicion(f: Foto): void {
    if (this.ordenEdicion === null || this.ordenEdicion < 0) {
      this.errorEdicion.set('El orden debe ser un número mayor o igual que cero.');
      return;
    }
    this.trabajando.set(true);
    this.errorEdicion.set(null);
    this.errorAccion.set(null);
    this.catalogo
      .actualizarFoto(f.id, {
        orden: this.ordenEdicion,
        principal: this.principalEdicion,
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.trabajando.set(false);
          this.editandoFoto.set(null);
          this.aviso.set('Foto actualizada.');
          this.cargarFotos();
        },
        error: (e: unknown) => {
          this.trabajando.set(false);
          this.errorEdicion.set(errorAdmin(e, 'No se ha podido actualizar la foto.').mensaje);
        },
      });
  }

  protected pedirBorrar(f: Foto): void {
    this.confirmandoFoto.set(f.id);
    this.errorAccion.set(null);
    this.editandoFoto.set(null);
  }

  protected cancelarBorrar(): void {
    this.confirmandoFoto.set(null);
  }

  protected borrar(f: Foto): void {
    this.trabajando.set(true);
    this.errorAccion.set(null);
    this.aviso.set(null);
    this.catalogo
      .borrarFoto(f.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.trabajando.set(false);
          this.confirmandoFoto.set(null);
          this.aviso.set('Foto eliminada.');
          this.cargarFotos();
        },
        error: (e: unknown) => {
          this.trabajando.set(false);
          this.confirmandoFoto.set(null);
          this.errorAccion.set(errorAdmin(e, 'No se ha podido borrar la foto.').mensaje);
        },
      });
  }

  protected tamano(f: Foto): string {
    if (f.tamanoBytes === null || f.tamanoBytes === undefined) {
      return '—';
    }
    return f.tamanoBytes >= 1024 * 1024
      ? `${(f.tamanoBytes / (1024 * 1024)).toFixed(1)} MB`
      : `${Math.max(1, Math.round(f.tamanoBytes / 1024))} KB`;
  }
}
