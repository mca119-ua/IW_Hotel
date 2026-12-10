import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, ElementRef, OnInit, inject, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ProblemaApi } from '../../seguridad/auth.modelos';
import { AuthService } from '../../seguridad/auth.service';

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

  protected readonly fechaMaxima = fechaHoyIso();

  protected readonly formulario = inject(NonNullableFormBuilder).group({
    nombre: ['', [Validators.required, Validators.maxLength(80)]],
    apellidos: ['', [Validators.required, Validators.maxLength(120)]],
    fechaNacimiento: ['', [Validators.required, fechaPasada]],
    nacionalidad: ['', [Validators.required, Validators.maxLength(60)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(160)]],
    telefono: ['', [Validators.required, Validators.maxLength(25), Validators.pattern(PATRON_TELEFONO)]],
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

  private readonly cajaError = viewChild<ElementRef<HTMLElement>>('cajaError');
  private readonly campoEmail = viewChild<ElementRef<HTMLInputElement>>('campoEmail');

  ngOnInit(): void {
    if (this.auth.autenticado()) {
      void this.router.navigateByUrl(this.auth.panel());
      return;
    }
    // Al editar un campo, se limpia su error de servidor para no dejar avisos obsoletos (RNF-09).
    for (const campo of CAMPOS_VALIDABLES) {
      const control: AbstractControl = this.formulario.controls[campo];
      control.valueChanges
        .pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe(() => this.limpiarErrorServidor(campo));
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
      next: () => {
        this.enviando.set(false);
        this.correoRegistrado.set(datos.email.trim());
        this.avisoReenvio.set(null);
        this.errorReenvio.set(null);
      },
      error: (e: unknown) => {
        this.enviando.set(false);
        this.manejarErrorServidor(e);
      },
    });
  }

  protected corregirCorreo(): void {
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
        this.errorReenvio.set('No hemos podido reenviar el enlace. Inténtalo de nuevo en unos minutos.');
      },
    });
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
