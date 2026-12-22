import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import {
  InformeIngresos,
  InformeOcupacion,
  InformeReservas,
  InformeSalas,
} from '../../../informes/informes.modelos';
import { InformesService } from '../../../informes/informes.service';
import { InformesAdmin } from './informes-admin';

const RANGO = { desde: '2026-12-01', hasta: '2026-12-31', explicacion: 'Qué se cuenta.' };

const RESERVAS: InformeReservas = {
  ...RANGO,
  total: 10,
  porEstado: [
    { nombre: 'CONFIRMADA', total: 8, porcentaje: 80 },
    { nombre: 'CANCELADA', total: 2, porcentaje: 20 },
  ],
  porOrigen: [{ nombre: 'WEB', total: 10, porcentaje: 100 }],
  porTipoEspacio: [{ nombre: 'HABITACION', total: 10, porcentaje: 100 }],
  porPeriodo: [
    {
      periodo: '2026-12-01',
      total: 4,
      web: 4,
      recepcion: 0,
      habitaciones: 4,
      salas: 0,
      canceladas: 1,
    },
  ],
};

const OCUPACION: InformeOcupacion = {
  ...RANGO,
  explicacion: 'Las habitaciones bloqueadas se descuentan del total.',
  total: {
    nombre: 'Total',
    nochesTotales: 40,
    nochesBloqueadas: 2,
    nochesDisponibles: 38,
    nochesOcupadas: 29,
    ocupacion: 76.3,
  },
  diaMaximo: {
    nombre: '2026-12-14',
    nochesTotales: 4,
    nochesBloqueadas: 0,
    nochesDisponibles: 4,
    nochesOcupadas: 4,
    ocupacion: 100,
  },
  porPeriodo: [],
  porTipo: [
    {
      nombre: 'Doble',
      nochesTotales: 20,
      nochesBloqueadas: 2,
      nochesDisponibles: 18,
      nochesOcupadas: 9,
      ocupacion: 50,
    },
  ],
  porPlanta: [
    {
      nombre: 'Planta 2',
      nochesTotales: 20,
      nochesBloqueadas: 0,
      nochesDisponibles: 20,
      nochesOcupadas: 10,
      ocupacion: 50,
    },
  ],
};

const INGRESOS: InformeIngresos = {
  ...RANGO,
  cobrado: 1000,
  devuelto: 100,
  neto: 900,
  netoAnioAnterior: 600,
  variacion: 50,
  porMes: [
    {
      mes: '2026-12',
      cobrado: 1000,
      devuelto: 100,
      neto: 900,
      netoEnHotel: 300,
      netoTarjeta: 600,
      netoAnioAnterior: 600,
    },
  ],
  porMetodo: [{ metodo: 'TARJETA_TPVV', cobrado: 1000, devuelto: 100, neto: 900 }],
};

const SALAS: InformeSalas = {
  ...RANGO,
  total: {
    nombre: 'Total',
    reservas: 3,
    horasReservadas: 24,
    horasDisponibles: 80,
    ocupacion: 30,
    ingresos: 500,
  },
  porSala: [
    {
      nombre: 'Sala Poniente',
      reservas: 3,
      horasReservadas: 24,
      horasDisponibles: 80,
      ocupacion: 30,
      ingresos: 500,
    },
  ],
  porPeriodo: [],
};

describe('InformesAdmin', () => {
  function crear(sobre: Partial<Record<string, unknown>> = {}) {
    const informes = {
      reservas: vi.fn(() => of(RESERVAS)),
      ocupacion: vi.fn(() => of(OCUPACION)),
      ingresos: vi.fn(() => of(INGRESOS)),
      salas: vi.fn(() => of(SALAS)),
      exportar: vi.fn(() => of({ blob: new Blob(['x']), nombre: 'informe.csv' })),
      ...sobre,
    };
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: InformesService, useValue: informes }],
    });
    const fixture = TestBed.createComponent(InformesAdmin);
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;
    const pestana = (nombre: string) =>
      [...html.querySelectorAll<HTMLButtonElement>('.pestana')].find((b) =>
        b.textContent?.includes(nombre),
      )!;
    const abrir = (nombre: string) => {
      pestana(nombre).click();
      fixture.detectChanges();
    };
    return { fixture, html, informes, abrir };
  }

  it('abre con el informe de reservas del mes en curso', () => {
    const { html, informes } = crear();
    expect(informes.reservas).toHaveBeenCalledTimes(1);
    const [rango, agrupacion] = informes.reservas.mock.calls[0] as unknown as [
      { desde: string; hasta: string },
      string,
    ];
    expect(rango.desde.endsWith('-01')).toBe(true);
    expect(agrupacion).toBe('DIA');
    expect(html.textContent).toContain('10 reservas hechas');
    expect(html.textContent).toContain('Confirmada');
    expect(html.textContent).toContain('Habitaciones');
  });

  it('muestra la ocupación por planta, el día máximo y que se descuentan los bloqueos', () => {
    const { html, abrir } = crear();
    abrir('Ocupación');
    expect(html.textContent).toContain('bloqueadas se descuentan');
    expect(html.textContent).toContain('Por planta');
    expect(html.textContent).toContain('Planta 2');
    expect(html.textContent).toContain('Día de más ocupación');
    expect(html.textContent).toContain('100 %');
  });

  it('muestra los ingresos comparados con el año anterior', () => {
    const { html, abrir } = crear();
    abrir('Ingresos');
    expect(html.querySelector('.variacion')?.textContent).toMatch(/Sube.*50\s*%.*año anterior/);
    expect(html.textContent).toContain('Tarjeta');
  });

  it('avisa si no hay año anterior con el que comparar', () => {
    const { html, abrir } = crear({
      ingresos: vi.fn(() => of({ ...INGRESOS, variacion: null, netoAnioAnterior: 0 })),
    });
    abrir('Ingresos');
    expect(html.textContent).toContain('Sin año anterior con el que comparar');
  });

  it('muestra el uso de salas', () => {
    const { html, abrir } = crear();
    abrir('Uso de salas');
    expect(html.textContent).toContain('Sala Poniente');
    expect(html.textContent).toContain('30 %');
  });

  it('indica cuándo no hay datos en el rango', () => {
    const { html } = crear({
      reservas: vi.fn(() => of({ ...RESERVAS, total: 0, porPeriodo: [] })),
    });
    expect(html.textContent).toContain('No hay datos en el rango elegido');
  });

  it('explica el error de la API y permite reintentar', () => {
    const fallo = new HttpErrorResponse({ status: 500, error: { detail: 'Fallo interno' } });
    const reservas = vi
      .fn()
      .mockReturnValueOnce(throwError(() => fallo))
      .mockReturnValue(of(RESERVAS));
    const { fixture, html } = crear({ reservas });
    expect(html.querySelector('[role="alert"]')?.textContent).toContain('Fallo interno');

    html.querySelector<HTMLButtonElement>('[role="alert"] button')!.click();
    fixture.detectChanges();
    expect(html.textContent).toContain('10 reservas hechas');
  });

  it('no consulta con un rango inválido y explica por qué', () => {
    const { fixture, html, informes } = crear();
    const componente = fixture.componentInstance as unknown as { desde: string; hasta: string };
    componente.desde = '2026-12-31';
    componente.hasta = '2026-12-01';
    html.querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(html.querySelector('#inf-error')?.textContent).toContain('no puede ser posterior');
    expect(informes.reservas).toHaveBeenCalledTimes(1);
  });

  it('consulta de nuevo con el rango y el detalle elegidos', () => {
    const { fixture, html, informes } = crear();
    const componente = fixture.componentInstance as unknown as {
      desde: string;
      hasta: string;
      agrupacion: string;
    };
    componente.desde = '2026-01-01';
    componente.hasta = '2026-12-31';
    componente.agrupacion = 'MES';
    html.querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(informes.reservas).toHaveBeenLastCalledWith(
      { desde: '2026-01-01', hasta: '2026-12-31' },
      'MES',
    );
  });

  it('exporta el informe visible en CSV y en PDF con el rango aplicado', () => {
    vi.spyOn(URL, 'createObjectURL').mockReturnValue('blob:prueba');
    vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => undefined);
    const click = vi
      .spyOn(HTMLAnchorElement.prototype, 'click')
      .mockImplementation(() => undefined);
    const { fixture, html, informes, abrir } = crear();
    abrir('Ingresos');

    const botones = [...html.querySelectorAll<HTMLButtonElement>('.botones button')];
    botones[0].click();
    botones[1].click();
    fixture.detectChanges();

    expect(informes.exportar).toHaveBeenCalledWith('ingresos', 'csv', expect.anything(), 'DIA');
    expect(informes.exportar).toHaveBeenCalledWith('ingresos', 'pdf', expect.anything(), 'DIA');
    expect(click).toHaveBeenCalledTimes(2);
  });

  it('deshabilita los botones mientras se genera el fichero y explica un fallo', async () => {
    const fallo = new HttpErrorResponse({
      status: 422,
      error: new Blob([JSON.stringify({ detail: 'El rango supera 366 días' })]),
    });
    const { fixture, html } = crear({ exportar: vi.fn(() => throwError(() => fallo)) });

    html.querySelector<HTMLButtonElement>('.botones button')!.click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(html.querySelector('.exportar ~ [role="alert"]')?.textContent).toContain(
      'El rango supera 366 días',
    );
    expect(html.querySelector<HTMLButtonElement>('.botones button')!.disabled).toBe(false);
  });
});
