import { Component, ElementRef, HostListener, computed, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../../seguridad/auth.service';

@Component({
  imports: [RouterLink, RouterLinkActive],
  selector: 'app-cabecera',
  styleUrl: './cabecera.scss',
  templateUrl: './cabecera.html',
})
export class Cabecera {
  private readonly router = inject(Router);
  private readonly elemento = inject<ElementRef<HTMLElement>>(ElementRef);
  protected readonly auth = inject(AuthService);

  protected readonly secciones = [
    { ruta: '/habitaciones', texto: 'Habitaciones' },
    { ruta: '/salas', texto: 'Salas' },
    { ruta: '/instalaciones', texto: 'Instalaciones' },
    { ruta: '/contacto', texto: 'Contacto' },
  ];

  /** Menú desplegado (solo se usa en pantallas estrechas). */
  protected readonly menuAbierto = signal(false);
  /** Menú de la cuenta (nombre del usuario) desplegado. */
  protected readonly cuentaAbierta = signal(false);

  protected readonly inicial = computed(
    () => this.auth.usuario()?.nombre.charAt(0).toUpperCase() ?? '',
  );

  /** Zonas privadas a las que puede entrar el usuario según su rol (RNF-02), de la más alta a la suya. */
  protected readonly zonas = computed(() => {
    if (!this.auth.usuario()) {
      return [];
    }
    return [
      ...(this.auth.tieneRol('WEBMASTER') ? [{ ruta: '/admin', texto: 'Administración' }] : []),
      ...(this.auth.tieneRol('RECEPCION') ? [{ ruta: '/recepcion', texto: 'Recepción' }] : []),
      { ruta: '/mi-cuenta', texto: 'Mi cuenta' },
    ];
  });

  protected alternarMenu(): void {
    this.menuAbierto.update((abierto) => !abierto);
  }

  protected cerrarMenu(): void {
    this.menuAbierto.set(false);
    this.cuentaAbierta.set(false);
  }

  protected alternarCuenta(): void {
    this.cuentaAbierta.update((abierta) => !abierta);
  }

  protected cerrarSesion(): void {
    this.cerrarMenu();
    this.auth.cerrarSesion().subscribe(() => {
      void this.router.navigate(['/iniciar-sesion'], { queryParams: { motivo: 'cierre' } });
    });
  }

  @HostListener('document:keydown.escape')
  protected alPulsarEscape(): void {
    this.cuentaAbierta.set(false);
  }

  @HostListener('document:click', ['$event'])
  protected alHacerClic(evento: MouseEvent): void {
    const caja = this.elemento.nativeElement.querySelector('.cuenta-usuario');
    if (caja && !caja.contains(evento.target as Node)) {
      this.cuentaAbierta.set(false);
    }
  }
}
