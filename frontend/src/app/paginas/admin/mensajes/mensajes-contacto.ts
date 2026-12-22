import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { EstadoCarga } from '../../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../../catalogo/componentes/estado-error/estado-error';
import { ContactoService, MensajeContacto } from '../../contacto/contacto.service';

const ENVIADO = new Intl.DateTimeFormat('es-ES', {
  dateStyle: 'medium',
  timeStyle: 'short',
  timeZone: 'Europe/Madrid',
});

/** Mensajes del formulario de contacto, del más reciente al más antiguo (RF-30). */
@Component({
  selector: 'app-mensajes-contacto',
  imports: [RouterLink, EstadoCarga, EstadoError],
  templateUrl: './mensajes-contacto.html',
  styleUrl: './mensajes-contacto.scss',
})
export class MensajesContacto implements OnInit {
  private readonly contacto = inject(ContactoService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly mensajes = signal<MensajeContacto[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set(false);
    this.contacto
      .listar()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (mensajes) => {
          this.mensajes.set(mensajes);
          this.cargando.set(false);
        },
        error: () => {
          this.error.set(true);
          this.cargando.set(false);
        },
      });
  }

  /** Fecha y hora del hotel. */
  protected enviado(iso: string): string {
    return ENVIADO.format(new Date(iso));
  }

  protected responder(mensaje: MensajeContacto): string {
    const asunto = encodeURIComponent('Tu mensaje al Hotel Imperial');
    return `mailto:${encodeURIComponent(mensaje.email)}?subject=${asunto}`;
  }
}
