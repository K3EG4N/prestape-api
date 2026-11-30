package com.prestape.security;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.prestape.constants.SecurityConstants;

/**
 * Bloqueo temporal por intentos fallidos de inicio de sesión, por email.
 *
 * <p>Tras 5 fallos el email queda bloqueado 15 minutos. Los fallos sin bloqueo caducan pasada esa
 * misma ventana y una tarea programada purga los registros vencidos. El estado vive en memoria:
 * con varias instancias habría que moverlo a un almacén compartido.</p>
 */
@Service
public class LoginAttemptService {
    private static final Logger log = LoggerFactory.getLogger(LoginAttemptService.class);
    private final Map<String, Attempts> attemptsByEmail = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttemptService() {
        this(Clock.systemUTC());
    }

    LoginAttemptService(Clock clock) {
        this.clock = clock;
    }

    /**
     * Indica si el email está bloqueado en este momento.
     *
     * @param email email (no distingue mayúsculas ni espacios)
     * @return {@code true} si debe rechazarse el intento
     */
    public boolean isBlocked(String email) {
        Attempts attempts = attemptsByEmail.get(key(email));
        if (attempts == null || attempts.lockedUntil() == null) {
            return false;
        }
        if (clock.instant().isAfter(attempts.lockedUntil())) {
            attemptsByEmail.remove(key(email));
            return false;
        }
        return true;
    }

    /**
     * Registra un intento fallido y bloquea el email al llegar al máximo.
     *
     * @param email email usado en el intento
     */
    public void loginFailed(String email) {
        Instant now = clock.instant();
        Attempts attempts = attemptsByEmail.merge(key(email), new Attempts(1, null, now),
                (current, ignored) -> current.isStale(now) ? new Attempts(1, null, now) : current.increment());

        if (attempts.count() >= SecurityConstants.MAX_LOGIN_ATTEMPTS && attempts.lockedUntil() == null) {
            attemptsByEmail.put(key(email), attempts.lock(clock.instant().plus(SecurityConstants.LOGIN_LOCK_DURATION)));
            log.warn("Cuenta bloqueada temporalmente por intentos fallidos: email={}", mask(key(email)));
        }
    }

    static String mask(String email) {
        int at = email.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }

    /**
     * Reinicia el contador tras un inicio de sesión correcto.
     *
     * @param email email autenticado
     */
    public void loginSucceeded(String email) {
        attemptsByEmail.remove(key(email));
    }

    private static String key(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    /** Purga periódica de registros vencidos para que el mapa no crezca sin límite. */
    @Scheduled(fixedDelay = 15, timeUnit = java.util.concurrent.TimeUnit.MINUTES)
    void purgeExpired() {
        Instant now = clock.instant();
        attemptsByEmail.values().removeIf(a -> a.isStale(now));
    }

    int trackedCount() {
        return attemptsByEmail.size();
    }

    private record Attempts(int count, Instant lockedUntil, Instant firstFailure) {
        Attempts increment() {
            return new Attempts(count + 1, lockedUntil, firstFailure);
        }

        Attempts lock(Instant until) {
            return new Attempts(count, until, firstFailure);
        }

        /** Sin bloqueo activo y el primer fallo ocurrió hace más que la ventana de bloqueo. */
        boolean isStale(Instant now) {
            if (lockedUntil != null) {
                return now.isAfter(lockedUntil);
            }
            return now.isAfter(firstFailure.plus(SecurityConstants.LOGIN_LOCK_DURATION));
        }
    }
}
