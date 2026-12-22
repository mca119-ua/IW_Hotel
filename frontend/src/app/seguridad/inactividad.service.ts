import { HttpClient } from '@angular/common/http';
import {
  DOCUMENT,
  DestroyRef,
  Injectable,
  InjectionToken,
  computed,
  effect,
  inject,
  signal,
  untracked,
} from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';
import { filter } from 'rxjs';
import { AuthService } from './auth.service';

/** Segundos antes del cierre en los que se avisa (RNF-06: un minuto). */
export const AVISO_INACTIVIDAD_SEGUNDOS = new InjectionToken<number>('AVISO_INACTIVIDAD_SEGUNDOS', {
  factory: () => 60,
});

/** Petición ligera con token que cuenta como actividad en el servidor. */
export const API_ACTIVIDAD = '/api/v1/auth/yo';

/** Eventos que cuentan como actividad del usuario. */
const EVENTOS_ACTIVIDAD = ['mousedown', 'mousemove', 'keydown', 'wheel', 'scroll', 'touchstart'];

/**
 * El servidor guarda la actividad con un minuto de precisión, así que se le avisa como mucho una
 * vez por minuto y se cierra la sesión un minuto antes de lo que la cerraría él: así la web nunca
 * cree abierta una sesión que el servidor ya ha cerrado.
 */
const PRECISION_SERVIDOR_MS = 60_000;

/**
 * Cierre de la sesión por inactividad (RNF-06, CU-03). Solo actúa con la sesión iniciada y sin
 * «Recordarme 30 días»: el tiempo máximo lo da la API (`sesion.inactividadMaximaSegundos`, que se
 * configura en el backend con HOTEL_SESION_INACTIVIDAD). Un minuto antes del cierre muestra el
 * aviso «¿Sigues ahí?»; al llegar a cero cierra la sesión y lleva al inicio de sesión, que después
 * devuelve al usuario a la página donde estaba.
 */
@Injectable({ providedIn: 'root' })
export class InactividadService {
  private readonly auth = inject(AuthService);
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly documento = inject(DOCUMENT);
  private readonly avisoMs = inject(AVISO_INACTIVIDAD_SEGUNDOS) * 1000;

  /** Última vez que se avisó al servidor de que el usuario sigue activo (ms). */
  private readonly ultimaActividad = signal(Date.now());
  private readonly ahora = signal(Date.now());
  private reloj?: ReturnType<typeof setInterval>;
  private cerrando = false;

  /** Tiempo sin actividad tras el que se cierra la sesión (ms), o null si no aplica. */
  private readonly limiteMs = computed(() => {
    const sesion = this.auth.sesion();
    const segundos = sesion?.inactividadMaximaSegundos;
    return sesion && !sesion.recordar && segundos ? segundos * 1000 - PRECISION_SERVIDOR_MS : null;
  });

  /** Segundos que faltan para cerrar la sesión, o null si no se vigila la inactividad. */
  readonly segundosRestantes = computed(() => {
    const limite = this.limiteMs();
    if (limite === null) {
      return null;
    }
    const restante = this.ultimaActividad() + limite - this.ahora();
    return Math.max(0, Math.ceil(restante / 1000));
  });

  /** Si se debe mostrar el aviso «¿Sigues ahí?». */
  readonly avisoVisible = computed(() => {
    const restantes = this.segundosRestantes();
    return restantes !== null && restantes * 1000 <= this.avisoMs;
  });

  private readonly alActuar = () => this.registrarActividad();

  constructor() {
    // Se vuelve a empezar con cada sesión nueva, no solo al pasar de «sin sesión» a «con sesión».
    effect(() => {
      this.auth.sesion();
      const vigilar = this.limiteMs() !== null;
      untracked(() => (vigilar ? this.iniciar() : this.detener()));
    });

    const navegaciones = this.router.events
      .pipe(filter((evento) => evento instanceof NavigationEnd))
      .subscribe(() => this.registrarActividad());

    inject(DestroyRef).onDestroy(() => {
      navegaciones.unsubscribe();
      this.detener();
    });
  }

  /** «Seguir conectado»: renueva la sesión en el servidor y oculta el aviso. */
  seguirConectado(): void {
    this.avisarAlServidor();
  }

  /** «Cerrar sesión» desde el aviso, o fin de la cuenta atrás. */
  cerrarSesion(): void {
    if (this.cerrando) {
      return;
    }
    this.cerrando = true;
    const url = this.router.url;
    const volver = url.startsWith('/iniciar-sesion') ? undefined : url;
    this.detener();
    this.auth.cerrarSesion().subscribe(() => {
      this.cerrando = false;
      void this.router.navigate(['/iniciar-sesion'], {
        queryParams: { motivo: 'inactividad', volver },
      });
    });
  }

  private iniciar(): void {
    this.detener();
    // Al iniciar sesión el servidor ya cuenta la actividad: no hace falta avisarle.
    this.ultimaActividad.set(Date.now());
    this.ahora.set(Date.now());
    for (const evento of EVENTOS_ACTIVIDAD) {
      this.documento.addEventListener(evento, this.alActuar, { capture: true, passive: true });
    }
    this.reloj = setInterval(() => this.comprobar(), 1000);
  }

  private detener(): void {
    for (const evento of EVENTOS_ACTIVIDAD) {
      this.documento.removeEventListener(evento, this.alActuar, { capture: true });
    }
    clearInterval(this.reloj);
    this.reloj = undefined;
  }

  private comprobar(): void {
    this.ahora.set(Date.now());
    if (this.segundosRestantes() === 0) {
      this.cerrarSesion();
    }
  }

  /** Actividad del usuario. Con el aviso a la vista no cuenta: hay que responderlo. */
  private registrarActividad(): void {
    if (this.limiteMs() === null || this.avisoVisible()) {
      return;
    }
    if (Date.now() - this.ultimaActividad() >= PRECISION_SERVIDOR_MS) {
      this.avisarAlServidor();
    }
  }

  private avisarAlServidor(): void {
    this.ultimaActividad.set(Date.now());
    this.ahora.set(Date.now());
    // Si la sesión ya no vale, el interceptor la olvida y lleva al inicio de sesión.
    this.http.get(API_ACTIVIDAD).subscribe({ error: () => undefined });
  }
}
