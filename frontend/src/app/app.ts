import { Component, VERSION, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { RouterOutlet } from '@angular/router';
import { catchError, map, of } from 'rxjs';
import { Hola, HolaService } from './hola.service';

type Estado = { tipo: 'cargando' } | { tipo: 'ok'; datos: Hola } | { tipo: 'error' };

@Component({
  imports: [RouterOutlet],
  selector: 'app-root',
  styleUrl: './app.scss',
  templateUrl: './app.html',
})
export class App {
  protected readonly angular = VERSION.full;

  protected readonly estado = toSignal(
    inject(HolaService)
      .hola()
      .pipe(
        map((datos): Estado => ({ tipo: 'ok', datos })),
        catchError(() => of<Estado>({ tipo: 'error' })),
      ),
    { initialValue: { tipo: 'cargando' } as Estado },
  );
}
