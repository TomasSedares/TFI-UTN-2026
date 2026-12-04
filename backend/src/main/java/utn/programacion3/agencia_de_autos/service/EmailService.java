package utn.programacion3.agencia_de_autos.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Slf4j
@Service
public class EmailService {

    private static final Locale IDIOMA_ARGENTINA = Locale.forLanguageTag("es-AR");
    private static final DateTimeFormatter FORMATO_DIA =
            DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", IDIOMA_ARGENTINA);
    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final ObjectProvider<JavaMailSender> proveedorDeEnvioDeCorreo;
    private final String direccionRemitente;

    public EmailService(
            ObjectProvider<JavaMailSender> proveedorDeEnvioDeCorreo,
            @Value("${spring.mail.username:}") String direccionRemitente) {
        this.proveedorDeEnvioDeCorreo = proveedorDeEnvioDeCorreo;
        this.direccionRemitente = direccionRemitente;
    }

    // Se manda apenas el cliente envía su solicitud de visita
    @Async
    public void enviarSolicitudRecibida(String emailCliente, String nombreCliente) {
        enviar(emailCliente,
                "Recibimos tu solicitud de visita",
                "Hola " + nombreCliente + ",\n\n"
                        + "Su solicitud para visitar la agencia ha sido exitosa, "
                        + "espera respuesta de nuestros vendedores.");
    }

    // Se manda cuando el cliente pide un vehículo y paga la reserva o la seña
    @Async
    public void enviarSolicitudDeVehiculoRecibida(
            String emailCliente,
            String nombreCliente,
            String descripcionVehiculo,
            String descripcionPago) {
        enviar(emailCliente,
                "Recibimos tu solicitud de vehículo",
                "Hola " + nombreCliente + ",\n\n"
                        + "Su solicitud para visitar la agencia ha sido exitosa, "
                        + "espera respuesta de nuestros vendedores.\n\n"
                        + "Vehículo: " + descripcionVehiculo + "\n"
                        + "Pago registrado: " + descripcionPago);
    }

    // Se manda cuando un vendedor acepta la solicitud
    @Async
    public void enviarSolicitudAceptada(
            String emailCliente,
            String nombreCliente,
            String nombreVendedor,
            String emailVendedor,
            LocalDateTime fechaHora) {
        enviar(emailCliente,
                "Tu solicitud fue aceptada",
                "Hola " + nombreCliente + ",\n\n"
                        + "Su solicitud ha sido aceptada por " + nombreVendedor
                        + " para el día " + fechaHora.format(FORMATO_DIA)
                        + " a las " + fechaHora.format(FORMATO_HORA) + ". "
                        + "Ante cualquier consulta comuníquese al mail del vendedor: " + emailVendedor);
    }

    // Si el correo falla (o no está configurado) el sistema sigue funcionando, solo queda registrado en el log
    private void enviar(String destinatario, String asunto, String cuerpo) {
        JavaMailSender envioDeCorreo = proveedorDeEnvioDeCorreo.getIfAvailable();

        if (envioDeCorreo == null || direccionRemitente.isBlank()) {
            log.warn("No se envió el correo a {}: falta configurar MAIL_USERNAME y MAIL_PASSWORD", destinatario);
            return;
        }

        try {
            SimpleMailMessage mensaje = new SimpleMailMessage();
            mensaje.setFrom(direccionRemitente);
            mensaje.setTo(destinatario);
            mensaje.setSubject(asunto);
            mensaje.setText(cuerpo);
            envioDeCorreo.send(mensaje);
            log.info("Correo enviado a {}", destinatario);
        } catch (Exception excepcion) {
            log.error("No se pudo enviar el correo a {}: {}", destinatario, excepcion.getMessage());
        }
    }
}
