import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of, throwError } from 'rxjs';
import {
  BusquedaHabitaciones,
  BusquedaSalas,
  OpcionHabitacion,
  OpcionSala,
  Sala,
  Suplemento,
} from '../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../catalogo/catalogo.service';
import { hoyISO, sumarDias } from '../../catalogo/formato';
import { reservaDePrueba, reservaPorPagar } from '../../reservas/datos-prueba';
import { ReservasService } from '../../reservas/reservas.service';
import { LUCIA } from '../../seguridad/datos-prueba';
import { UsuarioActual } from '../../seguridad/auth.modelos';
import { AuthService } from '../../seguridad/auth.service';
import { ReservaWeb } from './reserva';

const ENTRADA = sumarDias(hoyISO(), 30);
const SALIDA = sumarDias(hoyISO(), 34);
const FECHA_SALA = sumarDias(hoyISO(), 30);

const TIPO = {
  id: 2,
  nombre: 'Doble superior',
  descripcion: 'Habitación amplia con vistas al mar.',
  tarifas: { baja: 90, media: 105, alta: 140 },
};

const OPCION_HABITACION: OpcionHabitacion = {
  tipo: TIPO,
  plazas: 2,
  vistas: 'Mar',
  superficieM2: 26,
  habitacionesDisponibles: 3,
  precioTotal: 315,
  precioMedioNoche: 105,
  desglose: [{ fecha: ENTRADA, temporada: 'MEDIA', precio: 105 }],
  foto: null,
};

const DESAYUNO: Suplemento = {
  id: 2,
  ambito: 'HABITACION',
  nombre: 'Alojamiento y desayuno',
  precio: 12,
  unidad: 'PERSONA',
};

const CATERING: Suplemento = {
  id: 6,
  ambito: 'SALA',
  nombre: 'Cátering',
  precio: 12,
  unidad: 'PERSONA',
};

const PROYECTOR: Suplemento = {
  id: 7,
  ambito: 'SALA',
  nombre: 'Proyector extra',
  precio: 25,
  unidad: 'HORA',
};

const SALA: Sala = {
  id: 30,
  nombre: 'Sala Poniente',
  aforo: 60,
  descripcion: 'Sala luminosa para reuniones.',
  superficieM2: 90,
  activa: true,
  equipamiento: ['Proyector'],
  servicios: [CATERING, PROYECTOR],
  tarifas: { baja: 40, media: 40, alta: 40 },
  fotos: [],
};

const OPCION_SALA: OpcionSala = {
  sala: SALA,
  temporada: 'BAJA',
  precioHora: 40,
  precioTotal: 160,
};

function datosHabitaciones(busqueda: BusquedaHabitaciones) {
  return {
    entrada: busqueda.entrada,
    salida: busqueda.salida,
    noches: 4,
    huespedes: busqueda.huespedes ?? 1,
    resultados: [OPCION_HABITACION],
  };
}

function datosSalas(busqueda: BusquedaSalas) {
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

function crearCatalogo() {
  return {
    disponibilidadHabitaciones: vi.fn((busqueda: BusquedaHabitaciones) =>
      of(datosHabitaciones(busqueda)),
    ),
    disponibilidadSalas: vi.fn((busqueda: BusquedaSalas) => of(datosSalas(busqueda))),
    suplementos: vi.fn(() => of([DESAYUNO])),
  };
}

function crearReservas() {
  return {
    crear: vi.fn(() => of(reservaDePrueba())),
    pagoTarjeta: vi.fn(() => of({ disponible: true, simulado: true, minutosParaPagar: 10 })),
  };
}

function authCon(usuario: UsuarioActual | null) {
  return {
    usuario: () => usuario,
    token: () => (usuario ? 'token-de-prueba' : null),
  };
}

const URL_HABITACION = `/reserva?tipo=habitacion&tipoHabitacionId=2&entrada=${ENTRADA}&salida=${SALIDA}&huespedes=2`;
const URL_SALA = `/reserva?tipo=sala&salaId=30&fecha=${FECHA_SALA}&horaInicio=09:00&horaFin=13:00&asistentes=20`;

const RESERVA_SALA = reservaDePrueba({
  localizador: 'IMP-2612-SALA01',
  espacio: {
    tipo: 'SALA',
    id: 30,
    nombre: 'Sala Poniente',
    tipoHabitacionId: null,
    tipoHabitacion: null,
  },
  inicio: '2027-07-10T09:00:00+02:00',
  fin: '2027-07-10T13:00:00+02:00',
  noches: null,
  horas: 4,
  diaCompleto: false,
  total: 184,
});

function limiteEsperado(): string {
  return new Intl.DateTimeFormat('es-ES', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  }).format(new Date(`${sumarDias(ENTRADA, -2)}T15:00:00`));
}

function boton(html: HTMLElement, texto: string): HTMLButtonElement | undefined {
  return [...html.querySelectorAll<HTMLButtonElement>('button')].find((b) =>
    b.textContent?.includes(texto),
  );
}

function casilla(html: HTMLElement, texto: string): HTMLInputElement {
  return [...html.querySelectorAll<HTMLLabelElement>('label.casilla')]
    .find((label) => label.textContent?.includes(texto))!
    .querySelector<HTMLInputElement>('input')!;
}

describe('ReservaWeb', () => {
  async function abrir(
    url: string,
    {
      usuario = LUCIA,
      catalogo = crearCatalogo(),
      reservas = crearReservas(),
    }: {
      usuario?: UsuarioActual | null;
      catalogo?: ReturnType<typeof crearCatalogo>;
      reservas?: ReturnType<typeof crearReservas>;
    } = {},
  ) {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'reserva', component: ReservaWeb },
          { path: 'disponibilidad', children: [] },
          { path: 'iniciar-sesion', children: [] },
          { path: 'registro', children: [] },
          { path: 'mi-cuenta', children: [] },
          { path: 'contacto', children: [] },
          { path: '**', children: [] },
        ]),
        { provide: CatalogoService, useValue: catalogo },
        { provide: ReservasService, useValue: reservas },
        { provide: AuthService, useValue: authCon(usuario) },
      ],
    });
    const harness = await RouterTestingHarness.create(url);
    harness.detectChanges();
    return { harness, html: harness.routeNativeElement as HTMLElement, catalogo, reservas };
  }

  it('invita a buscar cuando no hay selección', async () => {
    const { html, catalogo } = await abrir('/reserva');

    expect(html.textContent).toContain('Busca tu estancia');
    expect(html.querySelector('app-buscador-disponibilidad')).not.toBeNull();
    expect(catalogo.disponibilidadHabitaciones).not.toHaveBeenCalled();
  });

  it('pide identificarse sin sesión y conserva la selección en «volver»', async () => {
    const { html, catalogo } = await abrir(URL_HABITACION, { usuario: null });

    expect(html.textContent).toContain('2 · Identifícate');
    expect(html.textContent).not.toContain('Confirmar reserva');
    const enlace = [...html.querySelectorAll<HTMLAnchorElement>('a')].find((a) =>
      a.textContent?.includes('Iniciar sesión'),
    )!;
    expect(enlace.getAttribute('href')).toContain('/iniciar-sesion?volver=');
    expect(decodeURIComponent(enlace.getAttribute('href')!)).toContain('/reserva?tipo=habitacion');
    const registro = [...html.querySelectorAll<HTMLAnchorElement>('a')].find((a) =>
      a.textContent?.includes('Crear una cuenta'),
    )!;
    expect(decodeURIComponent(registro.getAttribute('href')!)).toContain(
      '/reserva?tipo=habitacion',
    );
    expect(catalogo.disponibilidadHabitaciones).not.toHaveBeenCalled();
  });

  it('bloquea la confirmación con una cuenta sin activar', async () => {
    const { html, catalogo } = await abrir(URL_HABITACION, {
      usuario: { ...LUCIA, estado: 'PENDIENTE_ACTIVACION' },
    });

    expect(html.textContent).toContain('todavía no está activa');
    expect(html.textContent).toContain('correo de activación');
    expect(boton(html, 'Confirmar reserva')).toBeUndefined();
    expect(catalogo.disponibilidadHabitaciones).not.toHaveBeenCalled();
  });

  it('muestra el desglose, el plazo y el pago en el hotel antes de confirmar', async () => {
    const { html, catalogo } = await abrir(URL_HABITACION);

    expect(catalogo.disponibilidadHabitaciones).toHaveBeenCalledWith(
      expect.objectContaining({ entrada: ENTRADA, salida: SALIDA, tipoId: 2 }),
    );
    expect(html.textContent).toContain('3 · Confirma y paga');
    expect(html.textContent).toContain('Doble superior');
    expect(html.textContent).toContain('315,00');
    expect(html.textContent).toContain('Total con IVA incluido');
    expect(html.textContent).toContain('Puedes cancelar por la web hasta el');
    expect(html.textContent).toContain(limiteEsperado());
    expect(html.textContent).toContain('Pago en el hotel');
    expect(html.textContent).toContain('Alojamiento y desayuno');
  });

  it('suma el régimen elegido al total', async () => {
    const { harness, html } = await abrir(URL_HABITACION);

    casilla(html, 'Alojamiento y desayuno').click();
    harness.detectChanges();

    expect(html.textContent).toContain('24,00');
    expect(html.textContent).toContain('339,00');
    expect(html.textContent).toContain('2 personas');
  });

  it('confirma la sala con sus servicios permitidos y muestra el localizador', async () => {
    const reservas = crearReservas();
    reservas.crear.mockReturnValue(of(RESERVA_SALA));
    const { harness, html, catalogo } = await abrir(URL_SALA, { reservas });

    expect(html.textContent).toContain('Cátering');
    expect(html.textContent).toContain('Proyector extra');
    expect(html.textContent).toContain('160,00');

    casilla(html, 'Cátering').click();
    harness.detectChanges();
    boton(html, 'Confirmar reserva')!.click();
    harness.detectChanges();

    expect(catalogo.disponibilidadSalas).toHaveBeenCalledTimes(2);
    expect(reservas.crear).toHaveBeenCalledWith({
      salaId: 30,
      fecha: FECHA_SALA,
      horaInicio: '09:00',
      horaFin: '13:00',
      personas: 20,
      suplementos: [6],
    });
    expect(html.textContent).toContain('¡Listo, Lucía!');
    expect(html.textContent).toContain('IMP-2612-SALA01');
    expect(html.textContent).toContain('Te hemos enviado un correo');
  });

  it('con tarjeta retiene la reserva y lleva al pago', async () => {
    const reservas = crearReservas();
    const porPagar = reservaPorPagar('2027-01-01T12:00:00+01:00');
    reservas.crear.mockReturnValue(of(porPagar));
    const { harness, html } = await abrir(URL_HABITACION, { reservas });
    expect(casilla(html, 'Pago en el hotel').checked).toBe(true);

    casilla(html, 'Pago con tarjeta').click();
    harness.detectChanges();
    expect(html.textContent).toContain('Te guardamos el espacio 10 minutos');
    boton(html, 'Reservar y pagar')!.click();
    await harness.fixture.whenStable();

    expect(reservas.crear).toHaveBeenCalledWith(
      expect.objectContaining({ tipoHabitacionId: 2, metodoPago: 'TARJETA_TPVV' }),
    );
    expect(TestBed.inject(Router).url).toBe(`/reserva/${porPagar.localizador}/pago`);
  });

  it.each([
    ['no está disponible', of({ disponible: false, simulado: false, minutosParaPagar: 10 })],
    ['no se puede consultar', throwError(() => new HttpErrorResponse({ status: 0 }))],
  ])('solo ofrece el pago en el hotel si el de tarjeta %s', async (_caso, respuesta) => {
    const reservas = crearReservas();
    reservas.pagoTarjeta.mockReturnValue(respuesta);
    const { html } = await abrir(URL_HABITACION, { reservas });

    expect(casilla(html, 'Pago con tarjeta').disabled).toBe(true);
    expect(html.textContent).toContain('No está disponible en este momento');
    expect(boton(html, 'Confirmar reserva')!.disabled).toBe(false);
  });

  it('explica el 409 al confirmar sin perder la selección', async () => {
    const reservas = crearReservas();
    reservas.crear.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: { detail: 'La habitación ya no está libre.' },
          }),
      ),
    );
    const { harness, html } = await abrir(URL_HABITACION, { reservas });

    casilla(html, 'Alojamiento y desayuno').click();
    harness.detectChanges();
    boton(html, 'Confirmar reserva')!.click();
    harness.detectChanges();

    expect(html.textContent).toContain('El espacio se acaba de ocupar');
    expect(html.textContent).toContain('3 · Confirma y paga');
    expect(casilla(html, 'Alojamiento y desayuno').checked).toBe(true);
    expect(boton(html, 'Confirmar reserva')!.disabled).toBe(false);
  });

  it('explica el detalle de un 422 al confirmar', async () => {
    const reservas = crearReservas();
    reservas.crear.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 422,
            error: { detail: 'El número de asistentes supera el aforo de la sala.' },
          }),
      ),
    );
    const { harness, html } = await abrir(URL_SALA, { reservas });

    boton(html, 'Confirmar reserva')!.click();
    harness.detectChanges();

    expect(html.textContent).toContain('supera el aforo');
    expect(html.textContent).toContain('3 · Confirma y paga');
  });

  it('vuelve a comprobar la disponibilidad al confirmar y no crea si se ocupó', async () => {
    const catalogo = crearCatalogo();
    catalogo.disponibilidadSalas
      .mockReturnValueOnce(of(datosSalas({ fecha: FECHA_SALA, asistentes: 20 })))
      .mockReturnValueOnce(
        of({
          ...datosSalas({ fecha: FECHA_SALA, asistentes: 20 }),
          resultados: [],
        }),
      );
    const { harness, html, reservas } = await abrir(URL_SALA, { catalogo });

    boton(html, 'Confirmar reserva')!.click();
    harness.detectChanges();

    expect(catalogo.disponibilidadSalas).toHaveBeenCalledTimes(2);
    expect(reservas.crear).not.toHaveBeenCalled();
    expect(html.textContent).toContain('se acaba de ocupar');
  });
});
