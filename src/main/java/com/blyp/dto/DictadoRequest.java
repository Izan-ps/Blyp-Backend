package com.blyp.dto;

import jakarta.validation.constraints.Size;

/** Lo que tiene en casa: una grabación (data URL de audio) o el texto escrito. Basta con uno de los dos. */
public class DictadoRequest {

    @Size(max = 21_000_000, message = "La grabación es demasiado larga. Prueba en dos partes.")
    private String audioBase64;

    @Size(max = 3000, message = "El texto es demasiado largo (máximo 3000 caracteres).")
    private String texto;

    public String getAudioBase64() { return audioBase64; }
    public void setAudioBase64(String audioBase64) { this.audioBase64 = audioBase64; }
    public String getTexto() { return texto; }
    public void setTexto(String texto) { this.texto = texto; }
}
