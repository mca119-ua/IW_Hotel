import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { Suplemento } from '../../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../../catalogo/catalogo.service';
import { BuscadorDisponibilidad } from '../../../catalogo/componentes/buscador-disponibilidad/buscador-disponibilidad';
import { BusquedaDisponibilidad } from '../../../catalogo/componentes/buscador-disponibilidad/buscador-disponibilidad.modelos';
import { euros } from '../../../catalogo/formato';
import { LUCIA, SALA_PONIENTE } from '../../../recepcion/datos-prueba';
import { ClienteRecepcion } from '../../../recepcion/recepcion.modelos';
import { RecepcionService } from '../../../recepcion/recepcion.service';
import { reservaDePrueba } from '../../../reservas/datos-prueba';
import { MAR } from '../../habitaciones/datos-prueba';
import { NuevaReserva } from './nueva-reserva';

const REGIMENES: Suplemento[] = [
  { id: 1, ambito: 'HABITACION', nombre: 'Solo alojamiento', precio: 0, unidad: 'NOCHE' },
  { id: 2, ambito: 'HABITACION', nombre: 'Alojamiento y desayuno', precio: 12, unidad: 'PERSONA' },
];

const CLIENTE_LUCIA: ClienteRecepcion = {
  ...LUCIA,
  nacionalidad: null,
  ciudad: null,
  paisResidencia: null,
  emailConfirmado: true,
  totalReservas: 3,
  importePendiente: 0,
};

const HABITACION: BusquedaDisponibilidad = {
  modo: 'habitacion',
  entrada: '2027-06-28',
  salida: '2027-07-01',
  huespedes: 2,
};

const SALA: BusquedaDisponibilidad = {
  modo: 'sala',
  fecha: '2027-06-28',
  horaInicio: '09:00',
  horaFin: '13:00',
  diaCompleto: false,
  asistentes: 20,
};

function crearCatalogo() {
  return {
    suplementos: vi.fn(() => of(REGIMENES)),
    disponibilidadHabitaciones: vi.fn(() =>
      of({
        entrada: '2027-06-28',
        salida: '2027-07-01',
        noches: 3,
        huespedes: 2,
        resultados: [
          {
            tipo: MAR,
            plazas: 2,
            vistas: 'Mar',
            superficieM2: 28,
            habitacionesDisponibles: 4,
            precioTotal: 360,
            precioMedioNoche: 120,
            desglose: [],
            foto: null,
          },
        ],
      }),
    ),
    disponibilidadSalas: vi.fn(() =>
      of({
        fecha: '2027-06-28',
        horaInicio: '09:00',
        horaFin: '13:00',
        diaCompleto: false,
        horasFacturadas: 4,
        asistentes: 20,
        resultados: [{ sala: SALA_PONIENTE, temporada: 'MEDIA', precioHora: 60, precioTotal: 240 }],
      }),
    ),
  };
}

function crearRecepcion() {
  return {
    clientes: vi.fn(() => of([CLIENTE_LUCIA])),
    crearReserva: vi.fn(() =>
      of({ reserva: reservaDePrueba(), cliente: LUCIA, creadaPor: LUCIA, clienteNuevo: false }),
    ),
  };
}

describe('NuevaReserva', () => {
  function crear(catalogo = crearCatalogo(), recepcion = crearRecepcion()) {
    TestBed.configureTestingModule({
      imports: [NuevaReserva],
      providers: [
        provideRouter([]),
        { provide: CatalogoService, useValue: catalogo },
        { provide: RecepcionService, useValue: recepcion },
      ],
    });
    const fixture = TestBed.createComponent(NuevaReserva);
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;

    const buscar = (busqueda: BusquedaDisponibilidad) => {
      fixture.debugElement
        .query(By.directive(BuscadorDisponibilidad))
        .componentInstance.buscar.emit(busqueda);
      fixture.detectChanges();
    };
    const pulsar = (texto: string) => {
      const boton = [...html.querySelectorAll('button')].find((b) =>
        b.textContent?.trim().startsWith(texto),
      );
      if (!boton) {
        throw new Error(`No hay botón «${texto}»`);
      }
      boton.click();
      fixture.detectChanges();
    };
    const escribir = (selector: string, valor: string) => {
      const campo = html.querySelector<HTMLInputElement>(selector)!;
      campo.value = valor;
      campo.dispatchEvent(new Event('input'));
      fixture.detectChanges();
    };
    const enviar = (selector: string) => {
      html.querySelector(selector)!.dispatchEvent(new Event('submit'));
      fixture.detectChanges();
    };
    return { fixture, html, catalogo, recepcion, buscar, pulsar, escribir, enviar };
  }

  function texto(html: HTMLElement): string {
    return (html.textContent ?? '').replace(/[ \n\t]+/g, ' ');
  }

  it('reserva una habitación para un cliente que ya tiene cuenta', () => {
    const { html, catalogo, recepcion, buscar, pulsar, escribir, enviar } = crear();

    // Paso 1: espacio y fechas
    buscar(HABITACION);
    expect(catalogo.disponibilidadHabitaciones).toHaveBeenCalledWith({
      entrada: '2027-06-28',
      salida: '2027-07-01',
      huespedes: 2,
    });
    expect(texto(html)).toContain('Doble vista mar');
    pulsar('Seleccionar');

    // Paso 2: cliente
    escribir('#buscar-cliente', 'lucia@example.com');
    enviar('form.buscar-cliente');
    expect(recepcion.clientes).toHaveBeenCalledWith('lucia@example.com');
    pulsar('Usar esta cuenta');

    // Paso 3: régimen y confirmación
    const desayuno = [...html.querySelectorAll<HTMLInputElement>('fieldset input')][1];
    desayuno.checked = true;
    desayuno.dispatchEvent(new Event('change'));
    pulsar('Crear reserva');

    expect(recepcion.crearReserva).toHaveBeenCalledWith({
      tipoHabitacionId: MAR.id,
      entrada: '2027-06-28',
      salida: '2027-07-01',
      personas: 2,
      suplementos: [2],
      cliente: {
        nombre: 'Lucía',
        apellidos: 'Martínez Soler',
        email: 'lucia.martinez@example.com',
        telefono: '+34 612 345 678',
      },
      enviarCorreo: true,
    });
    expect(texto(html)).toContain('Reserva creada');
    expect(texto(html)).toContain('IMP-2612-7KQ4ZP');
    expect(texto(html)).toContain('Se ha usado su cuenta existente');
  });

  it('suma los servicios de sala al total estimado', () => {
    const { fixture, html, catalogo, buscar, pulsar, escribir, enviar } = crear();

    buscar(SALA);
    expect(catalogo.disponibilidadSalas).toHaveBeenCalledWith(
      expect.objectContaining({ fecha: '2027-06-28', horaInicio: '09:00', asistentes: 20 }),
    );
    pulsar('Seleccionar');
    escribir('#buscar-cliente', 'lucia');
    enviar('form.buscar-cliente');
    pulsar('Usar esta cuenta');

    const cafe = html.querySelector<HTMLInputElement>('fieldset input[type="checkbox"]')!;
    cafe.checked = true;
    cafe.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    // 240 € de sala + 20 asistentes × 5 € de café
    expect(texto(html)).toContain(euros(340));
  });

  it('da de alta a un cliente nuevo y valida sus datos', () => {
    const recepcion = crearRecepcion();
    recepcion.clientes.mockReturnValue(of([]));
    const { html, buscar, pulsar, escribir, enviar } = crear(crearCatalogo(), recepcion);

    buscar(HABITACION);
    pulsar('Seleccionar');
    escribir('#buscar-cliente', 'ana@example.com');
    enviar('form.buscar-cliente');
    pulsar('Crear cliente nuevo');
    expect(html.querySelector<HTMLInputElement>('#alta-email')!.value).toBe('ana@example.com');

    enviar('form.alta');
    expect(texto(html)).toContain('Indica el nombre.');

    escribir('#alta-nombre', 'Ana');
    escribir('#alta-apellidos', 'López');
    enviar('form.alta');
    pulsar('Crear reserva');

    expect(recepcion.crearReserva).toHaveBeenCalledWith(
      expect.objectContaining({
        cliente: { nombre: 'Ana', apellidos: 'López', email: 'ana@example.com' },
      }),
    );
  });

  it('explica por qué no se ha podido crear sin perder lo elegido', () => {
    const recepcion = crearRecepcion();
    recepcion.crearReserva.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: { status: 409, detail: 'Ya no quedan habitaciones de ese tipo.' },
          }),
      ),
    );
    const { html, buscar, pulsar, escribir, enviar } = crear(crearCatalogo(), recepcion);

    buscar(HABITACION);
    pulsar('Seleccionar');
    escribir('#buscar-cliente', 'lucia');
    enviar('form.buscar-cliente');
    pulsar('Usar esta cuenta');
    pulsar('Crear reserva');

    expect(html.querySelector('[role="alert"]')?.textContent).toContain(
      'Ya no quedan habitaciones de ese tipo.',
    );
    expect(texto(html)).toContain('Doble vista mar');
  });
});
