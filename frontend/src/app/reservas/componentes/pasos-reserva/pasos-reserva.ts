import { Component, input } from '@angular/core';

/** Pasos del flujo de reserva: buscar, identificarse, confirmar y pagar, y listo. */
@Component({
  selector: 'app-pasos-reserva',
  templateUrl: './pasos-reserva.html',
  styleUrl: './pasos-reserva.scss',
})
export class PasosReserva {
  readonly paso = input.required<number>();
}
