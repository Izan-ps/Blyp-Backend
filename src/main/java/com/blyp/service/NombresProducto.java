package com.blyp.service;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Compara nombres de producto como lo haría una persona: «Huevos» y «huevo», «Yogures» y «Yogur»
 * o «Atún» y «atun» son lo mismo. Así un ticket, una foto o un escaneo suman al producto que ya
 * tienes en vez de crear otro casi igual.
 */
public final class NombresProducto {

    private static final Pattern TILDES = Pattern.compile("\\p{M}+");
    private static final Pattern NO_LETRAS = Pattern.compile("[^a-z0-9ñ ]");
    private static final Pattern ESPACIOS = Pattern.compile("\\s+");

    private NombresProducto() {}

    /** Forma base para comparar: minúsculas, sin tildes y cada palabra en singular. */
    public static String clave(String nombre) {
        if (nombre == null) return "";
        String s = nombre.trim().toLowerCase(Locale.ROOT).replace('ñ', '\u0001');
        s = TILDES.matcher(Normalizer.normalize(s, Normalizer.Form.NFD)).replaceAll("").replace('\u0001', 'ñ');
        s = ESPACIOS.matcher(NO_LETRAS.matcher(s).replaceAll(" ")).replaceAll(" ").trim();
        if (s.isEmpty()) return s;
        StringBuilder sb = new StringBuilder();
        for (String palabra : s.split(" ")) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(singular(palabra));
        }
        return sb.toString();
    }

    /** Singular aproximado del español, suficiente para nombres de comida. */
    static String singular(String p) {
        if (p.length() <= 3) return p;
        if (p.endsWith("ces")) return p.substring(0, p.length() - 3) + "z";      // nueces → nuez
        if (p.endsWith("es")) {
            char antes = p.charAt(p.length() - 3);
            if ("rlndjy".indexOf(antes) >= 0) return p.substring(0, p.length() - 2); // yogures → yogur, limones → limon
        }
        if (p.endsWith("s") && !p.endsWith("ss")) return p.substring(0, p.length() - 1); // huevos → huevo, tomates → tomate
        return p;
    }

    public static boolean iguales(String a, String b) {
        String ca = clave(a);
        return !ca.isEmpty() && ca.equals(clave(b));
    }
}
