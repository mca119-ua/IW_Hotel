import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { convertToParamMap, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of, throwError } from 'rxjs';
import {
  BusquedaHabitaciones,
  BusquedaSalas,
  DisponibilidadHabitaciones,
  DisponibilidadSalas,
  OpcionHabitacion,
  OpcionSala,
  Sala,
} from '../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../catalogo/catalogo.service';
import { hoyISO, nochesEntre, sumarDias } from '../../catalogo/formato';
import { Disponibilidad } from './disponibilidad';
import { leerBusqueda } from './disponibilidad.modelos';

const ENTRADA = sumarDias(hoyISO(), 30);
const SALIDA = sumarDias(hoyISO(), 34);
const FECHA_SALA = sumarDias(hoyISO(), 30);

const TIPO_BARATO = {
  id: 1,
  nombre: 'Doble vista jardín',
  descripcion: 'Habitación doble tranquila con vistas al jardín.',
  tarifas: { baja: 75, media: 95, alta: 125 },
};

const TIPO_CARO = {
  id: 4,
  nombre: 'Suite vista mar',
  descripcion: 'Suite con zona de estar y vistas al mar.',
  tarifas: { baja: 190, media: 240, alta: 310 },
};

function opcion(
  tipo: typeof TIPO_BARATO,
  vistas: string,
  precioTotal: number,
  precioMedioNoche: number,
): OpcionHabitacion {
  return {
    tipo,
    plazas: 2,
    vistas,
    superficieM2: 24,
    habitacionesDisponibles: 6,
    precioTotal,
    precioMedioNoche,
    desglose: [
      { fecha: ENTRADA, temporada: 'MEDIA', precio: precioMedioNoche },
      { fecha: sumarDias(ENTRADA, 1), temporada: 'MEDIA', precio: precioMedioNoche },
    ],
    foto: '/img/sin-foto.svg',
  };
}

function datosHabitaciones(busqueda: BusquedaHabitaciones): DisponibilidadHabitaciones {
  return {
    entrada: busqueda.entrada,
    salida: busqueda.salida,
    noches: nochesEntre(busqueda.entrada, busqueda.salida),
    huespedes: busqueda.huespedes ?? 1,
    resultados: [opcion(TIPO_BARATO, 'Jardín', 380, 95), opcion(TIPO_CARO, 'Mar', 960, 240)],
  };
}

const SALA: Sala = {
  id: 43,
  nombre: 'Sala Poniente',
  aforo: 60,
  descripcion: 'Sala luminosa para reuniones y formación.',
  superficieM2: 90,
  activa: true,
  equipamiento: ['Pizarra', 'Proyector'],
  servicios: [],
  tarifas: { baja: 40, media: 40, alta: 40 },
  fotos: [
    {
      id: 42,
      url: '/img/sin-foto.svg',
      tipo: null,
      tamanoBytes: null,
      orden: 0,
      principal: true,
    },
  ],
};

const OPCION_SALA: OpcionSala = {
  sala: SALA,
  temporada: 'BAJA',
  precioHora: 40,
  precioTotal: 160,
};

function datosSalas(busqueda: BusquedaSalas): DisponibilidadSalas {
  return {
    fecha: busqueda.fecha,
    horaInicio: busqueda.horaInicio ?? null,
    horaFin: busqueda.horaFin ?? null,
    diaCompleto: busqueda.diaCompleto ?? false,
    horasFacturadas: 4,
    asistentes: busqueda.asistentes ?? 1,
    resultados: [OPCION_SALA],
  };
}

function crearCatalogo(extra: Record<string, unknown> = {}) {
  return {
    disponibilidadHabitaciones: vi.fn((busqueda: BusquedaHabitaciones) =>
      of(datosHabitaciones(busqueda)),
    ),
    disponibilidadSalas: vi.fn((busqueda: BusquedaSalas) => of(datosSalas(busqueda))),
    habitaciones: vi.fn(() =>
      of([
        { id: 1, vistas: 'Jardín', planta: 1 },
        { id: 2, vistas: 'Mar', planta: 2 },
        { id: 3, vistas: 'Mar', planta: 3 },
      ]),
    ),
    salas: vi.fn(() => of([SALA])),
    ...extra,
  };
}

describe('Disponibilidad', () => {
  async function abrir(url: string, catalogo = crearCatalogo()) {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'disponibilidad', component: Disponibilidad },
          { path: 'iniciar-sesion', children: [] },
          { path: '**', children: [] },
        ]),
        { provide: CatalogoService, useValue: catalogo },
      ],
    });
    const harness = await RouterTestingHarness.create(url);
    harness.detectChanges();
    return { harness, html: harness.routeNativeElement as HTMLElement, catalogo };
  }

  it('muestra un resultado por tipo con total, media y desglose', async () => {
    const { html, catalogo } = await abrir(
      `/disponibilidad?tipo=habitacion&entrada=${ENTRADA}&salida=${SALIDA}&huespedes=2`,
    );

    expect(catalogo.disponibilidadHabitaciones).toHaveBeenCalledWith(
      expect.objectContaining({ entrada: ENTRADA, salida: SALIDA, huespedes: 2 }),
    );
    expect(html.textContent).toContain('Doble vista jardín');
    expect(html.textContent).toContain('Suite vista mar');
    expect(html.textContent).toContain('2 tipos disponibles');
    expect(html.textContent).toContain('4 noches');
    expect(html.textContent).toContain('Desglose por noche');
    expect(html.textContent).toContain('380');
  });

  it('ordena los resultados por precio en ambos sentidos', async () => {
    const { harness, html } = await abrir(
      `/disponibilidad?tipo=habitacion&entrada=${ENTRADA}&salida=${SALIDA}&huespedes=2`,
    );

    const nombres = () =>
      [...html.querySelectorAll<HTMLElement>('.resultado h2')].map((h2) => h2.textContent?.trim());
    expect(nombres()[0]).toBe('Doble vista jardín');

    const orden = html.querySelector<HTMLSelectElement>('.ordenar select')!;
    orden.value = 'desc';
    orden.dispatchEvent(new Event('change'));
    harness.detectChanges();

    expect(nombres()[0]).toBe('Suite vista mar');
  });

  it('aplica los filtros de vistas, planta y precio en el servidor', async () => {
    const { harness, html, catalogo } = await abrir(
      `/disponibilidad?tipo=habitacion&entrada=${ENTRADA}&salida=${SALIDA}&huespedes=2`,
    );

    const vistas = html.querySelector<HTMLSelectElement>('#vistas')!;
    vistas.value = 'Mar';
    vistas.dispatchEvent(new Event('change'));
    harness.detectChanges();

    expect(catalogo.disponibilidadHabitaciones).toHaveBeenLastCalledWith(
      expect.objectContaining({ vistas: 'Mar' }),
    );

    const planta = html.querySelector<HTMLSelectElement>('#planta')!;
    planta.value = '2';
    planta.dispatchEvent(new Event('change'));
    harness.detectChanges();

    expect(catalogo.disponibilidadHabitaciones).toHaveBeenLastCalledWith(
      expect.objectContaining({ planta: 2 }),
    );

    const precio = html.querySelector<HTMLInputElement>('#precioMax')!;
    precio.value = '200';
    precio.dispatchEvent(new Event('change'));
    harness.detectChanges();

    expect(catalogo.disponibilidadHabitaciones).toHaveBeenLastCalledWith(
      expect.objectContaining({ precioMax: 200 }),
    );
  });

  it('explica los errores 422 junto a la búsqueda', async () => {
    const catalogo = crearCatalogo({
      disponibilidadHabitaciones: () =>
        throwError(
          () =>
            new HttpErrorResponse({
              status: 422,
              error: { detail: 'La fecha no pertenece a ninguna temporada.' },
            }),
        ),
    });
    const { html } = await abrir(
      `/disponibilidad?tipo=habitacion&entrada=${ENTRADA}&salida=${SALIDA}&huespedes=2`,
      catalogo,
    );

    expect(html.textContent).toContain('No se puede buscar esa disponibilidad');
    expect(html.textContent).toContain('temporada');
  });

  it('valida las fechas de la URL sin llamar a la API', async () => {
    const { html, catalogo } = await abrir(
      '/disponibilidad?tipo=habitacion&entrada=2020-01-01&salida=2020-01-03&huespedes=2',
    );

    expect(catalogo.disponibilidadHabitaciones).not.toHaveBeenCalled();
    expect(html.textContent).toContain('anterior a hoy');
  });

  it('muestra el estado vacío cuando no hay habitaciones libres', async () => {
    const catalogo = crearCatalogo({
      disponibilidadHabitaciones: (busqueda: BusquedaHabitaciones) =>
        of({ ...datosHabitaciones(busqueda), resultados: [] }),
    });
    const { html } = await abrir(
      `/disponibilidad?tipo=habitacion&entrada=${ENTRADA}&salida=${SALIDA}&huespedes=2`,
      catalogo,
    );

    expect(html.textContent).toContain('No hay habitaciones libres con esos filtros');
  });

  it('busca salas por franja y filtra por equipamiento', async () => {
    const { harness, html, catalogo } = await abrir(
      `/disponibilidad?tipo=sala&fecha=${FECHA_SALA}&horaInicio=09:00&horaFin=13:00&asistentes=30`,
    );

    expect(catalogo.disponibilidadSalas).toHaveBeenCalledWith(
      expect.objectContaining({
        fecha: FECHA_SALA,
        horaInicio: '09:00',
        horaFin: '13:00',
        asistentes: 30,
      }),
    );
    expect(html.textContent).toContain('Sala Poniente');
    expect(html.textContent).toContain('160');
    expect(html.textContent).toContain('4 h');

    const casilla = [...html.querySelectorAll<HTMLLabelElement>('.casilla')].find((label) =>
      label.textContent?.includes('Proyector'),
    )!;
    casilla.querySelector<HTMLInputElement>('input')!.click();
    harness.detectChanges();

    expect(catalogo.disponibilidadSalas).toHaveBeenLastCalledWith(
      expect.objectContaining({ equipamiento: ['Proyector'] }),
    );
  });

  it('lleva al flujo de reserva con el tipo elegido y la búsqueda intacta', async () => {
    const { html } = await abrir(
      `/disponibilidad?tipo=habitacion&entrada=${ENTRADA}&salida=${SALIDA}&huespedes=2`,
    );

    const reservar = [...html.querySelectorAll<HTMLAnchorElement>('a')].find(
      (a) => a.textContent?.trim() === 'Reservar',
    )!;
    const url = decodeURIComponent(reservar.getAttribute('href')!);
    expect(url).toContain('/reserva?');
    expect(url).toContain('tipo=habitacion');
    expect(url).toContain('tipoHabitacionId=1');
    expect(url).toContain(`entrada=${ENTRADA}`);
    expect(url).toContain(`salida=${SALIDA}`);
    expect(url).toContain('huespedes=2');
  });

  it('lleva a la reserva de la sala con su id y su franja', async () => {
    const { html } = await abrir(
      `/disponibilidad?tipo=sala&fecha=${FECHA_SALA}&horaInicio=09:00&horaFin=13:00&asistentes=30`,
    );

    const reservar = [...html.querySelectorAll<HTMLAnchorElement>('a')].find(
      (a) => a.textContent?.trim() === 'Reservar sala',
    )!;
    const url = decodeURIComponent(reservar.getAttribute('href')!);
    expect(url).toContain('/reserva?');
    expect(url).toContain('tipo=sala');
    expect(url).toContain('salaId=43');
    expect(url).toContain(`fecha=${FECHA_SALA}`);
    expect(url).toContain('horaInicio=09:00');
  });

  it('desde la página de salas: pide la fecha y conserva la sala, los asistentes y el equipamiento', async () => {
    const OTRA: Sala = { ...SALA, id: 44, nombre: 'Sala Mirador' };
    const catalogo = crearCatalogo({
      salas: vi.fn(() => of([SALA, OTRA])),
      // La otra es más barata: aun así, la elegida va la primera
      disponibilidadSalas: vi.fn((busqueda: BusquedaSalas) =>
        of({
          ...datosSalas(busqueda),
          resultados: [{ ...OPCION_SALA, sala: OTRA, precioTotal: 80 }, OPCION_SALA],
        }),
      ),
    });
    const { harness, html } = await abrir(
      '/disponibilidad?tipo=sala&salaId=43&asistentes=50&equipamiento=Pizarra',
      catalogo,
    );
    expect(catalogo.disponibilidadSalas).not.toHaveBeenCalled();
    expect(html.querySelector('h1')?.textContent).toContain('Reservar Sala Poniente');
    expect(html.textContent).toContain('Equipamiento exigido: Pizarra');
    expect(html.querySelector<HTMLInputElement>('#asistentes')!.value).toBe('50');

    const fecha = html.querySelector<HTMLInputElement>('#fecha')!;
    fecha.value = FECHA_SALA;
    fecha.dispatchEvent(new Event('input'));
    html.querySelector('form')!.dispatchEvent(new Event('submit'));
    await harness.fixture.whenStable();
    harness.detectChanges();

    expect(catalogo.disponibilidadSalas).toHaveBeenLastCalledWith(
      expect.objectContaining({ fecha: FECHA_SALA, asistentes: 50, equipamiento: ['Pizarra'] }),
    );
    const primera = html.querySelector('.resultado')!;
    expect(primera.textContent).toContain('Sala Poniente');
    expect(primera.textContent).toContain('La sala que has elegido');
    expect(primera.querySelector('a.boton')?.getAttribute('href')).toContain('salaId=43');
  });

  it('avisa si la sala elegida no está libre y ofrece las demás', async () => {
    const catalogo = crearCatalogo({
      salas: vi.fn(() => of([SALA, { ...SALA, id: 44, nombre: 'Sala Mirador' }])),
    });
    const { html } = await abrir(
      `/disponibilidad?tipo=sala&salaId=44&fecha=${FECHA_SALA}&diaCompleto=true&asistentes=30`,
      catalogo,
    );

    expect(html.querySelector('.aviso-sala')?.textContent).toContain('Sala Mirador');
    expect(html.querySelector('.resultado')?.textContent).toContain('Sala Poniente');
  });

  it('abre el buscador con la búsqueda actual al editar', async () => {
    const { harness, html } = await abrir(
      `/disponibilidad?tipo=habitacion&entrada=${ENTRADA}&salida=${SALIDA}&huespedes=2`,
    );

    const editar = [...html.querySelectorAll<HTMLButtonElement>('button')].find((boton) =>
      boton.textContent?.includes('Editar búsqueda'),
    )!;
    editar.click();
    harness.detectChanges();

    const entrada = html.querySelector<HTMLInputElement>('#entrada')!;
    expect(entrada.value).toBe(ENTRADA);
    expect(html.querySelector('app-buscador-disponibilidad')).not.toBeNull();
  });
});

describe('leerBusqueda', () => {
  it('lee una estancia de la URL', () => {
    expect(
      leerBusqueda(
        convertToParamMap({ tipo: 'habitacion', entrada: ENTRADA, salida: SALIDA, huespedes: '3' }),
      ),
    ).toEqual({ modo: 'habitacion', entrada: ENTRADA, salida: SALIDA, huespedes: 3 });
  });

  it('lee una sala por franja o por día completo', () => {
    expect(
      leerBusqueda(
        convertToParamMap({
          tipo: 'sala',
          fecha: FECHA_SALA,
          horaInicio: '09:00',
          horaFin: '13:00',
          asistentes: '30',
        }),
      ),
    ).toEqual({
      modo: 'sala',
      fecha: FECHA_SALA,
      horaInicio: '09:00',
      horaFin: '13:00',
      diaCompleto: false,
      asistentes: 30,
    });

    expect(
      leerBusqueda(
        convertToParamMap({
          tipo: 'sala',
          fecha: FECHA_SALA,
          diaCompleto: 'true',
          asistentes: '30',
        }),
      ),
    ).toEqual({
      modo: 'sala',
      fecha: FECHA_SALA,
      horaInicio: null,
      horaFin: null,
      diaCompleto: true,
      asistentes: 30,
    });
  });

  it('devuelve null si faltan los datos imprescindibles', () => {
    expect(leerBusqueda(convertToParamMap({ tipo: 'habitacion', entrada: ENTRADA }))).toBeNull();
    expect(leerBusqueda(convertToParamMap({ tipo: 'sala' }))).toBeNull();
  });
});
