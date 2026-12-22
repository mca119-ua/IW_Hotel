import { HttpErrorResponse } from '@angular/common/http';
import {
  Component,
  ElementRef,
  OnInit,
  computed,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { MotivoAcceso } from '../../seguridad/auth.modelos';
import { AuthService } from '../../seguridad/auth.service';
import { rutaInterna } from '../../seguridad/ruta-interna';

const MENSAJES: Record<MotivoAcceso, string> = {
  cierre: 'Has cerrado sesión.',
  inactividad:
    'Hemos cerrado tu sesión por inactividad. Vuelve a entrar para continuar donde lo dejaste.',
  caducada: 'Tu sesión ha caducado. Vuelve a entrar para continuar.',
  'contrasena-cambiada': 'Contraseña cambiada. Ya puedes iniciar sesión con tu nueva contraseña.',
};

/**
 * Página de acceso para clientes, recepción y administración (CU-03, mockup 2 «Acceso»).
 * Tras entrar, vuelve a la página que se pedía (parámetro «volver») o al panel del rol (RF-13).
 */
@Component({
  imports: [ReactiveFormsModule, RouterLink],
  selector: 'app-iniciar-sesion',
  styleUrl: './iniciar-sesion.scss',
  templateUrl: './iniciar-sesion.html',
})
export class IniciarSesion implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  /** Parámetros de la URL (withComponentInputBinding). */
  readonly motivo = input<string>();
  readonly volver = input<string>();

  protected readonly formulario = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
    recordar: [false],
  });

  protected readonly enviando = signal(false);
  protected readonly enviado = signal(false);
  protected readonly mostrarPassword = signal(false);
  protected readonly error = signal<string | null>(null);
  /** Al pasar al registro se conserva la página pedida (p. ej. la reserva a medias). */
  protected readonly paramsRegistro = computed(() => ({ volver: rutaInterna(this.volver()) }));
  protected readonly aviso = computed(() => MENSAJES[this.motivo() as MotivoAcceso] ?? null);

  private readonly cajaError = viewChild<ElementRef<HTMLElement>>('cajaError');

  ngOnInit(): void {
    // Con la sesión ya iniciada no tiene sentido volver a entrar
    if (this.auth.autenticado()) {
      void this.router.navigateByUrl(this.destino());
    }
  }

  protected invalido(campo: 'email' | 'password'): boolean {
    const control = this.formulario.controls[campo];
    return control.invalid && (control.touched || this.enviado());
  }

  protected entrar(): void {
    this.enviado.set(true);
    this.error.set(null);
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }
    const { email, password, recordar } = this.formulario.getRawValue();
    this.enviando.set(true);
    this.auth.iniciarSesion(email, password, recordar).subscribe({
      next: (usuario) => {
        this.enviando.set(false);
        void this.router.navigateByUrl(this.destino(this.auth.panel(usuario)));
      },
      error: (e: unknown) => {
        this.enviando.set(false);
        // Se conserva el correo y se vacía solo la contraseña (mockup 2, nota 2). El aviso de «campo vacío»
        // no se muestra hasta que se vuelva a enviar: el mensaje general ya explica qué ha pasado.
        this.formulario.controls.password.reset('');
        this.enviado.set(false);
        this.error.set(
          e instanceof HttpErrorResponse && e.status === 401
            ? 'El correo o la contraseña no son correctos. Revisa los datos e inténtalo de nuevo.'
            : 'No hemos podido conectar con el servidor. Inténtalo de nuevo en unos minutos.',
        );
        setTimeout(() => this.cajaError()?.nativeElement.focus());
      },
    });
  }

  /** La página pedida antes de entrar, si es una ruta interna segura; si no, el panel del usuario. */
  private destino(panel = this.auth.panel()): string {
    return rutaInterna(this.volver()) ?? panel;
  }
}
