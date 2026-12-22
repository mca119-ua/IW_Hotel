import { Component, DOCUMENT, ElementRef, effect, inject, viewChild } from '@angular/core';
import { InactividadService } from '../inactividad.service';

/**
 * Aviso «¿Sigues ahí?» un minuto antes de cerrar la sesión por inactividad (RNF-06; mockup 2,
 * pantalla 10). Es un diálogo modal accesible: recibe el foco, lo mantiene dentro mientras está
 * abierto y Escape equivale a «Seguir conectado». Al cerrarlo devuelve el foco a donde estaba.
 */
@Component({
  selector: 'app-aviso-inactividad',
  templateUrl: './aviso-inactividad.html',
  styleUrl: './aviso-inactividad.scss',
  host: { '(document:keydown)': 'alPulsarTecla($event)' },
})
export class AvisoInactividad {
  protected readonly inactividad = inject(InactividadService);
  private readonly documento = inject(DOCUMENT);

  private readonly dialogo = viewChild<ElementRef<HTMLElement>>('dialogo');
  private readonly seguir = viewChild<ElementRef<HTMLButtonElement>>('seguir');
  private focoAnterior: HTMLElement | null = null;

  constructor() {
    effect(() => {
      const boton = this.seguir()?.nativeElement;
      if (boton) {
        this.focoAnterior = this.documento.activeElement as HTMLElement | null;
        boton.focus();
      }
    });
  }

  protected seguirConectado(): void {
    this.inactividad.seguirConectado();
    this.focoAnterior?.focus?.();
    this.focoAnterior = null;
  }

  protected cerrarSesion(): void {
    this.focoAnterior = null;
    this.inactividad.cerrarSesion();
  }

  protected alPulsarTecla(evento: KeyboardEvent): void {
    const dialogo = this.dialogo()?.nativeElement;
    if (!dialogo || !this.inactividad.avisoVisible()) {
      return;
    }
    if (evento.key === 'Escape') {
      evento.preventDefault();
      this.seguirConectado();
    } else if (evento.key === 'Tab') {
      this.atraparFoco(evento, dialogo);
    }
  }

  /** Tab y Mayús+Tab dan la vuelta dentro del diálogo. */
  private atraparFoco(evento: KeyboardEvent, dialogo: HTMLElement): void {
    const botones = [...dialogo.querySelectorAll<HTMLElement>('button')];
    const primero = botones[0];
    const ultimo = botones[botones.length - 1];
    const activo = this.documento.activeElement;
    if (evento.shiftKey && (activo === primero || !dialogo.contains(activo))) {
      evento.preventDefault();
      ultimo.focus();
    } else if (!evento.shiftKey && (activo === ultimo || !dialogo.contains(activo))) {
      evento.preventDefault();
      primero.focus();
    }
  }
}
