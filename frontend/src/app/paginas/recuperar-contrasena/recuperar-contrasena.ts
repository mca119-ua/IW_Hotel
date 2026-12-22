import { Component, DestroyRef, ElementRef, inject, signal, viewChild } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../seguridad/auth.service';

/** Segundos de espera antes de permitir reenviar el enlace de recuperación. */
export const SEGUNDOS_REENVIO = 30;

/**
 * Solicitud y confirmación de recuperación de acceso (CU-17, HU-18, RNF-07, mockup 2).
 * La confirmación es siempre neutra exista o no la cuenta, con caducidad de 15 min y reenvío con cuenta atrás.
 */
@Component({
  imports: [ReactiveFormsModule, RouterLink],
  selector: 'app-recuperar-contrasena',
  styleUrl: './recuperar-contrasena.scss',
  templateUrl: './recuperar-contrasena.html',
})
export class RecuperarContrasena {
  private readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly formulario = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email, Validators.maxLength(160)]],
  });

  protected readonly enviando = signal(false);
  protected readonly enviado = signal(false);
  protected readonly correoSolicitado = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);

  protected readonly reenviando = signal(false);
  protected readonly cuentaAtras = signal(0);
  protected readonly avisoReenvio = signal<string | null>(null);
  protected readonly errorReenvio = signal<string | null>(null);

  private readonly cajaError = viewChild<ElementRef<HTMLElement>>('cajaError');
  private readonly campoEmail = viewChild<ElementRef<HTMLInputElement>>('campoEmail');
  private temporizador: ReturnType<typeof setInterval> | null = null;

  constructor() {
    this.destroyRef.onDestroy(() => this.detenerCuentaAtras());
  }

  protected invalido(): boolean {
    const control = this.formulario.controls.email;
    return control.invalid && (control.touched || this.enviado());
  }

  protected enviar(): void {
    this.enviado.set(true);
    this.error.set(null);
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }
    const email = this.formulario.controls.email.value.trim();
    this.enviando.set(true);
    this.auth.solicitarRecuperacion(email).subscribe({
      next: () => {
        this.enviando.set(false);
        this.correoSolicitado.set(email);
        this.avisoReenvio.set(null);
        this.errorReenvio.set(null);
        this.iniciarCuentaAtras();
      },
      error: () => {
        this.enviando.set(false);
        this.error.set('No hemos podido enviar la solicitud. Inténtalo de nuevo en unos minutos.');
        setTimeout(() => this.cajaError()?.nativeElement.focus());
      },
    });
  }

  protected reenviar(): void {
    const email = this.correoSolicitado();
    if (!email || this.reenviando() || this.cuentaAtras() > 0) {
      return;
    }
    this.reenviando.set(true);
    this.avisoReenvio.set(null);
    this.errorReenvio.set(null);
    this.auth.solicitarRecuperacion(email).subscribe({
      next: () => {
        this.reenviando.set(false);
        this.avisoReenvio.set(`Si existe una cuenta con ${email}, hemos enviado un nuevo enlace.`);
        this.iniciarCuentaAtras();
      },
      error: () => {
        this.reenviando.set(false);
        this.errorReenvio.set(
          'No hemos podido reenviar el enlace. Inténtalo de nuevo en unos minutos.',
        );
      },
    });
  }

  protected cambiarCorreo(): void {
    this.detenerCuentaAtras();
    this.correoSolicitado.set(null);
    this.avisoReenvio.set(null);
    this.errorReenvio.set(null);
    this.error.set(null);
    setTimeout(() => {
      const input = this.campoEmail()?.nativeElement;
      input?.focus();
      input?.select();
    });
  }

  private iniciarCuentaAtras(): void {
    this.detenerCuentaAtras();
    this.cuentaAtras.set(SEGUNDOS_REENVIO);
    this.temporizador = setInterval(() => {
      const siguiente = this.cuentaAtras() - 1;
      if (siguiente <= 0) {
        this.detenerCuentaAtras();
      } else {
        this.cuentaAtras.set(siguiente);
      }
    }, 1000);
  }

  private detenerCuentaAtras(): void {
    if (this.temporizador !== null) {
      clearInterval(this.temporizador);
      this.temporizador = null;
    }
    this.cuentaAtras.set(0);
  }
}
