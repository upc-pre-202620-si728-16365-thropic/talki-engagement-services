package com.thropic.talki.gamification.infrastructure.i18n;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Locale;

/**
 * Textos de error de la API: inglés por defecto y español cuando el cliente lo pide con
 * {@code Accept-Language} (es, es-419, es-PE...). El campo {@code code} no se traduce.
 */
public final class ApiMessages {

    public static final String TOKEN_REQUIRED_EN = "A valid token is required";
    public static final String TOKEN_REQUIRED_ES = "Se requiere un token válido";

    private ApiMessages() {
    }

    /** {@code true} si la primera preferencia de idioma del cliente es español. */
    public static boolean prefersSpanish(String acceptLanguage) {
        if (acceptLanguage == null) {
            return false;
        }
        String first = acceptLanguage.split(",", 2)[0].trim().toLowerCase(Locale.ROOT);
        return first.equals("es") || first.startsWith("es-") || first.startsWith("es;");
    }

    public static String localized(HttpServletRequest request, String english, String spanish) {
        return prefersSpanish(request.getHeader("Accept-Language")) ? spanish : english;
    }

    public static String tokenRequired(HttpServletRequest request) {
        return localized(request, TOKEN_REQUIRED_EN, TOKEN_REQUIRED_ES);
    }
}
