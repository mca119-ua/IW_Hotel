import { Component, OnInit, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { EstadoCarga } from '../../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../../catalogo/componentes/estado-error/estado-error';
import { Perfil } from '../../../cuenta/cuenta.modelos';
import { CuentaService } from '../../../cuenta/cuenta.service';
import { descargar, fechaDe, mensajeProblema } from '../../../reservas/formato-reserva';
import { Reserva } from '../../../reservas/reservas.modelos';
import { ReservasService } from '../../../reservas/reservas.service';
import { AuthService } from '../../../seguridad/auth.service';

/**
 * Privacidad (CU-19; RF-33, RF-34): descarga de los datos personales y
 * eliminación de la cuenta, bloqueada mientras haya reservas pendientes.
 */
@Component({
  imports: [RouterLink, EstadoCarga, EstadoError],
  selector: 'app-mi-privacidad',
  styleUrl: './mi-privacidad.scss',
  templateUrl: './mi-privacidad.html',
})
export class MiPrivacidad implements OnInit {
  private readonly cuenta = inject(CuentaService);
  private readonly reservas = inject(ReservasService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly perfil = signal<Perfil | null>(null);
  protected readonly futuras = signal<Reserva[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);

  protected readonly descargando = signal(false);
  protected readonly confirmando = signal(false);
  protected readonly eliminando = signal(false);
  protected readonly confirmacion = signal('');

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set(null);
    forkJoin({ perfil: this.cuenta.perfil(), reservas: this.reservas.misReservas() }).subscribe({
      next: ({ perfil, reservas }) => {
        this.perfil.set(perfil);
        this.futuras.set(reservas.futuras);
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

  protected descargarDatos(): void {
    this.descargando.set(true);
    this.error.set(null);
    this.aviso.set(null);
    this.cuenta.descargarDatos().subscribe({
      next: (blob) => {
        descargar(blob, 'mis-datos-hotel-imperial.json');
        this.descargando.set(false);
        this.aviso.set('Se ha descargado una copia de tus datos.');
      },
      error: () => {
        this.error.set('No se han podido descargar tus datos. Inténtalo de nuevo.');
        this.descargando.set(false);
      },
    });
  }

  protected abrirConfirmacion(): void {
    if (this.futuras().length > 0) {
      return;
    }
    this.error.set(null);
    this.aviso.set(null);
    this.confirmacion.set('');
    this.confirmando.set(true);
  }

  protected cerrarConfirmacion(): void {
    this.confirmando.set(false);
    this.confirmacion.set('');
  }

  protected actualizarConfirmacion(evento: Event): void {
    this.confirmacion.set((evento.target as HTMLInputElement).value);
  }

  protected puedeEliminar(): boolean {
    return (
      this.futuras().length === 0 &&
      !this.eliminando() &&
      this.confirmacion().trim().toUpperCase() === 'ELIMINAR'
    );
  }

  protected eliminarCuenta(): void {
    if (!this.puedeEliminar()) {
      return;
    }
    this.eliminando.set(true);
    this.error.set(null);
    this.cuenta.eliminarCuenta().subscribe({
      next: () => {
        this.auth.olvidarSesion();
        void this.router.navigate(['/']);
      },
      error: (e: unknown) => {
        this.error.set(
          mensajeProblema(
            e,
            'No se ha podido eliminar la cuenta. Si tienes reservas pendientes, cancélalas primero.',
          ),
        );
        this.eliminando.set(false);
      },
    });
  }

  protected fechaReserva(reserva: Reserva): string {
    return fechaDe(reserva.inicio);
  }
}
