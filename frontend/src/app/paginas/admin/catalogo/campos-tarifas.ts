import { Component, input, model } from '@angular/core';
import { NIVELES_TARIFA, TarifasFormulario } from '../../../catalogo/formato-admin';

/**
 * Los tres precios (baja, media, alta) de un tipo de habitación o una sala. Es un componente
 * propio y no usa ngModel para poder ponerlo dentro de cualquier formulario.
 */
@Component({
  selector: 'app-campos-tarifas',
  template: `
    <fieldset>
      <legend>{{ leyenda() }}</legend>
      <div class="rejilla-tarifas">
        @for (n of niveles; track n) {
          <div class="campo">
            <label [for]="prefijo() + '-' + n">Temporada {{ n }} (€ / {{ unidad() }})</label>
            <input
              [id]="prefijo() + '-' + n"
              type="number"
              min="0"
              step="0.01"
              [value]="valor()[n] ?? ''"
              (input)="cambiar(n, $any($event.target).value)"
              [attr.aria-invalid]="errores()['tarifas.' + n] ? 'true' : null"
              [attr.aria-describedby]="
                errores()['tarifas.' + n] ? prefijo() + '-' + n + '-error' : null
              "
            />
            @if (errores()['tarifas.' + n]; as t) {
              <p [id]="prefijo() + '-' + n + '-error'" class="mensaje-campo">{{ t }}</p>
            }
          </div>
        }
      </div>
    </fieldset>
  `,
  styles: `
    :host {
      display: block;
    }
    fieldset {
      margin: 0;
      padding: 0;
      border: 0;
    }
    legend {
      padding: 0;
      margin-bottom: 0.4rem;
      color: var(--color-gris);
      font-size: 0.78rem;
      font-weight: 600;
      letter-spacing: 0.03em;
      text-transform: uppercase;
    }
    .rejilla-tarifas {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(11rem, 1fr));
      gap: 0.75rem 1rem;
    }
    .campo {
      display: flex;
      flex-direction: column;
      gap: 0.3rem;
    }
    label {
      color: var(--color-gris);
      font-size: 0.78rem;
      font-weight: 600;
    }
    input {
      width: 100%;
      padding: 0.5rem 0.6rem;
      border: 1px solid #a9b0bc;
      border-radius: 6px;
      font: inherit;
    }
    input[aria-invalid='true'] {
      border-color: var(--color-error);
    }
    .mensaje-campo {
      margin: 0;
      color: var(--color-error);
      font-size: 0.85rem;
    }
  `,
})
export class CamposTarifas {
  readonly valor = model.required<TarifasFormulario>();
  readonly errores = input<Record<string, string>>({});
  readonly prefijo = input('tarifa');
  readonly unidad = input('noche');
  readonly leyenda = input('Tarifas por temporada (IVA incluido)');
  protected readonly niveles = NIVELES_TARIFA;

  protected cambiar(nivel: (typeof NIVELES_TARIFA)[number], texto: string): void {
    this.valor.update((v) => ({ ...v, [nivel]: texto === '' ? null : Number(texto) }));
  }
}
