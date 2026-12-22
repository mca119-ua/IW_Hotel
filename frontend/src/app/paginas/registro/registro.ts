import { HttpErrorResponse } from '@angular/common/http';
import {
  Component,
  DestroyRef,
  ElementRef,
  OnInit,
  computed,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { EMPTY, catchError, exhaustMap, filter, fromEvent, merge, Subscription, timer } from 'rxjs';
import { ProblemaApi } from '../../seguridad/auth.modelos';
import { AuthService } from '../../seguridad/auth.service';
import {
  EsperaRegistro,
  guardarEspera,
  leerEspera,
  olvidarEspera,
} from '../../seguridad/espera-registro';
import { esRutaReserva, rutaInterna } from '../../seguridad/ruta-interna';

/** Cada cuánto se pregunta si la cuenta ya está activada (RF-42). */
export const INTERVALO_ACTIVACION_MS = 4000;

const PATRON_TELEFONO = /^\+?[0-9 ()-]{6,25}$/;

type CampoRegistro =
  | 'nombre'
  | 'apellidos'
  | 'fechaNacimiento'
  | 'nacionalidad'
  | 'email'
  | 'telefono'
  | 'paisResidencia'
  | 'codigoPostal'
  | 'ciudad'
  | 'privacidad';

const CAMPOS_VALIDABLES: readonly CampoRegistro[] = [
  'nombre',
  'apellidos',
  'fechaNacimiento',
  'nacionalidad',
  'email',
  'telefono',
  'paisResidencia',
  'codigoPostal',
  'ciudad',
  'privacidad',
];

function fechaPasada(control: AbstractControl<string>): ValidationErrors | null {
  const valor = control.value;
  if (!valor) {
    return null;
  }
  const hoy = fechaHoyIso();
  return valor < hoy ? null : { fechaPasada: true };
}

function fechaHoyIso(): string {
  const ahora = new Date();
  const anio = ahora.getFullYear();
  const mes = String(ahora.getMonth() + 1).padStart(2, '0');
  const dia = String(ahora.getDate()).padStart(2, '0');
  return `${anio}-${mes}-${dia}`;
}

/**
 * Página de registro de clientes (CU-02, RF-21, RNF-08, RNF-09, mockup 1).
 * Tras enviar datos válidos muestra «Revisa tu correo» con opción de corregir el correo o reenviar el enlace.
 *
 * Durante una reserva («volver» apunta a /reserva), la cuenta se crea al aceptar la privacidad, con todos los
 * datos completos, y se espera aquí a que se active para continuar con la misma selección (RF-39, RF-42).
 */
@Component({
  imports: [ReactiveFormsModule, RouterLink],
  selector: 'app-registro',
  styleUrl: './registro.scss',
  templateUrl: './registro.html',
})
export class Registro implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  /** Página a la que volver, de la URL (withComponentInputBinding). */
  readonly volver = input<string>();
  private readonly destino = computed(() => rutaInterna(this.volver()));
  protected readonly paramsVolver = computed(() => ({ volver: this.destino() }));
  protected readonly enReserva = computed(() => esRutaReserva(this.destino()));

  protected readonly fechaMaxima = fechaHoyIso();

  protected readonly formulario = inject(NonNullableFormBuilder).group({
    nombre: ['', [Validators.required, Validators.maxLength(80)]],
    apellidos: ['', [Validators.required, Validators.maxLength(120)]],
    fechaNacimiento: ['', [Validators.required, fechaPasada]],
    nacionalidad: ['', [Validators.required, Validators.maxLength(60)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(160)]],
    telefono: [
      '',
      [Validators.required, Validators.maxLength(25), Validators.pattern(PATRON_TELEFONO)],
    ],
    paisResidencia: ['', [Validators.required, Validators.maxLength(60)]],
    codigoPostal: ['', [Validators.required, Validators.maxLength(12)]],
    ciudad: ['', [Validators.required, Validators.maxLength(80)]],
    aceptaBoletin: [false],
    privacidad: [false, Validators.requiredTrue],
  });

  protected readonly enviando = signal(false);
  protected readonly enviado = signal(false);
  protected readonly correoRegistrado = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly erroresServidor = signal<Partial<Record<CampoRegistro, string>>>({});

  protected readonly reenviando = signal(false);
  protected readonly avisoReenvio = signal<string | null>(null);
  protected readonly errorReenvio = signal<string | null>(null);

  /** Registro pendiente de activar durante una reserva. */
  private readonly espera = signal<EsperaRegistro | null>(null);
  protected readonly activada = signal(false);
  protected readonly caducada = signal(false);
  protected readonly continuando = signal(false);
  protected readonly errorContinuar = signal<string | null>(null);
  private vigilancia?: Subscription;

  private readonly cajaError = viewChild<ElementRef<HTMLElement>>('cajaError');
  private readonly campoEmail = viewChild<ElementRef<HTMLInputElement>>('campoEmail');

  ngOnInit(): void {
    if (this.auth.autenticado()) {
      void this.router.navigateByUrl(this.destino() ?? this.auth.panel());
      return;
    }
    this.destroyRef.onDestroy(() => this.vigilancia?.unsubscribe());
    const guardada = leerEspera();
    if (guardada && guardada.volver === this.destino()) {
      this.esperarActivacion(guardada);
    }
    // Al editar un campo, se limpia su error de servidor para no dejar avisos obsoletos (RNF-09).
    for (const campo of CAMPOS_VALIDABLES) {
      const control: AbstractControl = this.formulario.controls[campo];
      control.valueChanges
        .pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe(() => this.limpiarErrorServidor(campo));
    }
    if (this.enReserva()) {
      this.formulario.valueChanges
        .pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe(() => this.permitirPrivacidad());
      this.permitirPrivacidad();
    }
  }

  protected invalido(campo: CampoRegistro): boolean {
    if (this.erroresServidor()[campo]) {
      return true;
    }
    const control = this.formulario.controls[campo];
    return control.invalid && (control.touched || this.enviado());
  }

  protected mensajeCampo(campo: CampoRegistro): string | null {
    const delServidor = this.erroresServidor()[campo];
    if (delServidor) {
      return delServidor;
    }
    const control = this.formulario.controls[campo];
    if (!control.invalid || (!control.touched && !this.enviado())) {
      return null;
    }
    if (campo === 'privacidad') {
      return 'Debes aceptar la política de privacidad para crear tu cuenta.';
    }
    if (control.hasError('required')) {
      return MENSAJES_REQUERIDO[campo];
    }
    if (control.hasError('email')) {
      return 'El correo no tiene un formato válido (por ejemplo, nombre@dominio.com).';
    }
    if (control.hasError('fechaPasada')) {
      return 'La fecha de nacimiento debe ser anterior a hoy.';
    }
    if (control.hasError('pattern') && campo === 'telefono') {
      return 'Escribe un teléfono válido (entre 6 y 25 dígitos, puede empezar por +).';
    }
    if (control.hasError('maxlength')) {
      const maximo = control.getError('maxlength')?.requiredLength as number | undefined;
      return `No puede superar los ${maximo ?? ''} caracteres.`;
    }
    return 'Revisa este campo.';
  }

  /** Todo relleno y correcto, salvo la casilla de privacidad. */
  protected datosCompletos(): boolean {
    return CAMPOS_VALIDABLES.every(
      (campo) =>
        campo === 'privacidad' ||
        (this.formulario.controls[campo].valid && !this.erroresServidor()[campo]),
    );
  }

  /** Durante una reserva, la casilla de privacidad solo se puede marcar con todos los datos completos (RF-42). */
  private permitirPrivacidad(): void {
    const casilla = this.formulario.controls.privacidad;
    const completos = this.datosCompletos();
    if (completos && casilla.disabled) {
      casilla.enable({ emitEvent: false });
    } else if (!completos && casilla.enabled) {
      casilla.disable({ emitEvent: false });
    }
  }

  /** Durante una reserva, aceptar la privacidad crea la cuenta y envía el correo (RF-42). */
  protected alCambiarPrivacidad(): void {
    if (this.enReserva() && this.formulario.controls.privacidad.value && !this.enviando()) {
      this.registrar();
    }
  }

  protected registrar(): void {
    this.enviado.set(true);
    this.error.set(null);
    this.erroresServidor.set({});
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }
    const datos = this.formulario.getRawValue();
    this.enviando.set(true);
    this.auth.registrar(datos).subscribe({
      next: ({ identificador }) => {
        this.enviando.set(false);
        this.avisoReenvio.set(null);
        this.errorReenvio.set(null);
        const correo = datos.email.trim();
        const volver = this.destino();
        if (volver && this.enReserva()) {
          const espera = { correo, identificador, volver };
          guardarEspera(espera);
          this.esperarActivacion(espera);
        } else {
          this.correoRegistrado.set(correo);
        }
      },
      error: (e: unknown) => {
        this.enviando.set(false);
        this.desmarcarPrivacidad();
        this.manejarErrorServidor(e);
      },
    });
  }

  protected corregirCorreo(): void {
    this.vigilancia?.unsubscribe();
    this.espera.set(null);
    olvidarEspera();
    this.desmarcarPrivacidad();
    this.correoRegistrado.set(null);
    this.avisoReenvio.set(null);
    this.errorReenvio.set(null);
    this.error.set(null);
    this.erroresServidor.set({});
    setTimeout(() => {
      const input = this.campoEmail()?.nativeElement;
      input?.focus();
      input?.select();
    });
  }

  protected reenviarEnlace(): void {
    const email = this.correoRegistrado();
    if (!email || this.reenviando()) {
      return;
    }
    this.reenviando.set(true);
    this.avisoReenvio.set(null);
    this.errorReenvio.set(null);
    this.auth.reenviarActivacion(email).subscribe({
      next: () => {
        this.reenviando.set(false);
        this.avisoReenvio.set(`Hemos enviado un nuevo enlace de activación a ${email}.`);
      },
      error: () => {
        this.reenviando.set(false);
        this.errorReenvio.set(
          'No hemos podido reenviar el enlace. Inténtalo de nuevo en unos minutos.',
        );
      },
    });
  }

  /** Inicia la sesión de la cuenta activada y vuelve a la reserva, que recomprueba la disponibilidad. */
  protected continuarReserva(): void {
    const espera = this.espera();
    if (!espera || !this.activada() || this.continuando()) {
      return;
    }
    this.continuando.set(true);
    this.errorContinuar.set(null);
    this.auth.entrarTrasActivar(espera.identificador).subscribe({
      next: () => {
        olvidarEspera();
        void this.router.navigateByUrl(espera.volver);
      },
      error: (e: unknown) => {
        this.continuando.set(false);
        if (e instanceof HttpErrorResponse && e.status === 410) {
          this.darPorCaducada();
        } else {
          this.errorContinuar.set(
            'No hemos podido iniciar tu sesión. Inténtalo de nuevo en unos segundos.',
          );
        }
      },
    });
  }

  /** Pregunta cada pocos segundos, solo con la pestaña a la vista, hasta que la cuenta se active. */
  private esperarActivacion(espera: EsperaRegistro): void {
    this.espera.set(espera);
    this.correoRegistrado.set(espera.correo);
    this.activada.set(false);
    this.caducada.set(false);
    this.errorContinuar.set(null);
    this.vigilancia?.unsubscribe();
    this.vigilancia = merge(
      timer(0, INTERVALO_ACTIVACION_MS),
      fromEvent(document, 'visibilitychange'),
    )
      .pipe(
        filter(() => !document.hidden),
        exhaustMap(() =>
          this.auth.cuentaActivada(espera.identificador).pipe(
            catchError((e: unknown) => {
              // Un fallo puntual de conexión no interrumpe la espera
              if (e instanceof HttpErrorResponse && e.status === 410) {
                this.darPorCaducada();
              }
              return EMPTY;
            }),
          ),
        ),
      )
      .subscribe((activada) => {
        if (activada) {
          this.activada.set(true);
          this.vigilancia?.unsubscribe();
        }
      });
  }

  /** El identificador ya no vale: solo queda entrar con la contraseña, sin perder la selección. */
  private darPorCaducada(): void {
    this.vigilancia?.unsubscribe();
    olvidarEspera();
    this.activada.set(false);
    this.caducada.set(true);
  }

  /** Durante una reserva hay que volver a marcarla, porque marcarla es lo que crea la cuenta. */
  private desmarcarPrivacidad(): void {
    if (this.enReserva()) {
      this.formulario.controls.privacidad.reset(false);
      this.enviado.set(false);
    }
  }

  private manejarErrorServidor(e: unknown): void {
    if (e instanceof HttpErrorResponse && e.status === 400) {
      const cuerpo = e.error as ProblemaApi | null;
      const mapa: Partial<Record<CampoRegistro, string>> = {};
      for (const item of cuerpo?.errores ?? []) {
        if (esCampoRegistro(item.campo) && !mapa[item.campo]) {
          mapa[item.campo] = formatearMensajeServidor(item.mensaje);
        }
      }
      this.erroresServidor.set(mapa);
      if (this.enReserva()) {
        this.permitirPrivacidad();
      }
      this.error.set(
        Object.keys(mapa).length > 0
          ? 'Revisa los campos marcados en rojo. Hemos conservado todos tus datos.'
          : (cuerpo?.detail ?? 'Revisa los datos introducidos.'),
      );
    } else {
      this.error.set('No hemos podido completar el registro. Inténtalo de nuevo en unos minutos.');
    }
    setTimeout(() => this.cajaError()?.nativeElement.focus());
  }

  private limpiarErrorServidor(campo: CampoRegistro): void {
    if (!this.erroresServidor()[campo]) {
      return;
    }
    this.erroresServidor.update((actual) => {
      const copia = { ...actual };
      delete copia[campo];
      return copia;
    });
  }
}

const MENSAJES_REQUERIDO: Record<Exclude<CampoRegistro, 'privacidad'>, string> = {
  nombre: 'Escribe tu nombre.',
  apellidos: 'Escribe tus apellidos.',
  fechaNacimiento: 'Indica tu fecha de nacimiento.',
  nacionalidad: 'Indica tu nacionalidad.',
  email: 'Escribe tu correo electrónico.',
  telefono: 'Escribe tu teléfono de contacto.',
  paisResidencia: 'Indica tu país de residencia.',
  codigoPostal: 'Escribe tu código postal.',
  ciudad: 'Escribe tu ciudad.',
};

function esCampoRegistro(valor: string): valor is CampoRegistro {
  return (CAMPOS_VALIDABLES as readonly string[]).includes(valor);
}

function formatearMensajeServidor(mensaje: string): string {
  const limpio = mensaje.trim();
  if (!limpio) {
    return 'Revisa este campo.';
  }
  const inicial = limpio.charAt(0).toUpperCase() + limpio.slice(1);
  return /[.!?]$/.test(inicial) ? inicial : `${inicial}.`;
}
