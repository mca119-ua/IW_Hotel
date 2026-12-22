package es.ua.iw.hotel.modelo;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;

import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Usuario del sistema (cliente, recepcion o webmaster), con sus datos personales.
 *
 * <p>Al guardar solo se escriben las columnas cambiadas: asi, quien edita su perfil mientras el webmaster lo
 * desactiva o le cambia el rol no deshace ese cambio.</p>
 */
@Entity
@DynamicUpdate
@Table(name = "usuario")
public class Usuario {

    private static final String DOMINIO_ELIMINADO = "@anonimo.invalid";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(nullable = false, length = 120)
    private String apellidos;

    @Column(nullable = false, unique = true, length = 160)
    private String email;

    @Column(length = 25)
    private String telefono;

    @Column(name = "fecha_nacimiento")
    private LocalDate fechaNacimiento;

    @Column(length = 60)
    private String nacionalidad;

    @Column(name = "pais_residencia", length = 60)
    private String paisResidencia;

    @Column(name = "codigo_postal", length = 12)
    private String codigoPostal;

    @Column(length = 80)
    private String ciudad;

    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "rol_usuario")
    private Rol rol;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "estado_usuario")
    private EstadoUsuario estado;

    @Column(name = "email_confirmado", nullable = false)
    private boolean emailConfirmado;

    /** Envio de ofertas y novedades, desactivado por defecto (RF-32). */
    @Column(name = "acepta_boletin", nullable = false)
    private boolean aceptaBoletin;

    @Generated
    @Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
    private Instant creadoEn;

    protected Usuario() {
    }

    /** Crea una cuenta nueva de cliente pendiente de activar mediante enlace (CU-02, RF-21). */
    public static Usuario nuevoCliente(String nombre, String apellidos, String email, String telefono,
            LocalDate fechaNacimiento, String nacionalidad, String paisResidencia, String codigoPostal,
            String ciudad, boolean aceptaBoletin) {
        Usuario u = new Usuario();
        u.nombre = nombre.strip();
        u.apellidos = apellidos.strip();
        u.email = email.strip().toLowerCase(Locale.ROOT);
        u.telefono = telefono == null ? null : telefono.strip();
        u.fechaNacimiento = fechaNacimiento;
        u.nacionalidad = nacionalidad == null ? null : nacionalidad.strip();
        u.paisResidencia = paisResidencia == null ? null : paisResidencia.strip();
        u.codigoPostal = codigoPostal == null ? null : codigoPostal.strip();
        u.ciudad = ciudad == null ? null : ciudad.strip();
        u.rol = Rol.CLIENTE;
        u.estado = EstadoUsuario.PENDIENTE_ACTIVACION;
        u.emailConfirmado = false;
        u.aceptaBoletin = aceptaBoletin;
        return u;
    }

    /**
     * Guarda la contrasena elegida desde un enlace (CU-17): como el enlace llego a su correo, el correo
     * queda confirmado y, si la cuenta estaba pendiente, se activa. Una cuenta desactivada sigue igual.
     */
    public void fijarContrasena(String passwordHash) {
        this.passwordHash = passwordHash;
        this.emailConfirmado = true;
        if (estado == EstadoUsuario.PENDIENTE_ACTIVACION) {
            estado = EstadoUsuario.ACTIVO;
        }
    }

    /**
     * Elimina la cuenta (RF-34): borra los datos personales y la desactiva. La fila se conserva sin
     * nombre para que las reservas pasadas sigan teniendo cliente.
     */
    public void anonimizar() {
        nombre = "Cliente";
        apellidos = "eliminado";
        email = "eliminado-" + id + DOMINIO_ELIMINADO;
        telefono = null;
        fechaNacimiento = null;
        nacionalidad = null;
        paisResidencia = null;
        codigoPostal = null;
        ciudad = null;
        passwordHash = null;
        emailConfirmado = false;
        aceptaBoletin = false;
        estado = EstadoUsuario.DESACTIVADO;
    }

    /** Si la persona elimino su cuenta (RF-34): ya no quedan datos suyos y no se puede volver a activar. */
    public boolean isEliminado() {
        return email.endsWith(DOMINIO_ELIMINADO);
    }

    /** Cambia el correo, que queda sin confirmar hasta que se use un enlace enviado a el. */
    public void cambiarEmail(String nuevo) {
        email = nuevo.strip().toLowerCase(Locale.ROOT);
        emailConfirmado = false;
    }

    /** No puede iniciar sesion; sus datos y sus reservas se conservan (RF-28). */
    public void desactivar() {
        estado = EstadoUsuario.DESACTIVADO;
    }

    /** Vuelve a permitir el acceso. Si nunca eligio contrasena, queda pendiente de activar con un enlace. */
    public void reactivar() {
        estado = passwordHash == null ? EstadoUsuario.PENDIENTE_ACTIVACION : EstadoUsuario.ACTIVO;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getApellidos() {
        return apellidos;
    }

    public void setApellidos(String apellidos) {
        this.apellidos = apellidos;
    }

    public String getEmail() {
        return email;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public LocalDate getFechaNacimiento() {
        return fechaNacimiento;
    }

    public void setFechaNacimiento(LocalDate fechaNacimiento) {
        this.fechaNacimiento = fechaNacimiento;
    }

    public String getNacionalidad() {
        return nacionalidad;
    }

    public void setNacionalidad(String nacionalidad) {
        this.nacionalidad = nacionalidad;
    }

    public String getPaisResidencia() {
        return paisResidencia;
    }

    public void setPaisResidencia(String paisResidencia) {
        this.paisResidencia = paisResidencia;
    }

    public String getCodigoPostal() {
        return codigoPostal;
    }

    public void setCodigoPostal(String codigoPostal) {
        this.codigoPostal = codigoPostal;
    }

    public String getCiudad() {
        return ciudad;
    }

    public void setCiudad(String ciudad) {
        this.ciudad = ciudad;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Rol getRol() {
        return rol;
    }

    public void setRol(Rol rol) {
        this.rol = rol;
    }

    public EstadoUsuario getEstado() {
        return estado;
    }

    public boolean isEmailConfirmado() {
        return emailConfirmado;
    }

    public boolean isAceptaBoletin() {
        return aceptaBoletin;
    }

    public void setAceptaBoletin(boolean aceptaBoletin) {
        this.aceptaBoletin = aceptaBoletin;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }
}
