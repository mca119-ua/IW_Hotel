package es.ua.iw.hotel.reservas;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import es.ua.iw.hotel.correo.ServicioCorreo;

/** Envia al cliente el correo de confirmacion (RF-24), de cambio de fechas (CU-15) o de cancelacion (RF-25) cuando la reserva ya esta guardada. */
@Component
public class CorreoReservas {

    private final ServicioCorreo correo;

    public CorreoReservas(ServicioCorreo correo) {
        this.correo = correo;
    }

    @TransactionalEventListener
    public void alGuardar(AvisoReserva aviso) {
        switch (aviso.tipo()) {
            case CONFIRMADA -> correo.enviarConfirmacionReserva(aviso.email(), aviso.nombre(), aviso.datos());
            case MODIFICADA -> correo.enviarModificacionReserva(aviso.email(), aviso.nombre(), aviso.datos());
            case CANCELADA -> correo.enviarCancelacionReserva(aviso.email(), aviso.nombre(), aviso.datos());
        }
    }
}
