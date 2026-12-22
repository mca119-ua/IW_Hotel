import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { EstadoCarga } from '../../../catalogo/componentes/estado-carga/estado-carga';
import { EstadoError } from '../../../catalogo/componentes/estado-error/estado-error';
import { errorAdmin } from '../../../catalogo/formato-admin';
import { hoyISO } from '../../../catalogo/formato';
import { AuthService } from '../../../seguridad/auth.service';
import { EstadoUsuario, Rol } from '../../../seguridad/auth.modelos';
import { PeticionUsuario, Usuario } from '../../../usuarios/usuarios.modelos';
import { UsuariosService } from '../../../usuarios/usuarios.service';

/** Usuarios por página, como en el mockup 5. */
export const POR_PAGINA = 20;

const TELEFONO = /^\+?[0-9 ()-]{6,25}$/;
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export const ROLES: { valor: Rol; texto: string; plural: string; permisos: string }[] = [
  {
    valor: 'CLIENTE',
    texto: 'Cliente',
    plural: 'Clientes',
    permisos: 'Puede reservar y gestionar sus reservas y su perfil.',
  },
  {
    valor: 'RECEPCION',
    texto: 'Recepción',
    plural: 'Recepción',
    permisos:
      'Puede reservar, crear clientes, bloquear espacios y registrar cobros. No ve informes ni el mantenimiento.',
  },
  {
    valor: 'WEBMASTER',
    texto: 'Webmaster',
    plural: 'Webmaster',
    permisos: 'Tiene todos los permisos: recepción, mantenimiento, usuarios e informes.',
  },
];

const ESTADOS: Record<EstadoUsuario, string> = {
  ACTIVO: 'Activa',
  PENDIENTE_ACTIVACION: 'Pendiente de activar',
  DESACTIVADO: 'Desactivada',
};

/** Datos del formulario: cadenas, vacías mientras no se rellenan. */
interface FormularioUsuario {
  nombre: string;
  apellidos: string;
  email: string;
  rol: Rol;
  telefono: string;
  fechaNacimiento: string;
  nacionalidad: string;
  paisResidencia: string;
  codigoPostal: string;
  ciudad: string;
}

const VACIO: FormularioUsuario = {
  nombre: '',
  apellidos: '',
  email: '',
  rol: 'CLIENTE',
  telefono: '',
  fechaNacimiento: '',
  nacionalidad: '',
  paisResidencia: '',
  codigoPostal: '',
  ciudad: '',
};

type Accion = 'desactivar' | 'borrar';

/**
 * Mantenimiento de usuarios (CU-11, RF-08, RF-28; mockup 5, pantalla 8). Nadie elige la contraseña
 * de otra persona: se le envía un enlace. Solo se ofrece lo que la API permite con cada cuenta.
 */
@Component({
  selector: 'app-usuarios-admin',
  imports: [FormsModule, RouterLink, EstadoCarga, EstadoError],
  templateUrl: './usuarios-admin.html',
  styleUrl: './usuarios-admin.scss',
})
export class UsuariosAdmin implements OnInit {
  private readonly servicio = inject(UsuariosService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly yo = inject(AuthService).usuario;

  protected readonly roles = ROLES;
  protected readonly hoy = hoyISO();

  protected readonly usuarios = signal<Usuario[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal(false);

  // Filtros
  protected filtroRol: Rol | null = null;
  protected filtroEstado: EstadoUsuario | null = null;
  protected buscar = '';
  /** Lo que se buscó en la última carga, para el texto del vacío. */
  protected readonly buscado = signal('');

  protected readonly pagina = signal(1);
  protected readonly paginas = computed(() =>
    Math.max(1, Math.ceil(this.usuarios().length / POR_PAGINA)),
  );
  protected readonly visibles = computed(() =>
    this.usuarios().slice((this.pagina() - 1) * POR_PAGINA, this.pagina() * POR_PAGINA),
  );

  // Formulario: null = cerrado; 'nuevo' o el usuario que se edita
  protected readonly editando = signal<'nuevo' | Usuario | null>(null);
  protected form: FormularioUsuario = { ...VACIO };
  protected readonly enviando = signal(false);
  protected readonly errorForm = signal<string | null>(null);
  protected readonly errores = signal<Record<string, string>>({});

  protected readonly aviso = signal<string | null>(null);
  protected readonly errorAccion = signal<string | null>(null);
  protected readonly confirmando = signal<{ id: number; accion: Accion } | null>(null);
  /** Cuenta que no se ha podido borrar por tener historial: se ofrece desactivarla. */
  protected readonly ofrecerDesactivar = signal<number | null>(null);

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.error.set(false);
    const buscar = this.buscar.trim();
    this.servicio
      .listar({
        rol: this.filtroRol ?? undefined,
        estado: this.filtroEstado ?? undefined,
        buscar,
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (usuarios) => {
          this.usuarios.set(usuarios);
          this.buscado.set(buscar);
          this.pagina.set(1);
          this.cargando.set(false);
        },
        error: () => {
          this.error.set(true);
          this.cargando.set(false);
        },
      });
  }

  protected filtrarRol(rol: Rol | null): void {
    this.filtroRol = rol;
    this.cargar();
  }

  protected irA(pagina: number): void {
    this.pagina.set(Math.min(Math.max(1, pagina), this.paginas()));
  }

  // ---- Lo que se puede hacer con cada cuenta ----

  protected esYo(u: Usuario): boolean {
    return u.id === this.yo()?.id;
  }

  protected textoRol(rol: Rol): string {
    return ROLES.find((r) => r.valor === rol)!.texto;
  }

  protected permisos(rol: Rol): string {
    return ROLES.find((r) => r.valor === rol)!.permisos;
  }

  protected textoEstado(u: Usuario): string {
    return u.eliminado ? 'Cuenta eliminada' : ESTADOS[u.estado];
  }

  protected claseEstado(u: Usuario): string {
    if (u.eliminado || u.estado === 'DESACTIVADO') {
      return 'mal';
    }
    return u.estado === 'ACTIVO' ? 'ok' : 'aviso';
  }

  /** Texto del botón de enlace, o null si no se puede enviar. */
  protected textoEnlace(u: Usuario): string | null {
    if (u.eliminado || u.estado === 'DESACTIVADO') {
      return null;
    }
    return u.estado === 'PENDIENTE_ACTIVACION'
      ? 'Reenviar activación'
      : 'Enviar cambio de contraseña';
  }

  protected puedeDesactivar(u: Usuario): boolean {
    return !u.eliminado && !this.esYo(u) && u.estado !== 'DESACTIVADO';
  }

  protected puedeActivar(u: Usuario): boolean {
    return !u.eliminado && u.estado === 'DESACTIVADO';
  }

  protected puedeBorrar(u: Usuario): boolean {
    return !u.eliminado && !this.esYo(u);
  }

  protected nombre(u: Usuario): string {
    return `${u.nombre} ${u.apellidos}`;
  }

  // ---- Formulario ----

  protected nuevo(): void {
    this.abrir('nuevo', { ...VACIO, rol: this.filtroRol ?? 'CLIENTE' });
  }

  protected editar(u: Usuario): void {
    this.abrir(u, {
      nombre: u.nombre,
      apellidos: u.apellidos,
      email: u.email,
      rol: u.rol,
      telefono: u.telefono ?? '',
      fechaNacimiento: u.fechaNacimiento ?? '',
      nacionalidad: u.nacionalidad ?? '',
      paisResidencia: u.paisResidencia ?? '',
      codigoPostal: u.codigoPostal ?? '',
      ciudad: u.ciudad ?? '',
    });
  }

  private abrir(destino: 'nuevo' | Usuario, form: FormularioUsuario): void {
    this.form = form;
    this.editando.set(destino);
    this.errorForm.set(null);
    this.errores.set({});
    this.limpiarMensajes();
  }

  protected cancelar(): void {
    this.editando.set(null);
  }

  protected original(): Usuario | null {
    const e = this.editando();
    return e === null || e === 'nuevo' ? null : e;
  }

  /** El propio webmaster no puede quitarse el rol (la API respondería 409). */
  protected rolBloqueado(): boolean {
    const o = this.original();
    return o !== null && this.esYo(o);
  }

  protected cambiaRol(): boolean {
    const o = this.original();
    return o !== null && o.rol !== this.form.rol;
  }

  protected cambiaCorreo(): boolean {
    const o = this.original();
    return o !== null && o.email.toLowerCase() !== this.form.email.trim().toLowerCase();
  }

  /** Errores que se ven sin llamar a la API; el resto los valida el backend. */
  private validar(): Record<string, string> {
    const f = this.form;
    const errores: Record<string, string> = {};
    if (!f.nombre.trim()) {
      errores['nombre'] = 'Escribe el nombre.';
    }
    if (!f.apellidos.trim()) {
      errores['apellidos'] = 'Escribe los apellidos.';
    }
    if (!EMAIL.test(f.email.trim())) {
      errores['email'] = 'Escribe un correo válido, por ejemplo nombre@dominio.es.';
    }
    if (f.telefono.trim() && !TELEFONO.test(f.telefono.trim())) {
      errores['telefono'] =
        'Solo números, espacios, paréntesis o guiones, con + delante si hace falta.';
    }
    if (f.fechaNacimiento && f.fechaNacimiento >= this.hoy) {
      errores['fechaNacimiento'] = 'La fecha de nacimiento tiene que ser anterior a hoy.';
    }
    return errores;
  }

  protected guardar(): void {
    const errores = this.validar();
    this.errores.set(errores);
    if (Object.keys(errores).length > 0) {
      this.errorForm.set('Revisa los campos marcados.');
      return;
    }
    const f = this.form;
    // Se envían todos los campos que se ven: vacío borra el dato (la fecha, sin valor, no cambia)
    const peticion: PeticionUsuario = {
      nombre: f.nombre.trim(),
      apellidos: f.apellidos.trim(),
      email: f.email.trim(),
      rol: f.rol,
      telefono: f.telefono.trim(),
      fechaNacimiento: f.fechaNacimiento || null,
      nacionalidad: f.nacionalidad.trim(),
      paisResidencia: f.paisResidencia.trim(),
      codigoPostal: f.codigoPostal.trim(),
      ciudad: f.ciudad.trim(),
    };
    const original = this.original();
    const cambiaRol = this.cambiaRol();
    const cambiaCorreo = this.cambiaCorreo();
    this.enviando.set(true);
    this.errorForm.set(null);
    (original ? this.servicio.actualizar(original.id, peticion) : this.servicio.crear(peticion))
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (u) => {
          this.enviando.set(false);
          this.editando.set(null);
          this.aviso.set(
            original
              ? this.avisoCambios(u, cambiaRol, cambiaCorreo)
              : `Cuenta de ${this.nombre(u)} creada. Le hemos enviado un correo a ${u.email} para que elija su contraseña.`,
          );
          this.cargar();
        },
        error: (e: unknown) => {
          // El formulario se queda como está para poder corregirlo (RNF-09)
          const problema = errorAdmin(e, 'No se ha podido guardar el usuario.');
          this.errorForm.set(problema.mensaje);
          this.errores.set(problema.campos);
          this.enviando.set(false);
        },
      });
  }

  private avisoCambios(u: Usuario, cambiaRol: boolean, cambiaCorreo: boolean): string {
    let texto = `Datos de ${this.nombre(u)} guardados.`;
    if (cambiaRol) {
      texto += ' Se han cerrado sus sesiones: tendrá que volver a iniciar sesión.';
    }
    if (cambiaCorreo && u.estado === 'PENDIENTE_ACTIVACION') {
      texto += ` Le hemos enviado el enlace de activación a ${u.email}.`;
    } else if (cambiaCorreo) {
      texto += ' Los enlaces enviados al correo anterior ya no sirven.';
    }
    return texto;
  }

  // ---- Acciones de cada fila ----

  protected pedir(u: Usuario, accion: Accion): void {
    this.limpiarMensajes();
    this.confirmando.set({ id: u.id, accion });
  }

  protected confirmandoEn(u: Usuario, accion: Accion): boolean {
    const c = this.confirmando();
    return c !== null && c.id === u.id && c.accion === accion;
  }

  protected cancelarConfirmacion(): void {
    this.confirmando.set(null);
  }

  protected cambiarEstado(u: Usuario, estado: 'ACTIVO' | 'DESACTIVADO'): void {
    this.enviando.set(true);
    this.servicio
      .cambiarEstado(u.id, estado)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (nuevo) => {
          this.terminarAccion();
          this.aviso.set(
            estado === 'DESACTIVADO'
              ? `Cuenta de ${this.nombre(u)} desactivada: se han cerrado sus sesiones y no podrá iniciar sesión. Sus reservas se conservan.`
              : nuevo.estado === 'ACTIVO'
                ? `Cuenta de ${this.nombre(u)} activada: ya puede iniciar sesión.`
                : `${this.nombre(u)} nunca eligió contraseña: la cuenta queda pendiente de activar. Envíale el enlace.`,
          );
          this.cargar();
        },
        error: (e: unknown) => this.fallo(e, 'No se ha podido cambiar el estado de la cuenta.'),
      });
  }

  protected enviarEnlace(u: Usuario): void {
    this.limpiarMensajes();
    this.enviando.set(true);
    this.servicio
      .enviarEnlace(u.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.terminarAccion();
          this.aviso.set(
            u.estado === 'PENDIENTE_ACTIVACION'
              ? `Enlace de activación enviado a ${u.email}. Caduca en 24 horas; el anterior ya no sirve.`
              : `Enlace para cambiar la contraseña enviado a ${u.email}. Caduca en 15 minutos.`,
          );
        },
        error: (e: unknown) => this.fallo(e, 'No se ha podido enviar el enlace.'),
      });
  }

  protected borrar(u: Usuario): void {
    this.enviando.set(true);
    this.servicio
      .borrar(u.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.terminarAccion();
          this.aviso.set(`Cuenta de ${this.nombre(u)} borrada.`);
          this.cargar();
        },
        error: (e: unknown) => {
          this.fallo(e, 'No se ha podido borrar la cuenta.');
          // Con reservas o bloqueos no se borra (RF-28): se ofrece desactivarla
          if (e instanceof Object && 'status' in e && e.status === 409 && this.puedeDesactivar(u)) {
            this.ofrecerDesactivar.set(u.id);
          }
        },
      });
  }

  private terminarAccion(): void {
    this.enviando.set(false);
    this.confirmando.set(null);
    this.ofrecerDesactivar.set(null);
  }

  private fallo(e: unknown, porDefecto: string): void {
    this.terminarAccion();
    this.errorAccion.set(errorAdmin(e, porDefecto).mensaje);
  }

  private limpiarMensajes(): void {
    this.aviso.set(null);
    this.errorAccion.set(null);
    this.confirmando.set(null);
    this.ofrecerDesactivar.set(null);
  }
}
