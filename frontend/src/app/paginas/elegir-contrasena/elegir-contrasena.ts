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
import { EnlaceInfo, ProblemaApi } from '../../seguridad/auth.modelos';
import { AuthService } from '../../seguridad/auth.service';
import { leerEspera } from '../../seguridad/espera-registro';

/** Misma regla que el backend (NuevaContrasenaPeticion.REGLA): 8–72 caracteres, al menos una letra y un número. */
const REGLA_CONTRASENA = /^(?=.*\p{L})(?=.*\d).{8,72}$/u;

export type ModoEnlace = 'activacion' | 'recuperacion';

type EstadoPagina = 'comprobando' | 'formulario' | 'invalido' | 'activada';

function contraseniasIguales(grupo: AbstractControl): ValidationErrors | null {
  const password = grupo.get('password')?.value as string | undefined;
  const confirmar = grupo.get('confirmarPassword')?.value as string | undefined;
  if (!confirmar) {
    return null;
  }
  return password === confirmar ? null : { noCoinciden: true };
}

/**
 * Pantalla a la que llevan los enlaces de correo:
 * - /activar?token=... (modo «activacion»): elige contraseña y muestra «Cuenta activada» + botón de acceso.
 * - /nueva-contrasena?token=... (modo «recuperacion»): elige nueva contraseña y redirige al login con aviso.
 * Si el enlace ha caducado o ya se ha usado, lo explica y ofrece pedir uno nuevo (CU-17, RF-06).
 */
@Component({
  imports: [ReactiveFormsModule, RouterLink],
  selector: 'app-elegir-contrasena',
  styleUrl: './elegir-contrasena.scss',
  templateUrl: './elegir-contrasena.html',
})
export class ElegirContrasena implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly fb = inject(NonNullableFormBuilder);

  /** Parámetro ?token=... y data.modo de la ruta (withComponentInputBinding). */
  readonly token = input<string>();
  readonly modo = input<ModoEnlace>('activacion');

  /** Registro a mitad de una reserva hecho en esta misma pestaña: se vuelve a él para continuar (RF-42). */
  protected readonly espera = leerEspera();

  protected readonly esActivacion = computed(() => this.modo() === 'activacion');
  protected readonly estado = signal<EstadoPagina>('comprobando');
  protected readonly enlace = signal<EnlaceInfo | null>(null);
  protected readonly enviando = signal(false);
  protected readonly enviado = signal(false);
  protected readonly mostrarPassword = signal(false);
  protected readonly mostrarConfirmar = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly errorPasswordServidor = signal<string | null>(null);

  protected readonly formulario = this.fb.group(
    {
      password: ['', [Validators.required, Validators.pattern(REGLA_CONTRASENA)]],
      confirmarPassword: ['', Validators.required],
    },
    { validators: contraseniasIguales },
  );

  /** Formulario para pedir otro enlace de activación cuando el actual ha caducado o ya se ha usado. */
  protected readonly formularioReenvio = this.fb.group({
    email: ['', [Validators.required, Validators.email, Validators.maxLength(160)]],
  });
  protected readonly reenviando = signal(false);
  protected readonly reenvioEnviado = signal(false);
  protected readonly avisoReenvio = signal<string | null>(null);
  protected readonly errorReenvio = signal<string | null>(null);

  private readonly cajaError = viewChild<ElementRef<HTMLElement>>('cajaError');

  ngOnInit(): void {
    this.formulario.controls.password.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => this.errorPasswordServidor.set(null));

    const token = this.token()?.trim();
    if (!token) {
      this.estado.set('invalido');
      return;
    }
    const tipoEsperado = this.esActivacion() ? 'ACTIVACION' : 'RECUPERACION';
    this.auth.comprobarEnlace(token).subscribe({
      next: (info) => {
        if (info.tipo !== tipoEsperado) {
          this.estado.set('invalido');
          return;
        }
        this.enlace.set(info);
        this.estado.set('formulario');
      },
      error: (e: unknown) => {
        if (e instanceof HttpErrorResponse && e.status === 410) {
          this.estado.set('invalido');
        } else {
          this.estado.set('invalido');
          this.error.set(
            'No hemos podido comprobar el enlace en este momento. Inténtalo de nuevo o pide uno nuevo.',
          );
        }
      },
    });
  }

  protected invalidoPassword(): boolean {
    if (this.errorPasswordServidor()) {
      return true;
    }
    const control = this.formulario.controls.password;
    return control.invalid && (control.touched || this.enviado());
  }

  protected invalidoConfirmar(): boolean {
    const control = this.formulario.controls.confirmarPassword;
    const tocado = control.touched || this.enviado();
    return tocado && (control.invalid || this.formulario.hasError('noCoinciden'));
  }

  protected mensajePassword(): string | null {
    const delServidor = this.errorPasswordServidor();
    if (delServidor) {
      return delServidor;
    }
    const control = this.formulario.controls.password;
    if (!control.invalid || (!control.touched && !this.enviado())) {
      return null;
    }
    if (control.hasError('required')) {
      return 'Escribe tu contraseña.';
    }
    return 'Debe tener entre 8 y 72 caracteres, con al menos una letra y un número.';
  }

  protected mensajeConfirmar(): string | null {
    const control = this.formulario.controls.confirmarPassword;
    if (!control.touched && !this.enviado()) {
      return null;
    }
    if (control.hasError('required')) {
      return 'Vuelve a escribir la contraseña para confirmarla.';
    }
    if (this.formulario.hasError('noCoinciden')) {
      return 'Las contraseñas no coinciden.';
    }
    return null;
  }

  protected guardar(): void {
    this.enviado.set(true);
    this.error.set(null);
    this.errorPasswordServidor.set(null);
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }
    const token = this.token()?.trim() ?? '';
    const password = this.formulario.controls.password.value;
    this.enviando.set(true);

    const peticion = this.esActivacion()
      ? this.auth.activarCuenta(token, password)
      : this.auth.restablecerContrasena(token, password);

    peticion.subscribe({
      next: () => {
        this.enviando.set(false);
        if (this.esActivacion()) {
          this.estado.set('activada');
        } else {
          void this.router.navigate(['/iniciar-sesion'], {
            queryParams: { motivo: 'contrasena-cambiada' },
          });
        }
      },
      error: (e: unknown) => {
        this.enviando.set(false);
        if (e instanceof HttpErrorResponse && e.status === 410) {
          this.estado.set('invalido');
          return;
        }
        if (e instanceof HttpErrorResponse && e.status === 400) {
          const cuerpo = e.error as ProblemaApi | null;
          const errPass = cuerpo?.errores?.find((item) => item.campo === 'password');
          if (errPass) {
            const msg = errPass.mensaje.trim();
            this.errorPasswordServidor.set(msg.charAt(0).toUpperCase() + msg.slice(1) + '.');
          }
          this.error.set(cuerpo?.detail ?? 'Revisa la contraseña e inténtalo de nuevo.');
        } else {
          this.error.set(
            'No hemos podido guardar la contraseña. Inténtalo de nuevo en unos minutos.',
          );
        }
        setTimeout(() => this.cajaError()?.nativeElement.focus());
      },
    });
  }

  protected invalidoEmailReenvio(): boolean {
    const control = this.formularioReenvio.controls.email;
    return control.invalid && (control.touched || this.reenvioEnviado());
  }

  protected pedirNuevoEnlaceActivacion(): void {
    this.reenvioEnviado.set(true);
    this.avisoReenvio.set(null);
    this.errorReenvio.set(null);
    if (this.formularioReenvio.invalid) {
      this.formularioReenvio.markAllAsTouched();
      return;
    }
    const email = this.formularioReenvio.controls.email.value.trim();
    this.reenviando.set(true);
    this.auth.reenviarActivacion(email).subscribe({
      next: () => {
        this.reenviando.set(false);
        this.avisoReenvio.set(
          `Si existe una cuenta pendiente de activar con ${email}, te hemos enviado un nuevo enlace.`,
        );
      },
      error: () => {
        this.reenviando.set(false);
        this.errorReenvio.set(
          'No hemos podido enviar el enlace. Inténtalo de nuevo en unos minutos.',
        );
      },
    });
  }
}
