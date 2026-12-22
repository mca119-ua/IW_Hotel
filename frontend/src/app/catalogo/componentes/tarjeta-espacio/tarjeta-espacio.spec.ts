import { ComponentFixture, TestBed } from '@angular/core/testing';
import { TarjetaEspacio } from './tarjeta-espacio';

describe('TarjetaEspacio', () => {
  async function crear(): Promise<ComponentFixture<TarjetaEspacio>> {
    await TestBed.configureTestingModule({ imports: [TarjetaEspacio] }).compileComponents();
    return TestBed.createComponent(TarjetaEspacio);
  }

  it('muestra la foto, el título, las etiquetas y el precio', async () => {
    const fixture = await crear();
    fixture.componentRef.setInput('titulo', 'Doble vista mar');
    fixture.componentRef.setInput('foto', '/api/v1/fotos/12/imagen');
    fixture.componentRef.setInput('etiquetas', ['2 plazas', 'Mar']);
    fixture.componentRef.setInput('precio', 'Desde 95,00 €');
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('img')?.getAttribute('src')).toBe('/api/v1/fotos/12/imagen');
    expect(el.querySelector('h3')?.textContent).toContain('Doble vista mar');
    expect(el.textContent).toContain('2 plazas');
    expect(el.textContent).toContain('95');
  });

  it('usa la foto por defecto si no hay', async () => {
    const fixture = await crear();
    fixture.componentRef.setInput('titulo', 'Sala Poniente');
    fixture.detectChanges();

    const img = (fixture.nativeElement as HTMLElement).querySelector('img');
    expect(img?.getAttribute('src')).toBe('img/sin-foto.svg');
  });
});
