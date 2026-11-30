package com.prestape.security;

/**
 * Nombres de los roles de gestión usados en las reglas de autorización.
 *
 * <p>Los roles de solicitante ({@code STUDENT}, {@code TEACHER}) se crean en la migración
 * {@code V18__seed_application_roles.sql}.</p>
 */
public final class Roles {
    public static final String ADMIN = "ADMIN";
    public static final String SUPERVISOR = "SUPERVISOR";

    private Roles() {
    }
}
