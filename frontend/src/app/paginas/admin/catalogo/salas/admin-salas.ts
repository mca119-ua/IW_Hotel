import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { forkJoin } from 'rxjs';
import { Sala, Suplemento } from '../../../../catalogo/catalogo.modelos';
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
  textoBaja,
} from '../../../../catalogo/formato-admin';
import { CamposTarifas } from '../campos-tarifas';

const SIN_TARIFAS: TarifasFormulario = { baja: null, media: null, alta: null };

/** Mantenimiento de salas con su tarifa por hora y baja con desactivación (RF-08, RF-11, RF-28). */
@Component({
  selector: 'app-admin-salas',
  imports: [FormsModule, CamposTarifas, EstadoCarga, EstadoError],
  templateUrl: './admin-salas.html',
  styleUrl: './admin-salas.scss',
})
export class AdminSalas implements OnInit {
  private readonly catalogo = inject(CatalogoService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly euros = euros;
  protected readonly avisoTarifas = AVISO_TARIFAS;

  protected readonly salas = signal<Sala[]>([]);
  /** Servicios y suplementos que una sala puede ofrecer (ámbito SALA). */
  protected readonly servicios = signal<Suplemento[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);
  protected incluirInactivas = true;

  protected readonly editando = signal<'nueva' | number | null>(null);
  protected nombre = '';
  protected aforo: number | null = null;
  protected descripcion = '';
  protected superficieM2: number | null = null;
  protected activa = true;
  /** Equipamiento separado por comas. */
  protected equipamiento = '';
  protected readonly servicioIds = signal<number[]>([]);
  protected readonly tarifas = signal<TarifasFormulario>({ ...SIN_TARIFAS });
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
      salas: this.catalogo.salas({ incluirInactivas: this.incluirInactivas }),
      servicios: this.catalogo.suplementos('SALA'),
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ salas, servicios }) => {
          this.salas.set(salas);
          this.servicios.set(servicios);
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
      aforo: null,
      descripcion: '',
      superficieM2: null,
      activa: true,
      equipamiento: '',
      servicioIds: [],
      tarifas: { ...SIN_TARIFAS },
    });
  }

  protected editar(s: Sala): void {
    this.abrir(s.id, {
      nombre: s.nombre,
      aforo: s.aforo,
      descripcion: s.descripcion ?? '',
      superficieM2: s.superficieM2,
      activa: s.activa,
      equipamiento: (s.equipamiento ?? []).join(', '),
      servicioIds: s.servicios.map((x) => x.id),
      tarifas: tarifasAFormulario(s.tarifas),
    });
  }

  private abrir(
    id: 'nueva' | number,
    d: {
      nombre: string;
      aforo: number | null;
      descripcion: string;
      superficieM2: number | null;
      activa: boolean;
      equipamiento: string;
      servicioIds: number[];
      tarifas: TarifasFormulario;
    },
  ): void {
    this.nombre = d.nombre;
    this.aforo = d.aforo;
    this.descripcion = d.descripcion;
    this.superficieM2 = d.superficieM2;
    this.activa = d.activa;
    this.equipamiento = d.equipamiento;
    this.servicioIds.set(d.servicioIds);
    this.tarifas.set(d.tarifas);
    this.editando.set(id);
    this.errorForm.set(null);
    this.errores.set({});
    this.aviso.set(null);
    this.confirmando.set(null);
  }

  protected cancelar(): void {
    this.editando.set(null);
  }

  protected servicioMarcado(id: number): boolean {
    return this.servicioIds().includes(id);
  }

  protected alternarServicio(id: number, marcado: boolean): void {
    this.servicioIds.update((ids) =>
      marcado ? [...new Set([...ids, id])] : ids.filter((x) => x !== id),
    );
  }

  protected guardar(): void {
    const errores = errorTarifas(this.tarifas());
    if (!this.nombre.trim()) {
      errores['nombre'] = 'Indica el nombre de la sala.';
    }
    if (!this.aforo || this.aforo <= 0) {
      errores['aforo'] = 'El aforo debe ser positivo.';
    }
    if (!this.descripcion.trim()) {
      errores['descripcion'] = 'Escribe una descripción.';
    }
    if (this.superficieM2 !== null && this.superficieM2 <= 0) {
      errores['superficieM2'] = 'La superficie debe ser positiva.';
    }
    this.errores.set(errores);
    if (Object.keys(errores).length > 0) {
      this.errorForm.set('Revisa los campos marcados.');
      return;
    }
    const peticion = {
      nombre: this.nombre.trim(),
      aforo: this.aforo!,
      descripcion: this.descripcion.trim(),
      superficieM2: this.superficieM2,
      activa: this.activa,
      equipamiento: this.equipamiento
        .split(',')
        .map((e) => e.trim())
        .filter((e) => e !== ''),
      servicioIds: this.servicioIds(),
      tarifas: tarifasDeFormulario(this.tarifas()),
    };
    const id = this.editando();
    this.enviando.set(true);
    this.errorForm.set(null);
    (id === 'nueva'
      ? this.catalogo.crearSala(peticion)
      : this.catalogo.actualizarSala(id as number, peticion)
    )
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (s) => {
          this.enviando.set(false);
          this.editando.set(null);
          this.aviso.set(
            id === 'nueva'
              ? `Sala «${s.nombre}» creada.`
              : `Sala «${s.nombre}» actualizada. ${AVISO_TARIFAS}`,
          );
          this.cargar();
        },
        error: (e: unknown) => {
          const problema = errorAdmin(e, 'No se ha podido guardar la sala.');
          this.errorForm.set(problema.mensaje);
          this.errores.set(problema.campos);
          this.enviando.set(false);
        },
      });
  }

  protected pedirBaja(s: Sala): void {
    this.confirmando.set(s.id);
    this.errorBaja.set(null);
  }

  protected cancelarBaja(): void {
    this.confirmando.set(null);
  }

  protected darDeBaja(s: Sala): void {
    this.enviando.set(true);
    this.catalogo
      .bajaSala(s.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (resultado) => {
          this.enviando.set(false);
          this.confirmando.set(null);
          this.aviso.set(textoBaja(resultado, `la sala «${s.nombre}»`));
          this.cargar();
        },
        error: (e: unknown) => {
          this.enviando.set(false);
          this.errorBaja.set(errorAdmin(e, 'No se ha podido dar de baja la sala.').mensaje);
        },
      });
  }
}
