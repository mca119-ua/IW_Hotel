import { TestBed } from '@angular/core/testing';
import { hoyISO, sumarDias } from '../../formato';
import { BuscadorDisponibilidad } from './buscador-disponibilidad';
import { BusquedaDisponibilidad, parametrosDeBusqueda } from './buscador-disponibilidad.modelos';

describe('BuscadorDisponibilidad', () => {
  async function crear(soloHabitaciones = false) {
    await TestBed.configureTestingModule({ imports: [BuscadorDisponibilidad] }).compileComponents();
    const fixture = TestBed.createComponent(BuscadorDisponibilidad);
    fixture.componentRef.setInput('soloHabitaciones', soloHabitaciones);
    fixture.detectChanges();
    const emitidas: BusquedaDisponibilidad[] = [];
    fixture.componentInstance.buscar.subscribe((busqueda) => emitidas.push(busqueda));
    const el = fixture.nativeElement as HTMLElement;
    return { fixture, el, emitidas, formulario: el.querySelector('form')! };
  }

  function escribir(el: HTMLElement, selector: string, valor: string): void {
    const campo = el.querySelector<HTMLInputElement>(selector)!;
    campo.value = valor;
    campo.dispatchEvent(new Event('input'));
  }

  it('emite la estancia por defecto: hoy, tres noches y dos huéspedes', async () => {
    const { formulario, emitidas } = await crear();

    formulario.dispatchEvent(new Event('submit'));

    expect(emitidas).toEqual([
      {
        modo: 'habitacion',
        entrada: hoyISO(),
        salida: sumarDias(hoyISO(), 3),
        huespedes: 2,
      },
    ]);
  });

  it('sin pestañas cuando solo busca habitaciones', async () => {
    const { el, emitidas, formulario } = await crear(true);

    expect(el.querySelector('[role="tablist"]')).toBeNull();
    expect(el.querySelector('#entrada')).not.toBeNull();

    formulario.dispatchEvent(new Event('submit'));
    expect(emitidas[0].modo).toBe('habitacion');
  });

  it('no permite una entrada anterior a hoy y explica el error', async () => {
    const { fixture, el, emitidas, formulario } = await crear();

    escribir(el, '#entrada', sumarDias(hoyISO(), -1));
    formulario.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(el.textContent).toContain('a partir de hoy');
    expect(emitidas).toHaveLength(0);
  });

  it('exige que la salida sea posterior a la entrada', async () => {
    const { fixture, el, emitidas, formulario } = await crear();

    escribir(el, '#salida', hoyISO());
    formulario.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(el.textContent).toContain('posterior a la entrada');
    expect(emitidas).toHaveLength(0);
  });

  it('busca salas por franja horaria', async () => {
    const { fixture, el, emitidas, formulario } = await crear();
    const pestanaSala = el.querySelectorAll<HTMLButtonElement>('button[role="tab"]')[1];

    pestanaSala.click();
    fixture.detectChanges();
    formulario.dispatchEvent(new Event('submit'));

    expect(emitidas).toEqual([
      {
        modo: 'sala',
        fecha: hoyISO(),
        horaInicio: '09:00',
        horaFin: '18:00',
        diaCompleto: false,
        asistentes: 20,
      },
    ]);
  });

  it('valida que la hora de fin sea posterior a la de inicio', async () => {
    const { fixture, el, emitidas, formulario } = await crear();
    el.querySelectorAll<HTMLButtonElement>('button[role="tab"]')[1].click();
    fixture.detectChanges();

    escribir(el, '#horaFin', '08:00');
    formulario.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(el.textContent).toContain('hora de fin');
    expect(emitidas).toHaveLength(0);
  });

  it('permite reservar la sala por día completo', async () => {
    const { fixture, el, emitidas, formulario } = await crear();
    el.querySelectorAll<HTMLButtonElement>('button[role="tab"]')[1].click();
    fixture.detectChanges();

    el.querySelector<HTMLInputElement>('#diaCompleto')!.click();
    fixture.detectChanges();
    expect(el.querySelector('#horaInicio')).toBeNull();

    formulario.dispatchEvent(new Event('submit'));

    expect(emitidas).toEqual([
      {
        modo: 'sala',
        fecha: hoyISO(),
        horaInicio: null,
        horaFin: null,
        diaCompleto: true,
        asistentes: 20,
      },
    ]);
  });
});

describe('parametrosDeBusqueda', () => {
  it('lleva la estancia a la URL de resultados', () => {
    expect(
      parametrosDeBusqueda({
        modo: 'habitacion',
        entrada: '2027-06-28',
        salida: '2027-07-02',
        huespedes: 2,
      }),
    ).toEqual({
      tipo: 'habitacion',
      entrada: '2027-06-28',
      salida: '2027-07-02',
      huespedes: '2',
    });
  });

  it('lleva la franja horaria o el día completo de la sala', () => {
    expect(
      parametrosDeBusqueda({
        modo: 'sala',
        fecha: '2027-03-10',
        horaInicio: '09:00',
        horaFin: '18:00',
        diaCompleto: false,
        asistentes: 30,
      }),
    ).toEqual({
      tipo: 'sala',
      fecha: '2027-03-10',
      asistentes: '30',
      horaInicio: '09:00',
      horaFin: '18:00',
    });

    expect(
      parametrosDeBusqueda({
        modo: 'sala',
        fecha: '2027-03-10',
        horaInicio: null,
        horaFin: null,
        diaCompleto: true,
        asistentes: 30,
      }),
    ).toEqual({
      tipo: 'sala',
      fecha: '2027-03-10',
      asistentes: '30',
      diaCompleto: 'true',
    });
  });
});
