package com.prestape.constants;

import java.time.Duration;

public final class SecurityConstants {

    public static final int MAX_LOGIN_ATTEMPTS = 5;
    public static final Duration LOGIN_LOCK_DURATION = Duration.ofMinutes(15);

    public static final int MIN_PASSWORD_LENGTH = 8;
    public static final int MAX_PASSWORD_LENGTH = 72;
    /** Al menos una minúscula, una mayúscula y un número. */
    public static final String PASSWORD_PATTERN = "^(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9]).*$";
    public static final String PASSWORD_PATTERN_MESSAGE =
            "La contraseña debe incluir al menos una letra minúscula, una mayúscula y un número";
    public static final String PASSWORD_LENGTH_MESSAGE =
            "La contraseña debe tener entre 8 y 72 caracteres";

    public static final int AUTH_RATE_LIMIT_REQUESTS = 20;
    public static final Duration AUTH_RATE_LIMIT_WINDOW = Duration.ofMinutes(1);

    public static final String JWT_ISSUER = "prestape-api";

    private SecurityConstants() {
    }
}
