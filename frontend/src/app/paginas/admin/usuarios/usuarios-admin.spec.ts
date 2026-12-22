import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Observable, Subject, of, throwError } from 'rxjs';
import { AuthService } from '../../../seguridad/auth.service';
import { Usuario } from '../../../usuarios/usuarios.modelos';
import { UsuariosService } from '../../../usuarios/usuarios.service';
import { POR_PAGINA, UsuariosAdmin } from './usuarios-admin';

const BASE: Usuario = {
  id: 0,
  nombre: '',
  apellidos: '',
  email: '',
  telefono: null,
  fechaNacimiento: null,
  nacionalidad: null,
  paisResidencia: null,
  codigoPostal: null,
  ciudad: null,
  rol: 'CLIENTE',
  estado: 'ACTIVO',
  emailConfirmado: true,
  eliminado: false,
  creadoEn: '2026-12-01T10:00:00Z',
};
const ELENA: Usuario = {
  ...BASE,
  id: 1,
  nombre: 'Elena',
  apellidos: 'Ortiz',
  email: 'elena@hotel.example',
  rol: 'WEBMASTER',
};
const CARLOS: Usuario = {
  ...BASE,
  id: 3,
  nombre: 'Carlos',
  apellidos: 'Díaz',
  email: 'carlos@hotel.example',
  rol: 'RECEPCION',
  estado: 'PENDIENTE_ACTIVACION',
  emailConfirmado: false,
};
const LUCIA: Usuario = {
  ...BASE,
  id: 4,
  nombre: 'Lucía',
  apellidos: 'Martínez',
  email: 'lucia@example.com',
  telefono: '+34 612 345 678',
  ciudad: 'Elda',
};
const PABLO: Usuario = {
  ...BASE,
  id: 11,
  nombre: 'Pablo',
  apellidos: 'Rey',
  estado: 'DESACTIVADO',
};
const ELIMINADO: Usuario = {
  ...BASE,
  id: 12,
  nombre: 'Cliente',
  apellidos: 'eliminado',
  email: 'eliminado-12@anonimo.invalid',
  estado: 'DESACTIVADO',
  eliminado: true,
};

function problema(status: number, detail: string, errores?: { campo: string; mensaje: string }[]) {
  return throwError(() => new HttpErrorResponse({ status, error: { status, detail, errores } }));
}

describe('UsuariosAdmin', () => {
  function crear(lista: Observable<Usuario[]> = of([CARLOS, PABLO, ELENA, LUCIA, ELIMINADO])) {
    const servicio = {
      listar: vi.fn(() => lista),
      crear: vi.fn((p) => of({ ...BASE, ...p, id: 20, estado: 'PENDIENTE_ACTIVACION' } as Usuario)),
      actualizar: vi.fn((id: number, p) => of({ ...LUCIA, ...p, id } as Usuario)),
      cambiarEstado: vi.fn((id: number, estado) => of({ ...PABLO, id, estado } as Usuario)),
      enviarEnlace: vi.fn(() => of(undefined)),
      borrar: vi.fn(() => of(undefined)),
    };
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: UsuariosService, useValue: servicio },
        { provide: AuthService, useValue: { usuario: () => ({ id: 1, rol: 'WEBMASTER' }) } },
      ],
    });
    const fixture = TestBed.createComponent(UsuariosAdmin);
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;
    const texto = () => (html.textContent ?? '').replace(/\s+/g, ' ');
    const fila = (nombre: string) =>
      [...html.querySelectorAll<HTMLTableRowElement>('tbody tr')].find((f) =>
        f.querySelector('th')?.textContent?.includes(nombre),
      )!;
    const botones = (f: HTMLElement) =>
      [...f.querySelectorAll('button')].map((b) => b.textContent!.trim());
    const estable = async () => {
      fixture.detectChanges();
      await fixture.whenStable();
      fixture.detectChanges();
    };
    const pulsar = async (dentro: HTMLElement, empieza: string) => {
      [...dentro.querySelectorAll<HTMLButtonElement>('button')]
        .find((b) => b.textContent!.trim().startsWith(empieza))!
        .click();
      await estable();
    };
    const escribir = async (id: string, valor: string) => {
      await estable();
      const campo = html.querySelector<HTMLInputElement | HTMLSelectElement>('#' + id)!;
      campo.value = valor;
      campo.dispatchEvent(new Event(campo instanceof HTMLSelectElement ? 'change' : 'input'));
      await estable();
    };
    const enviarFormulario = async () => {
      html.querySelector('form.formulario')!.dispatchEvent(new Event('submit'));
      fixture.detectChanges();
      await fixture.whenStable();
      fixture.detectChanges();
    };
    return {
      fixture,
      html,
      servicio,
      texto,
      fila,
      botones,
      pulsar,
      escribir,
      enviarFormulario,
      estable,
    };
  }

  it('lista los usuarios con su rol y su estado en texto', async () => {
    const { texto, fila } = crear();

    expect(texto()).toContain('5 usuarios');
    expect(fila('Carlos').textContent).toMatch(/Recepción.*Pendiente de activar/);
    expect(fila('Pablo').textContent).toContain('Desactivada');
    expect(fila('Lucía').textContent).toMatch(/Cliente.*Activa/);
    expect(fila('Cliente eliminado').textContent).toContain('Cuenta eliminada');
  });

  it('solo ofrece lo que se puede hacer con cada cuenta', async () => {
    const { fila, botones } = crear();

    expect(botones(fila('Lucía'))).toEqual([
      'Editar',
      'Enviar cambio de contraseña',
      'Desactivar',
      'Borrar',
    ]);
    // Pendiente: no se activa a mano, se reenvía el enlace
    expect(botones(fila('Carlos'))).toEqual([
      'Editar',
      'Reenviar activación',
      'Desactivar',
      'Borrar',
    ]);
    // Desactivada: sin enlace
    expect(botones(fila('Pablo'))).toEqual(['Editar', 'Activar', 'Borrar']);
    // La propia cuenta no se desactiva ni se borra
    expect(botones(fila('Elena'))).toEqual(['Editar', 'Enviar cambio de contraseña']);
    expect(fila('Elena').textContent).toContain('(tú)');
    // Eliminada por su titular: solo se consulta
    expect(botones(fila('Cliente eliminado'))).toEqual([]);
  });

  it('filtra por rol, estado y texto', async () => {
    const { html, servicio, pulsar, escribir } = crear();

    await pulsar(html.querySelector('.pestanas')!, 'Recepción');
    expect(servicio.listar).toHaveBeenLastCalledWith({
      rol: 'RECEPCION',
      estado: undefined,
      buscar: '',
    });
    expect(html.querySelector('[aria-pressed="true"]')?.textContent?.trim()).toBe('Recepción');

    await escribir(
      'fu-estado',
      html.querySelector<HTMLSelectElement>('#fu-estado')!.options[3].value,
    );
    expect(servicio.listar).toHaveBeenLastCalledWith({
      rol: 'RECEPCION',
      estado: 'DESACTIVADO',
      buscar: '',
    });

    await escribir('fu-buscar', ' gil ');
    html.querySelector('form.buscador')!.dispatchEvent(new Event('submit'));
    expect(servicio.listar).toHaveBeenLastCalledWith({
      rol: 'RECEPCION',
      estado: 'DESACTIVADO',
      buscar: 'gil',
    });
  });

  it('explica cuando no hay resultados de una búsqueda', async () => {
    const { html, fixture, texto, escribir } = crear(of([]));
    await escribir('fu-buscar', 'zzz');
    html.querySelector('form.buscador')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(texto()).toContain('Ningún usuario coincide con «zzz»');
  });

  it('pagina de veinte en veinte', async () => {
    const muchos = Array.from({ length: POR_PAGINA + 5 }, (_, i) => ({
      ...LUCIA,
      id: 100 + i,
      nombre: `Cliente${i}`,
    }));
    const { html, texto, pulsar } = crear(of(muchos));

    expect(html.querySelectorAll('tbody tr')).toHaveLength(POR_PAGINA);
    expect(texto()).toContain(`20 de ${POR_PAGINA + 5} usuarios`);
    await pulsar(html.querySelector('.paginacion')!, 'Siguiente');
    expect(html.querySelectorAll('tbody tr')).toHaveLength(5);
    expect(texto()).toContain('Página 2 de 2');
  });

  it('da de alta con el rol elegido y avisa del correo', async () => {
    const { html, servicio, texto, pulsar, escribir, enviarFormulario } = crear();
    await pulsar(html, 'Nuevo usuario');
    expect(texto()).toContain('Crear y enviar enlace de activación');

    await escribir('u-nombre', ' Nuria ');
    await escribir('u-apellidos', 'Campos');
    await escribir('u-email', 'nuria@hotel.example');
    await escribir('u-rol', html.querySelector<HTMLSelectElement>('#u-rol')!.options[1].value);
    expect(texto()).toContain('No ve informes');
    await enviarFormulario();

    expect(servicio.crear).toHaveBeenCalledWith({
      nombre: 'Nuria',
      apellidos: 'Campos',
      email: 'nuria@hotel.example',
      rol: 'RECEPCION',
      telefono: '',
      fechaNacimiento: null,
      nacionalidad: '',
      paisResidencia: '',
      codigoPostal: '',
      ciudad: '',
    });
    expect(html.querySelector('[role="status"]')?.textContent).toContain(
      'Le hemos enviado un correo a nuria@hotel.example',
    );
    expect(html.querySelector('form.formulario')).toBeNull();
  });

  it('no envía datos incompletos y marca los campos', async () => {
    const { html, servicio, pulsar, escribir, enviarFormulario } = crear();
    await pulsar(html, 'Nuevo usuario');
    await escribir('u-email', 'nuria');
    await escribir('u-telefono', 'abc');
    await enviarFormulario();

    expect(servicio.crear).not.toHaveBeenCalled();
    expect(html.querySelector('#u-nombre')?.getAttribute('aria-invalid')).toBe('true');
    expect(html.querySelector('#u-email-error')?.textContent).toContain('correo válido');
    expect(html.querySelector('#u-telefono-error')).not.toBeNull();
  });

  it('si la API rechaza el correo, lo explica sin borrar lo escrito', async () => {
    const { html, servicio, pulsar, escribir, enviarFormulario } = crear();
    servicio.crear.mockReturnValue(problema(409, 'Ya existe una cuenta con ese correo.'));
    await pulsar(html, 'Nuevo usuario');
    await escribir('u-nombre', 'Nuria');
    await escribir('u-apellidos', 'Campos');
    await escribir('u-email', 'lucia@example.com');
    await enviarFormulario();

    expect(html.querySelector('form [role="alert"]')?.textContent).toContain(
      'Ya existe una cuenta',
    );
    expect(html.querySelector<HTMLInputElement>('#u-email')?.value).toBe('lucia@example.com');
    expect(html.querySelector<HTMLInputElement>('#u-nombre')?.value).toBe('Nuria');
  });

  it('al editar avisa de lo que pasa si cambian el rol o el correo', async () => {
    const { html, servicio, texto, fila, pulsar, escribir, enviarFormulario } = crear();
    await pulsar(fila('Lucía'), 'Editar');
    expect(html.querySelector<HTMLInputElement>('#u-telefono')?.value).toBe('+34 612 345 678');
    expect(texto()).not.toContain('se cerrarán las sesiones');

    await escribir('u-rol', html.querySelector<HTMLSelectElement>('#u-rol')!.options[1].value);
    await escribir('u-email', 'lucia.nueva@example.com');
    await escribir('u-ciudad', '');
    expect(texto()).toContain('se cerrarán las sesiones');
    expect(texto()).toContain('El correo nuevo quedará sin confirmar');
    await enviarFormulario();

    expect(servicio.actualizar).toHaveBeenCalledWith(
      4,
      expect.objectContaining({ rol: 'RECEPCION', ciudad: '', telefono: '+34 612 345 678' }),
    );
    expect(texto()).toContain('Se han cerrado sus sesiones');
  });

  it('no deja al webmaster cambiar su propio rol', async () => {
    const { html, texto, fila, pulsar } = crear();
    await pulsar(fila('Elena'), 'Editar');
    expect(html.querySelector<HTMLSelectElement>('#u-rol')?.disabled).toBe(true);
    expect(texto()).toContain('No puedes cambiar tu propio rol');
  });

  it('desactiva tras confirmar y explica qué supone', async () => {
    const { servicio, texto, fila, pulsar } = crear();
    await pulsar(fila('Lucía'), 'Desactivar');
    expect(texto()).toContain('Se cerrarán sus sesiones y no podrá iniciar sesión');
    expect(servicio.cambiarEstado).not.toHaveBeenCalled();

    await pulsar(fila('Lucía'), 'Confirmar desactivación');
    expect(servicio.cambiarEstado).toHaveBeenCalledWith(4, 'DESACTIVADO');
    expect(texto()).toContain('Sus reservas se conservan');
  });

  it('al activar una cuenta que nunca eligió contraseña, dice que queda pendiente', async () => {
    const { servicio, texto, fila, pulsar } = crear();
    servicio.cambiarEstado.mockReturnValue(of({ ...PABLO, estado: 'PENDIENTE_ACTIVACION' }));
    await pulsar(fila('Pablo'), 'Activar');
    expect(servicio.cambiarEstado).toHaveBeenCalledWith(11, 'ACTIVO');
    expect(texto()).toContain('queda pendiente de activar');
  });

  it('envía el enlace que toca según el estado', async () => {
    const { servicio, texto, fila, pulsar } = crear();
    await pulsar(fila('Carlos'), 'Reenviar activación');
    expect(servicio.enviarEnlace).toHaveBeenCalledWith(3);
    expect(texto()).toContain('Caduca en 24 horas');

    await pulsar(fila('Lucía'), 'Enviar cambio de contraseña');
    expect(texto()).toContain('Caduca en 15 minutos');
  });

  it('si no se puede borrar por tener reservas, ofrece desactivarla', async () => {
    const { html, servicio, fila, pulsar } = crear();
    servicio.borrar.mockReturnValue(
      problema(409, 'No se puede borrar porque tiene reservas o bloqueos. Desactiva la cuenta.'),
    );
    await pulsar(fila('Lucía'), 'Borrar');
    await pulsar(fila('Lucía'), 'Confirmar borrado');

    const alerta = html.querySelector<HTMLElement>('.mensaje.mal[role="alert"]')!;
    expect(alerta.textContent).toContain('tiene reservas o bloqueos');
    await pulsar(alerta, 'Desactivar la cuenta de Lucía Martínez');
    expect(servicio.cambiarEstado).toHaveBeenCalledWith(4, 'DESACTIVADO');
  });

  it('muestra el motivo de la API si rechaza una acción', async () => {
    const { html, servicio, fila, pulsar } = crear();
    servicio.cambiarEstado.mockReturnValue(
      problema(409, 'Es el único webmaster activo: antes tiene que haber otro.'),
    );
    await pulsar(fila('Lucía'), 'Desactivar');
    await pulsar(fila('Lucía'), 'Confirmar desactivación');
    expect(html.querySelector('.mensaje.mal')?.textContent).toContain('único webmaster activo');
    expect(html.querySelector('.mensaje.mal button')).toBeNull();
  });

  it('indica la carga y permite reintentar tras un error', async () => {
    const pendiente = new Subject<Usuario[]>();
    const { texto } = crear(pendiente);
    expect(texto()).toContain('Cargando los usuarios');

    TestBed.resetTestingModule();
    const { html, servicio, fixture } = crear(throwError(() => new Error()));
    expect(html.querySelector('[role="alert"]')?.textContent).toContain('No se han podido cargar');
    servicio.listar.mockReturnValue(of([LUCIA]));
    html.querySelector<HTMLButtonElement>('[role="alert"] button')!.click();
    fixture.detectChanges();
    expect(html.textContent).toContain('1 usuario');
  });
});
