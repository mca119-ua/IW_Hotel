import { Component, signal } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

@Component({
  imports: [RouterLink, RouterLinkActive],
  selector: 'app-cabecera',
  styleUrl: './cabecera.scss',
  templateUrl: './cabecera.html',
})
export class Cabecera {
  protected readonly secciones = [
    { ruta: '/habitaciones', texto: 'Habitaciones' },
    { ruta: '/salas', texto: 'Salas' },
    { ruta: '/instalaciones', texto: 'Instalaciones' },
    { ruta: '/contacto', texto: 'Contacto' },
  ];

  /** Menú desplegado (solo se usa en pantallas estrechas). */
  protected readonly menuAbierto = signal(false);

  protected alternarMenu(): void {
    this.menuAbierto.update((abierto) => !abierto);
  }

  protected cerrarMenu(): void {
    this.menuAbierto.set(false);
  }
}
