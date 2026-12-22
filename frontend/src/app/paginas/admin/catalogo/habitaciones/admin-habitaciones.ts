import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { forkJoin } from 'rxjs';
import {
  Habitacion,
  PeticionHabitacion,
  TipoHabitacion,
} from '../../../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../../../catalogo/catalogo.service';
import { EstadoCarga } from '../../../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../../../catalogo/componentes/estado-error/estado-error';
import { errorAdmin, textoBaja } from '../../../../catalogo/formato-admin';

/** Datos del formulario; los números pueden estar vacíos mientras se escribe. */
interface FormularioHabitacion {
  numero: number | null;
  planta: number | null;
  tipoId: number | null;
  plazas: number | null;
  vistas: string;
  superficieM2: number | null;
  activa: boolean;
}

const VACIO: FormularioHabitacion = {
  numero: null,
  planta: null,
  tipoId: null,
  plazas: 2,
  vistas: '',
  superficieM2: null,
  activa: true,
};

/** Mantenimiento de habitaciones (RF-08, RF-28): con reservas no se borran, se desactivan. */
@Component({
  selector: 'app-admin-habitaciones',
  imports: [FormsModule, EstadoCarga, EstadoError],
  templateUrl: './admin-habitaciones.html',
  styleUrl: './admin-habitaciones.scss',
})
export class AdminHabitaciones implements OnInit {
  private readonly catalogo = inject(CatalogoService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly habitaciones = signal<Habitacion[]>([]);
  protected readonly tipos = signal<TipoHabitacion[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);

  // Filtros del listado
  protected incluirInactivas = true;
  protected filtroTipo: number | null = null;
  protected filtroPlanta: number | null = null;

  // Formulario: null = cerrado; 'nueva' o el id de la habitación que se edita
  protected readonly editando = signal<'nueva' | number | null>(null);
  protected form: FormularioHabitacion = { ...VACIO };
  protected readonly enviando = signal(false);
  protected readonly errorForm = signal<string | null>(null);
  protected readonly errores = signal<Record<string, string>>({});

  protected readonly aviso = signal<string | null>(null);
  protected readonly errorBaja = signal<string | null>(null);
  protected readonly confirmando = signal<number | null>(null);

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set(false);
    forkJoin({
      habitaciones: this.catalogo.habitaciones({
        incluirInactivas: this.incluirInactivas,
        tipoId: this.filtroTipo ?? undefined,
        planta: this.filtroPlanta ?? undefined,
      }),
      tipos: this.catalogo.tiposHabitacion(),
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ habitaciones, tipos }) => {
          this.habitaciones.set(habitaciones);
          this.tipos.set(tipos);
          this.cargando.set(false);
        },
        error: () => {
          this.error.set(true);
          this.cargando.set(false);
        },
      });
  }

  protected nueva(): void {
    this.abrir('nueva', { ...VACIO, tipoId: this.tipos()[0]?.id ?? null });
  }

  protected editar(h: Habitacion): void {
    this.abrir(h.id, {
      numero: h.numero,
      planta: h.planta,
      tipoId: h.tipo.id,
      plazas: h.plazas,
      vistas: h.vistas ?? '',
      superficieM2: h.superficieM2,
      activa: h.activa,
    });
  }

  private abrir(id: 'nueva' | number, form: FormularioHabitacion): void {
    this.form = form;
    this.editando.set(id);
    this.errorForm.set(null);
    this.errores.set({});
    this.aviso.set(null);
    this.confirmando.set(null);
  }

  protected cancelar(): void {
    this.editando.set(null);
  }

  /** Errores que se ven sin llamar a la API; los demás los valida el backend. */
  private validar(): Record<string, string> {
    const f = this.form;
    const errores: Record<string, string> = {};
    if (!f.numero || f.numero <= 0) {
      errores['numero'] = 'Indica un número de habitación positivo.';
    }
    if (f.planta === null || f.planta < 0 || f.planta > 50) {
      errores['planta'] = 'La planta debe estar entre 0 y 50.';
    }
    if (f.tipoId === null) {
      errores['tipoId'] = 'Elige el tipo de habitación.';
    }
    if (!f.plazas || f.plazas < 1 || f.plazas > 20) {
      errores['plazas'] = 'Las plazas deben estar entre 1 y 20.';
    }
    if (f.superficieM2 !== null && f.superficieM2 <= 0) {
      errores['superficieM2'] = 'La superficie debe ser positiva.';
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
    const f = this.form;
    const peticion: PeticionHabitacion = {
      numero: f.numero!,
      planta: f.planta!,
      tipoId: f.tipoId!,
      plazas: f.plazas!,
      vistas: f.vistas.trim() || null,
      superficieM2: f.superficieM2,
      activa: f.activa,
    };
    const id = this.editando();
    this.enviando.set(true);
    this.errorForm.set(null);
    (id === 'nueva'
      ? this.catalogo.crearHabitacion(peticion)
      : this.catalogo.actualizarHabitacion(id as number, peticion)
    )
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (h) => {
          this.enviando.set(false);
          this.editando.set(null);
          this.aviso.set(
            id === 'nueva'
              ? `Habitación ${h.numero} creada.`
              : `Habitación ${h.numero} actualizada.`,
          );
          this.cargar();
        },
        error: (e: unknown) => {
          // El formulario se queda como está para poder corregirlo
          const problema = errorAdmin(e, 'No se ha podido guardar la habitación.');
          this.errorForm.set(problema.mensaje);
          this.errores.set(problema.campos);
          this.enviando.set(false);
        },
      });
  }

  protected pedirBaja(h: Habitacion): void {
    this.confirmando.set(h.id);
    this.errorBaja.set(null);
  }

  protected darDeBaja(h: Habitacion): void {
    this.enviando.set(true);
    this.catalogo
      .bajaHabitacion(h.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (resultado) => {
          this.enviando.set(false);
          this.confirmando.set(null);
          this.aviso.set(textoBaja(resultado, `la habitación ${h.numero}`));
          this.cargar();
        },
        error: (e: unknown) => {
          this.enviando.set(false);
          this.errorBaja.set(errorAdmin(e, 'No se ha podido dar de baja la habitación.').mensaje);
        },
      });
  }

  protected cancelarBaja(): void {
    this.confirmando.set(null);
  }
}
