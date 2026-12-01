import { Component, VERSION, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { catchError, map, of } from 'rxjs';
import { Hola, HolaService } from '../../hola.service';

type Respuesta = { tipo: 'cargando' } | { tipo: 'ok'; datos: Hola } | { tipo: 'error' };

/** «Hola mundo» del entorno: comprueba frontend, backend y base de datos. */
@Component({
  selector: 'app-estado',
  styleUrl: './estado.scss',
  templateUrl: './estado.html',
})
export class Estado {
  protected readonly angular = VERSION.full;

  protected readonly estado = toSignal(
    inject(HolaService)
      .hola()
      .pipe(
        map((datos): Respuesta => ({ tipo: 'ok', datos })),
        catchError(() => of<Respuesta>({ tipo: 'error' })),
      ),
    { initialValue: { tipo: 'cargando' } as Respuesta },
  );
}
