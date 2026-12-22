import {
  Component,
  ElementRef,
  afterNextRender,
  computed,
  inject,
  input,
  viewChild,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { euros, fecha, rangoFechas } from '../../../catalogo/formato';
import { AuthService } from '../../../seguridad/auth.service';
import { fechaDe, horaDe, pagoReservaTexto } from '../../formato-reserva';
import { Reserva } from '../../reservas.modelos';

/** Último paso de la reserva: localizador, resumen y plazo de cancelación (RF-22, RF-24). */
@Component({
  selector: 'app-reserva-confirmada',
  imports: [RouterLink],
  templateUrl: './reserva-confirmada.html',
  styleUrl: './reserva-confirmada.scss',
})
export class ReservaConfirmada {
  readonly reserva = input.required<Reserva>();

  protected readonly usuario = inject(AuthService).usuario;
  protected readonly pago = computed(() => {
    const pago = this.reserva().pago;
    return pago.metodo === 'EN_HOTEL' && pago.estado === 'PENDIENTE'
      ? 'En el hotel · pendiente al llegar'
      : pagoReservaTexto(pago);
  });

  protected readonly euros = euros;
  protected readonly fecha = fecha;
  protected readonly rangoFechas = rangoFechas;
  protected readonly fechaDe = fechaDe;
  protected readonly horaDe = horaDe;

  private readonly titulo = viewChild.required<ElementRef<HTMLElement>>('titulo');

  constructor() {
    // El botón que se acaba de pulsar desaparece: el foco pasa al resultado
    afterNextRender(() => this.titulo().nativeElement.focus());
  }
}
