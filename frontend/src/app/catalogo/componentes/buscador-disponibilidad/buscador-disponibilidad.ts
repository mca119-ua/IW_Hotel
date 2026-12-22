import { Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { hoyISO, nochesEntre, sumarDias } from '../../formato';
import { BusquedaDisponibilidad, ModoBusqueda } from './buscador-disponibilidad.modelos';

interface ErroresBusqueda {
  entrada?: string;
  salida?: string;
  fecha?: string;
  horaFin?: string;
}

/**
 * Buscador de disponibilidad de la portada (CU-04, RF-18, RF-19): permite
 * buscar habitaciones por fechas o salas por franja horaria. Valida las fechas
 * y emite la búsqueda; la página decide a dónde llevar los resultados.
 */
@Component({
  selector: 'app-buscador-disponibilidad',
  imports: [ReactiveFormsModule],
  templateUrl: './buscador-disponibilidad.html',
  styleUrl: './buscador-disponibilidad.scss',
})
export class BuscadorDisponibilidad implements OnInit {
  protected readonly hoy = hoyISO();
  protected readonly modo = signal<ModoBusqueda>('habitacion');
  protected readonly errores = signal<ErroresBusqueda>({});

  /** Búsqueda con la que se abre el buscador (por ejemplo, al editar desde los resultados). */
  readonly inicial = input<BusquedaDisponibilidad | null>(null);
  /** Oculta las pestañas y busca solo habitaciones (por ejemplo, en la página de habitaciones). */
  readonly soloHabitaciones = input(false);
  readonly buscar = output<BusquedaDisponibilidad>();

  protected readonly formulario = inject(NonNullableFormBuilder).group({
    entrada: [this.hoy],
    salida: [sumarDias(this.hoy, 3)],
    huespedes: [2],
    fecha: [this.hoy],
    horaInicio: ['09:00'],
    horaFin: ['18:00'],
    diaCompleto: [false],
    asistentes: [20],
  });

  protected readonly valores = signal(this.formulario.getRawValue());

  protected readonly noches = computed(() =>
    nochesEntre(this.valores().entrada, this.valores().salida),
  );

  ngOnInit(): void {
    const inicial = this.inicial();
    if (!inicial) {
      return;
    }

    this.modo.set(inicial.modo);
    if (inicial.modo === 'habitacion') {
      this.formulario.patchValue({
        entrada: inicial.entrada,
        salida: inicial.salida,
        huespedes: inicial.huespedes,
      });
      return;
    }

    this.formulario.patchValue({
      fecha: inicial.fecha,
      horaInicio: inicial.horaInicio ?? '09:00',
      horaFin: inicial.horaFin ?? '18:00',
      diaCompleto: inicial.diaCompleto,
      asistentes: inicial.asistentes,
    });
  }

  constructor() {
    this.formulario.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => {
      this.valores.set(this.formulario.getRawValue());
      this.errores.set({});
    });
  }

  protected cambiarModo(modo: ModoBusqueda): void {
    this.modo.set(modo);
    this.errores.set({});
  }

  protected enviar(): void {
    const errores = this.validar();
    this.errores.set(errores);
    if (Object.keys(errores).length > 0) {
      return;
    }

    const valores = this.formulario.getRawValue();
    if (this.modo() === 'habitacion') {
      this.buscar.emit({
        modo: 'habitacion',
        entrada: valores.entrada,
        salida: valores.salida,
        huespedes: valores.huespedes,
      });
      return;
    }

    this.buscar.emit({
      modo: 'sala',
      fecha: valores.fecha,
      horaInicio: valores.diaCompleto ? null : valores.horaInicio,
      horaFin: valores.diaCompleto ? null : valores.horaFin,
      diaCompleto: valores.diaCompleto,
      asistentes: valores.asistentes,
    });
  }

  private validar(): ErroresBusqueda {
    const errores: ErroresBusqueda = {};
    const valores = this.formulario.getRawValue();

    if (this.modo() === 'habitacion') {
      if (!valores.entrada || valores.entrada < this.hoy) {
        errores.entrada = 'Elige una fecha de entrada a partir de hoy.';
      }
      if (!valores.salida || valores.salida <= valores.entrada) {
        errores.salida = 'La salida debe ser posterior a la entrada.';
      }
      return errores;
    }

    if (!valores.fecha || valores.fecha < this.hoy) {
      errores.fecha = 'Elige una fecha a partir de hoy.';
    }
    if (
      !valores.diaCompleto &&
      (!valores.horaInicio || !valores.horaFin || valores.horaFin <= valores.horaInicio)
    ) {
      errores.horaFin = 'La hora de fin debe ser posterior a la de inicio.';
    }
    return errores;
  }
}
