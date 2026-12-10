import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { euros, hoyISO, sumarDias } from '../../../catalogo/formato';
import { LUCIA, MARIA, reservaRecepcion } from '../../../recepcion/datos-prueba';
import { ClienteAlojado, ClienteRecepcion } from '../../../recepcion/recepcion.modelos';
import { RecepcionService } from '../../../recepcion/recepcion.service';
import { RecepcionClientes } from './recepcion-clientes';

const HOY = hoyISO();

const ALOJADOS: ClienteAlojado[] = [
  {
    cliente: LUCIA,
    reservasActivas: [
      reservaRecepcion({
        inicio: `${HOY}T15:00:00+01:00`,
        fin: `${sumarDias(HOY, 3)}T12:00:00+01:00`,
      }),
    ],
    importePendienteTotal: 576,
  },
  {
    cliente: MARIA,
    reservasActivas: [
      reservaRecepcion(
        {
          localizador: 'IMP-2612-SALE00',
          inicio: `${sumarDias(HOY, -2)}T15:00:00+01:00`,
          fin: `${HOY}T12:00:00+01:00`,
        },
        { cliente: MARIA, importePendiente: 0 },
      ),
    ],
    importePendienteTotal: 0,
  },
];

const DIRECTORIO: ClienteRecepcion[] = [
  {
    ...LUCIA,
    nacionalidad: 'Española',
    ciudad: 'Elda',
    paisResidencia: 'España',
    emailConfirmado: true,
    totalReservas: 3,
    importePendiente: 576,
  },
];

function crearRecepcion() {
  return {
    clientesAlojados: vi.fn(() => of(ALOJADOS)),
    clientes: vi.fn(() => of(DIRECTORIO)),
    pagosPendientes: vi.fn(() => of([reservaRecepcion()])),
    registrarCobro: vi.fn(() =>
      of({ importe: 576, localizador: 'IMP-2612-7KQ4ZP', importePendiente: 0 }),
    ),
  };
}

describe('RecepcionClientes', () => {
  function crear(recepcion = crearRecepcion()) {
    TestBed.configureTestingModule({
      imports: [RecepcionClientes],
      providers: [provideRouter([]), { provide: RecepcionService, useValue: recepcion }],
    });
    const fixture = TestBed.createComponent(RecepcionClientes);
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;
    const pestana = (n: number) => {
      html.querySelectorAll<HTMLButtonElement>('[role="tab"]')[n].click();
      fixture.detectChanges();
    };
    const pulsar = (texto: string) => {
      [...html.querySelectorAll('button')].find((b) => b.textContent?.trim() === texto)!.click();
      fixture.detectChanges();
    };
    return { fixture, html, recepcion, pestana, pulsar };
  }

  function texto(html: HTMLElement): string {
    return (html.textContent ?? '').replace(/[ \n\t]+/g, ' ');
  }

  it('muestra quién está alojado hoy y si llega o se va', () => {
    const { html, recepcion } = crear();

    expect(recepcion.clientesAlojados).toHaveBeenCalled();
    expect(texto(html)).toContain('Lucía Martínez Soler');
    expect(texto(html)).toContain('Llega hoy');
    expect(texto(html)).toContain('María Gil');
    expect(texto(html)).toContain('Sale hoy');
  });

  it('busca en el directorio de clientes', () => {
    const { fixture, html, recepcion, pestana } = crear();

    pestana(1);
    expect(recepcion.clientes).toHaveBeenCalledWith(undefined);
    expect(texto(html)).toContain('Elda');

    const campo = html.querySelector<HTMLInputElement>('#buscar-cliente')!;
    campo.value = ' lucia ';
    campo.dispatchEvent(new Event('input'));
    html.querySelector('form.buscar')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
    expect(recepcion.clientes).toHaveBeenLastCalledWith('lucia');
  });

  it('cobra en el hotel lo pendiente tras confirmarlo', () => {
    const { html, recepcion, pestana, pulsar } = crear();

    pestana(2);
    expect(texto(html)).toContain('IMP-2612-7KQ4ZP');
    pulsar('Registrar cobro');
    expect(texto(html)).toContain(`¿Cobrar ${euros(576)}?`);

    pulsar('Confirmar');
    expect(recepcion.registrarCobro).toHaveBeenCalledWith('IMP-2612-7KQ4ZP');
    expect(html.querySelector('.exito')?.textContent).toContain('IMP-2612-7KQ4ZP');
    expect(recepcion.pagosPendientes).toHaveBeenCalledTimes(2);
  });

  it('explica el error del cobro sin cerrar la confirmación', () => {
    const recepcion = crearRecepcion();
    recepcion.registrarCobro.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: { status: 409, detail: 'La reserva ya está pagada.' },
          }),
      ),
    );
    const { html, pestana, pulsar } = crear(recepcion);

    pestana(2);
    pulsar('Registrar cobro');
    pulsar('Confirmar');
    expect(html.querySelector('[role="alert"]')?.textContent).toContain(
      'La reserva ya está pagada.',
    );
    expect(texto(html)).toContain('¿Cobrar');
  });

  it('avisa si no se pueden cargar los clientes', () => {
    const recepcion = crearRecepcion();
    recepcion.clientesAlojados.mockReturnValue(throwError(() => new Error()));
    const { html } = crear(recepcion);
    expect(html.textContent).toContain('No se han podido cargar los clientes');
  });
});
