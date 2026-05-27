package com.blyp.dto;

import jakarta.validation.constraints.*;

public class ContactRequest {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100)
    private String nombre;

    @NotBlank(message = "El email es obligatorio")
    @Email(message = "Email no válido")
    @Size(max = 254)
    private String email;

    @NotBlank(message = "El asunto es obligatorio")
    @Size(max = 200)
    private String asunto;

    @NotBlank(message = "El mensaje es obligatorio")
    @Size(min = 20, max = 2000, message = "El mensaje debe tener entre 20 y 2000 caracteres")
    private String mensaje;

    public String getNombre()  { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getEmail()   { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getAsunto()  { return asunto; }
    public void setAsunto(String asunto) { this.asunto = asunto; }

    public String getMensaje() { return mensaje; }
    public void setMensaje(String mensaje) { this.mensaje = mensaje; }
}
