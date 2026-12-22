package es.ua.iw.hotel.modelo;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Mensaje enviado desde el formulario de contacto del escaparate (RF-30). */
@Entity
@Table(name = "mensaje_contacto")
public class MensajeContacto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(nullable = false, length = 160)
    private String email;

    @Column(nullable = false, length = 2000)
    private String mensaje;

    @Column(name = "enviado_en", nullable = false)
    private Instant enviadoEn;

    protected MensajeContacto() {
    }

    public MensajeContacto(String nombre, String email, String mensaje, Instant enviadoEn) {
        this.nombre = nombre;
        this.email = email;
        this.mensaje = mensaje;
        this.enviadoEn = enviadoEn;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getEmail() {
        return email;
    }

    public String getMensaje() {
        return mensaje;
    }

    public Instant getEnviadoEn() {
        return enviadoEn;
    }
}
