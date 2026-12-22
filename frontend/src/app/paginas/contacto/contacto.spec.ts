import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Contacto } from './contacto';

describe('Contacto', () => {
  async function crear(): Promise<{
    fixture: ComponentFixture<Contacto>;
    http: HttpTestingController;
  }> {
    await TestBed.configureTestingModule({
      imports: [Contacto],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();
    const fixture = TestBed.createComponent(Contacto);
    fixture.detectChanges();
    return { fixture, http: TestBed.inject(HttpTestingController) };
  }

  function rellenar(
    fixture: ComponentFixture<Contacto>,
    datos: { nombre: string; email: string; mensaje: string; privacidad: boolean },
  ): void {
    const el = fixture.nativeElement as HTMLElement;
    const nombre = el.querySelector<HTMLInputElement>('#nombre')!;
    nombre.value = datos.nombre;
    nombre.dispatchEvent(new Event('input'));
    const email = el.querySelector<HTMLInputElement>('#email')!;
    email.value = datos.email;
    email.dispatchEvent(new Event('input'));
    const mensaje = el.querySelector<HTMLTextAreaElement>('#mensaje')!;
    mensaje.value = datos.mensaje;
    mensaje.dispatchEvent(new Event('input'));
    const privacidad = el.querySelector<HTMLInputElement>('input[formControlName="privacidad"]')!;
    if (datos.privacidad !== privacidad.checked) {
      privacidad.click();
    }
    fixture.detectChanges();
  }

  const VALIDO = {
    nombre: 'Ana Ruiz',
    email: 'ana@example.com',
    mensaje: '¿Hay aparcamiento?',
    privacidad: true,
  };

  it('muestra la página con los datos del hotel y el formulario', async () => {
    const { fixture } = await crear();
    const texto = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(texto).toContain('Contacto');
    expect(texto).toContain('Calle Mayor, 25');
    expect(texto).toContain('Recepción');
  });

  it('no envía el mensaje sin aceptar la privacidad', async () => {
    const { fixture, http } = await crear();
    rellenar(fixture, { ...VALIDO, privacidad: false });

    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('button[type="submit"]')!
      .click();
    fixture.detectChanges();

    http.expectNone('/api/v1/contacto');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'Debes aceptar la política de privacidad',
    );
  });

  it('envía el mensaje y muestra la confirmación', async () => {
    const { fixture, http } = await crear();
    rellenar(fixture, VALIDO);

    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('button[type="submit"]')!
      .click();
    fixture.detectChanges();

    const peticion = http.expectOne('/api/v1/contacto');
    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.body).toEqual(VALIDO);
    peticion.flush({ id: 1, ...VALIDO, enviadoEn: '2026-12-08T10:00:00Z' });
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('¡Mensaje enviado!');
  });

  it('muestra un aviso si el servidor falla', async () => {
    const { fixture, http } = await crear();
    rellenar(fixture, VALIDO);

    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('button[type="submit"]')!
      .click();
    fixture.detectChanges();

    http.expectOne('/api/v1/contacto').flush('error', { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'No hemos podido enviar el mensaje',
    );
  });
});
