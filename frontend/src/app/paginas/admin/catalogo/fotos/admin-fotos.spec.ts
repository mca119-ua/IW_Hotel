import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { Foto, Habitacion, Instalacion, Sala } from '../../../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../../../catalogo/catalogo.service';
import { AdminFotos } from './admin-fotos';

const PISCINA: Instalacion = {
  id: 2,
  nombre: 'Piscina exterior',
  descripcion: 'Piscina con solárium.',
  horario: '10:00 – 20:00',
  acceso: 'PUBLICO',
  orden: 1,
  activa: true,
  fotos: [],
};
const HABITACION: Habitacion = {
  id: 15,
  numero: 210,
  planta: 2,
  tipo: {
    id: 1,
    nombre: 'Doble vista mar',
    descripcion: '',
    tarifas: { baja: 75, media: 95, alta: 125 },
  },
  plazas: 2,
  vistas: 'Mar',
  superficieM2: 28,
  activa: true,
  fotos: [],
};
const SALA: Sala = {
  id: 41,
  nombre: 'Sala Poniente',
  aforo: 40,
  descripcion: 'Luz natural',
  superficieM2: 60,
  activa: true,
  equipamiento: ['Proyector'],
  servicios: [],
  tarifas: { baja: 30, media: 40, alta: 50 },
  fotos: [],
};
const FOTO: Foto = {
  id: 12,
  url: '/api/v1/fotos/12/imagen',
  tipo: 'image/jpeg',
  tamanoBytes: 245113,
  orden: 0,
  principal: true,
};

describe('AdminFotos', () => {
  function crear(sobre: Record<string, unknown> = {}) {
    const catalogo = {
      instalaciones: vi.fn(() => of([PISCINA])),
      habitaciones: vi.fn(() => of([HABITACION])),
      salas: vi.fn(() => of([SALA])),
      fotosInstalacion: vi.fn(() => of([FOTO])),
      fotosEspacio: vi.fn(() => of([])),
      subirFotoInstalacion: vi.fn(() => of(FOTO)),
      subirFotoEspacio: vi.fn(() => of(FOTO)),
      actualizarFoto: vi.fn(() => of(FOTO)),
      borrarFoto: vi.fn(() => of(undefined)),
      ...sobre,
    };
    TestBed.configureTestingModule({
      providers: [{ provide: CatalogoService, useValue: catalogo }],
    });
    const fixture = TestBed.createComponent(AdminFotos);
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;
    const interno = fixture.componentInstance as unknown as Record<string, unknown>;
    const boton = (texto: string) =>
      [...html.querySelectorAll<HTMLButtonElement>('button')].find((b) =>
        b.textContent?.trim().startsWith(texto),
      )!;
    return { fixture, html, catalogo, interno, boton };
  }

  it('carga instalaciones, espacios y las fotos del primer elemento', () => {
    const { html, catalogo } = crear();
    expect(catalogo.instalaciones).toHaveBeenCalledWith(true);
    expect(catalogo.habitaciones).toHaveBeenCalledWith({ incluirInactivas: true });
    expect(catalogo.salas).toHaveBeenCalledWith({ incluirInactivas: true });
    expect(catalogo.fotosInstalacion).toHaveBeenCalledWith(2);
    expect(html.querySelector('.galeria img')?.getAttribute('src')).toBe('/api/v1/fotos/12/imagen');
    expect(html.querySelector('.galeria')?.textContent).toContain('Principal');
    expect(html.querySelector('.galeria')?.textContent).toContain('239 KB');
  });

  it('cambia a las fotos de una habitación al cambiar el tipo', () => {
    const { fixture, html, catalogo, interno } = crear();
    (interno['cambiarTipo'] as (tipo: string) => void)('habitacion');
    fixture.detectChanges();

    expect(catalogo.fotosEspacio).toHaveBeenCalledWith(15);
    expect(html.querySelector('#foto-destino')).not.toBeNull();
    expect(html.textContent).toContain('Habitación 210');
  });

  it('valida tipo, tamaño y orden antes de subir', () => {
    const { fixture, html, catalogo, interno, boton } = crear();
    interno['archivo'] = new File(['no es una imagen'], 'foto.txt', { type: 'text/plain' });
    interno['ordenSubida'] = -1;
    boton('Subir foto').click();
    fixture.detectChanges();

    expect(catalogo.subirFotoInstalacion).not.toHaveBeenCalled();
    expect(html.querySelector('#foto-fichero-error')?.textContent).toContain('JPEG, PNG o WebP');
    expect(html.querySelector('#foto-orden-error')?.textContent).toContain('cero');

    const grande = new File([new Uint8Array([1])], 'grande.jpg', { type: 'image/jpeg' });
    Object.defineProperty(grande, 'size', { value: 6 * 1024 * 1024 });
    interno['archivo'] = grande;
    interno['ordenSubida'] = 0;
    boton('Subir foto').click();
    fixture.detectChanges();
    expect(html.querySelector('#foto-fichero-error')?.textContent).toContain('5 MB');
  });

  it('previsualiza el fichero elegido y lo sube con orden y principal', () => {
    const crearUrl = vi.fn(() => 'blob:foto');
    const revocarUrl = vi.fn();
    const descriptorCrear = Object.getOwnPropertyDescriptor(URL, 'createObjectURL');
    const descriptorRevocar = Object.getOwnPropertyDescriptor(URL, 'revokeObjectURL');
    Object.defineProperty(URL, 'createObjectURL', {
      configurable: true,
      writable: true,
      value: crearUrl,
    });
    Object.defineProperty(URL, 'revokeObjectURL', {
      configurable: true,
      writable: true,
      value: revocarUrl,
    });
    try {
      const { fixture, html, catalogo, interno, boton } = crear();
      const fichero = new File([new Uint8Array([1, 2, 3])], 'foto.jpg', {
        type: 'image/jpeg',
      });
      (interno['elegirArchivo'] as (e: Event) => void)({
        target: { files: [fichero] },
      } as unknown as Event);
      fixture.detectChanges();

      expect(crearUrl).toHaveBeenCalledWith(fichero);
      expect(html.querySelector('.vista-previa img')?.getAttribute('src')).toBe('blob:foto');

      interno['ordenSubida'] = 2;
      interno['principalSubida'] = true;
      boton('Subir foto').click();
      fixture.detectChanges();

      expect(catalogo.subirFotoInstalacion).toHaveBeenCalledWith(2, fichero, {
        orden: 2,
        principal: true,
      });
      expect(revocarUrl).toHaveBeenCalledWith('blob:foto');
      expect(html.querySelector('[role="status"]')?.textContent).toContain('subida');
      expect(html.querySelector('.vista-previa')).toBeNull();
    } finally {
      if (descriptorCrear) {
        Object.defineProperty(URL, 'createObjectURL', descriptorCrear);
      } else {
        delete (URL as unknown as Record<string, unknown>)['createObjectURL'];
      }
      if (descriptorRevocar) {
        Object.defineProperty(URL, 'revokeObjectURL', descriptorRevocar);
      } else {
        delete (URL as unknown as Record<string, unknown>)['revokeObjectURL'];
      }
    }
  });

  it('muestra el error del backend (tipo o tamaño) sin perder el formulario', () => {
    const { fixture, html, interno, boton } = crear({
      subirFotoInstalacion: vi.fn(() =>
        throwError(
          () =>
            new HttpErrorResponse({
              status: 415,
              error: {
                detail: 'El fichero no es una imagen admitida: sube una imagen JPEG, PNG o WebP.',
              },
            }),
        ),
      ),
    });
    const fichero = new File([new Uint8Array([1])], 'foto.jpg', { type: 'image/jpeg' });
    interno['archivo'] = fichero;
    interno['ordenSubida'] = 1;
    interno['principalSubida'] = true;
    boton('Subir foto').click();
    fixture.detectChanges();

    expect(html.querySelector('[role="alert"]')?.textContent).toContain(
      'no es una imagen admitida',
    );
    expect(interno['archivo']).toBe(fichero);
    expect(interno['ordenSubida']).toBe(1);
    expect(interno['principalSubida']).toBe(true);
  });

  it('edita el orden y la foto principal', () => {
    const { fixture, catalogo, interno, boton } = crear();
    boton('Editar').click();
    fixture.detectChanges();
    interno['ordenEdicion'] = 3;
    interno['principalEdicion'] = false;
    boton('Guardar').click();
    fixture.detectChanges();

    expect(catalogo.actualizarFoto).toHaveBeenCalledWith(12, {
      orden: 3,
      principal: false,
    });
  });

  it('pide confirmación y borra una foto', () => {
    const { fixture, html, catalogo, boton } = crear();
    boton('Borrar').click();
    fixture.detectChanges();
    expect(catalogo.borrarFoto).not.toHaveBeenCalled();
    boton('Confirmar borrado').click();
    fixture.detectChanges();

    expect(catalogo.borrarFoto).toHaveBeenCalledWith(12);
    expect(html.querySelector('[role="status"]')?.textContent).toContain('eliminada');
  });
});
