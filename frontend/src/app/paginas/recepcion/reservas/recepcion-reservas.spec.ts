import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { reservaRecepcion, reservaSala } from '../../../recepcion/datos-prueba';
import { RecepcionService } from '../../../recepcion/recepcion.service';
import { RecepcionReservas } from './recepcion-reservas';

const RESERVAS = [
  reservaRecepcion({ localizador: 'IMP-2612-TARDE1', inicio: '2027-07-10T15:00:00+02:00' }),
  reservaRecepcion({ localizador: 'IMP-2612-PRONTO', inicio: '2027-06-01T15:00:00+02:00' }),
  reservaRecepcion(reservaSala({ estado: 'CANCELADA' }), { importePendiente: 0 }),
];

function crearRecepcion() {
  return { buscarReservas: vi.fn(() => of(RESERVAS)) };
}

describe('RecepcionReservas', () => {
  function crear(recepcion = crearRecepcion(), buscar?: string) {
    TestBed.configureTestingModule({
      imports: [RecepcionReservas],
      providers: [provideRouter([]), { provide: RecepcionService, useValue: recepcion }],
    });
    const fixture = TestBed.createComponent(RecepcionReservas);
    if (buscar !== undefined) {
      fixture.componentRef.setInput('buscar', buscar);
    }
    fixture.detectChanges();
    return { fixture, html: fixture.nativeElement as HTMLElement, recepcion };
  }

  function elegir(html: HTMLElement, selector: string, valor: string): void {
    const campo = html.querySelector<HTMLInputElement | HTMLSelectElement>(selector)!;
    campo.value = valor;
    campo.dispatchEvent(new Event('change'));
  }

  it('lista las reservas ordenadas por entrada', () => {
    const { html, recepcion } = crear();

    expect(recepcion.buscarReservas).toHaveBeenCalledWith({
      estado: undefined,
      entrada: undefined,
      tipo: undefined,
    });
    const localizadores = [...html.querySelectorAll('td.localizador')].map((td) =>
      td.textContent?.trim(),
    );
    expect(localizadores).toEqual(['IMP-2612-PRONTO', 'IMP-2612-SALA01', 'IMP-2612-TARDE1']);
    expect(html.textContent).toContain('3 reservas');
    expect(html.textContent).toContain('Cancelada');
    expect(
      html.querySelector('a[aria-label="Ver la reserva IMP-2612-PRONTO"]')?.getAttribute('href'),
    ).toBe('/recepcion/reservas/IMP-2612-PRONTO');
  });

  it('busca con el texto que llega del panel del día', () => {
    const { html, recepcion } = crear(crearRecepcion(), 'IMP-2612-7KQ4ZP');

    expect(recepcion.buscarReservas).toHaveBeenCalledWith(
      expect.objectContaining({ localizador: 'IMP-2612-7KQ4ZP' }),
    );
    expect(html.querySelector<HTMLInputElement>('#texto')!.value).toBe('IMP-2612-7KQ4ZP');
  });

  it('filtra por texto, estado, entrada y tipo, y quita los filtros', () => {
    const { fixture, html, recepcion } = crear();

    const texto = html.querySelector<HTMLInputElement>('#texto')!;
    texto.value = '612 345';
    texto.dispatchEvent(new Event('input'));
    html.querySelector('form')!.dispatchEvent(new Event('submit'));
    expect(recepcion.buscarReservas).toHaveBeenLastCalledWith(
      expect.objectContaining({ telefono: '612 345' }),
    );

    elegir(html, '#estado', 'CONFIRMADA');
    elegir(html, '#entrada', '2027-07-10');
    elegir(html, '#tipo', 'SALA');
    expect(recepcion.buscarReservas).toHaveBeenLastCalledWith({
      telefono: '612 345',
      estado: 'CONFIRMADA',
      entrada: '2027-07-10',
      tipo: 'SALA',
    });

    fixture.detectChanges();
    html.querySelector<HTMLButtonElement>('button.enlace')!.click();
    fixture.detectChanges();
    expect(recepcion.buscarReservas).toHaveBeenLastCalledWith({
      estado: undefined,
      entrada: undefined,
      tipo: undefined,
    });
    expect(html.querySelector('button.enlace')).toBeNull();
  });

  it('avisa si no hay resultados', () => {
    const { html } = crear({ buscarReservas: vi.fn(() => of([])) });
    expect(html.textContent).toContain('No hay reservas que cumplan la búsqueda.');
  });

  it('avisa si falla la búsqueda', () => {
    const { html } = crear({ buscarReservas: vi.fn(() => throwError(() => new Error())) });
    expect(html.textContent).toContain('No se han podido cargar las reservas');
  });
});
