import { Component, OnInit, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { EstadoCarga } from '../../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../../catalogo/componentes/estado-error/estado-error';
import { fecha } from '../../../catalogo/formato';
import { Perfil, SesionAbierta } from '../../../cuenta/cuenta.modelos';
import { CuentaService } from '../../../cuenta/cuenta.service';
import { fechaDe, horaDe, mensajeProblema } from '../../../reservas/formato-reserva';

const TELEFONO = /^$|^\+?[0-9 ()-]{6,25}$/;

/**
 * Mi perfil (CU-18; RF-31, RF-32): datos personales, ofertas, cambio de
 * contraseña por enlace y sesiones abiertas.
 */
@Component({
  imports: [ReactiveFormsModule, RouterLink, EstadoCarga, EstadoError],
  selector: 'app-mi-perfil',
  styleUrl: './mi-perfil.scss',
  templateUrl: './mi-perfil.html',
})
export class MiPerfil implements OnInit {
  private readonly cuenta = inject(CuentaService);
  private readonly constructorFormulario = inject(NonNullableFormBuilder);

  protected readonly formulario = this.constructorFormulario.group({
    nombre: ['', [Validators.required, Validators.maxLength(80)]],
    apellidos: ['', [Validators.required, Validators.maxLength(120)]],
    telefono: ['', [Validators.maxLength(25), Validators.pattern(TELEFONO)]],
    fechaNacimiento: [''],
    nacionalidad: ['', [Validators.maxLength(60)]],
    paisResidencia: ['', [Validators.maxLength(60)]],
    codigoPostal: ['', [Validators.maxLength(12)]],
    ciudad: ['', [Validators.maxLength(80)]],
  });
  protected readonly ofertas = this.constructorFormulario.control(false);

  protected readonly perfil = signal<Perfil | null>(null);
  protected readonly sesiones = signal<SesionAbierta[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);

  protected readonly guardando = signal(false);
  protected readonly enviandoEnlace = signal(false);
  protected readonly guardandoOfertas = signal(false);
  protected readonly cerrandoSesion = signal<number | null>(null);
  protected readonly cerrandoTodas = signal(false);

  protected readonly hoy = new Date().toISOString().slice(0, 10);
  protected readonly fecha = fecha;
  protected readonly fechaDe = fechaDe;
  protected readonly horaDe = horaDe;

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set(null);
    forkJoin({ perfil: this.cuenta.perfil(), sesiones: this.cuenta.sesiones() }).subscribe({
      next: ({ perfil, sesiones }) => {
        this.aplicarPerfil(perfil);
        this.sesiones.set(sesiones);
        this.cargando.set(false);
      },
      error: (e: unknown) => {
        this.error.set(
          mensajeProblema(
            e,
            'No se han podido cargar tus datos. Comprueba tu conexión e inténtalo de nuevo.',
          ),
        );
        this.cargando.set(false);
      },
    });
  }

  protected guardar(): void {
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      this.error.set('Revisa los campos marcados antes de guardar.');
      return;
    }
    const valores = this.formulario.getRawValue();
    this.guardando.set(true);
    this.error.set(null);
    this.aviso.set(null);
    this.cuenta
      .actualizarPerfil({
        nombre: valores.nombre,
        apellidos: valores.apellidos,
        telefono: valores.telefono,
        fechaNacimiento: valores.fechaNacimiento || null,
        nacionalidad: valores.nacionalidad,
        paisResidencia: valores.paisResidencia,
        codigoPostal: valores.codigoPostal,
        ciudad: valores.ciudad,
        aceptaBoletin: this.ofertas.value,
      })
      .subscribe({
        next: (perfil) => {
          this.aplicarPerfil(perfil);
          this.guardando.set(false);
          this.aviso.set('Tus datos se han guardado.');
        },
        error: (e: unknown) => {
          this.error.set(mensajeProblema(e, 'No se han podido guardar los cambios.'));
          this.guardando.set(false);
        },
      });
  }

  protected cambiarOfertas(): void {
    const activo = this.ofertas.value;
    this.guardandoOfertas.set(true);
    this.error.set(null);
    this.aviso.set(null);
    this.cuenta.actualizarPerfil({ aceptaBoletin: activo }).subscribe({
      next: (perfil) => {
        this.perfil.set(perfil);
        this.ofertas.setValue(perfil.aceptaBoletin);
        this.guardandoOfertas.set(false);
        this.aviso.set(
          perfil.aceptaBoletin
            ? 'Recibirás ofertas y novedades del hotel.'
            : 'Ya no recibirás ofertas ni novedades.',
        );
      },
      error: (e: unknown) => {
        this.ofertas.setValue(!activo);
        this.error.set(mensajeProblema(e, 'No se ha podido cambiar la preferencia de ofertas.'));
        this.guardandoOfertas.set(false);
      },
    });
  }

  protected pedirCambioContrasena(): void {
    this.enviandoEnlace.set(true);
    this.error.set(null);
    this.aviso.set(null);
    this.cuenta.pedirCambioContrasena().subscribe({
      next: () => {
        this.enviandoEnlace.set(false);
        this.aviso.set(
          'Te hemos enviado un correo con un enlace para elegir una contraseña nueva. Caduca en 15 minutos.',
        );
      },
      error: (e: unknown) => {
        this.error.set(
          mensajeProblema(e, 'No se ha podido enviar el enlace para cambiar la contraseña.'),
        );
        this.enviandoEnlace.set(false);
      },
    });
  }

  protected cerrarSesion(sesion: SesionAbierta): void {
    this.cerrandoSesion.set(sesion.id);
    this.error.set(null);
    this.aviso.set(null);
    this.cuenta.cerrarSesion(sesion.id).subscribe({
      next: () => {
        this.sesiones.update((lista) => lista.filter((s) => s.id !== sesion.id));
        this.cerrandoSesion.set(null);
        this.aviso.set('La sesión se ha cerrado.');
      },
      error: (e: unknown) => {
        this.error.set(mensajeProblema(e, 'No se ha podido cerrar la sesión.'));
        this.cerrandoSesion.set(null);
      },
    });
  }

  protected cerrarOtrasSesiones(): void {
    this.cerrandoTodas.set(true);
    this.error.set(null);
    this.aviso.set(null);
    this.cuenta.cerrarOtrasSesiones().subscribe({
      next: () => {
        this.cuenta.sesiones().subscribe({
          next: (sesiones) => {
            this.sesiones.set(sesiones);
            this.cerrandoTodas.set(false);
            this.aviso.set('Se han cerrado las demás sesiones.');
          },
          error: (e: unknown) => {
            this.error.set(mensajeProblema(e, 'No se han podido actualizar las sesiones.'));
            this.cerrandoTodas.set(false);
          },
        });
      },
      error: (e: unknown) => {
        this.error.set(mensajeProblema(e, 'No se han podido cerrar las demás sesiones.'));
        this.cerrandoTodas.set(false);
      },
    });
  }

  protected otrasSesiones(): SesionAbierta[] {
    return this.sesiones().filter((sesion) => !sesion.actual);
  }

  private aplicarPerfil(perfil: Perfil): void {
    this.perfil.set(perfil);
    this.formulario.reset({
      nombre: perfil.nombre,
      apellidos: perfil.apellidos,
      telefono: perfil.telefono ?? '',
      fechaNacimiento: perfil.fechaNacimiento ?? '',
      nacionalidad: perfil.nacionalidad ?? '',
      paisResidencia: perfil.paisResidencia ?? '',
      codigoPostal: perfil.codigoPostal ?? '',
      ciudad: perfil.ciudad ?? '',
    });
    this.ofertas.setValue(perfil.aceptaBoletin);
  }
}
