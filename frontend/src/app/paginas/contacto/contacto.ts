import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ContactoService } from './contacto.service';

/**
 * Página de contacto (CU-20, mockup 3 «Contacto»): datos del hotel, mapa y formulario.
 * El mensaje se guarda en el backend y solo lo puede leer el webmaster (RF-30).
 */
@Component({
  imports: [ReactiveFormsModule, RouterLink],
  selector: 'app-contacto',
  styleUrl: './contacto.scss',
  templateUrl: './contacto.html',
})
export class Contacto {
  private readonly servicio = inject(ContactoService);

  protected readonly formulario = inject(NonNullableFormBuilder).group({
    nombre: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(160)]],
    mensaje: ['', [Validators.required, Validators.maxLength(2000)]],
    privacidad: [false, Validators.requiredTrue],
  });

  private readonly largoMensaje = toSignal(this.formulario.controls.mensaje.valueChanges, {
    initialValue: '',
  });

  protected readonly enviando = signal(false);
  protected readonly enviado = signal(false);
  protected readonly error = signal<string | null>(null);

  protected restantes(): number {
    return 2000 - this.largoMensaje().length;
  }

  protected invalido(campo: 'nombre' | 'email' | 'mensaje' | 'privacidad'): boolean {
    const control = this.formulario.controls[campo];
    return control.invalid && control.touched;
  }

  protected enviar(): void {
    this.error.set(null);
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }
    this.enviando.set(true);
    this.servicio.enviar(this.formulario.getRawValue()).subscribe({
      next: () => {
        this.enviando.set(false);
        this.enviado.set(true);
      },
      error: (e: unknown) => {
        this.enviando.set(false);
        this.error.set(
          e instanceof HttpErrorResponse && e.status === 400
            ? 'Revisa los datos: alguno no es válido.'
            : 'No hemos podido enviar el mensaje. Inténtalo de nuevo en unos minutos.',
        );
      },
    });
  }

  protected otroMensaje(): void {
    this.formulario.reset();
    this.enviado.set(false);
  }
}
