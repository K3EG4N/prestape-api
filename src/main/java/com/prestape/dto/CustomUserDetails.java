package com.prestape.dto;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collection;

/**
 * Usuario autenticado disponible en los controladores con {@code @AuthenticationPrincipal}.
 *
 * <p>Extiende el usuario de Spring Security con el id, el estado de suspensión y si completó el perfil.</p>
 */
public class CustomUserDetails extends User {

    private final Long id;
    private final boolean suspended;
    private final boolean profileCompleted;

    public CustomUserDetails(Long id, String email, String password,
                             Collection<? extends GrantedAuthority> authorities) {
        this(id, email, password, authorities, false, false);
    }

    public CustomUserDetails(Long id, String email, String password,
                             Collection<? extends GrantedAuthority> authorities,
                             boolean suspended, boolean profileCompleted) {
        super(email, password, authorities);
        this.id = id;
        this.suspended = suspended;
        this.profileCompleted = profileCompleted;
    }

    /**
     * @return identificador del usuario
     */
    public Long getId() {
        return id;
    }

    /**
     * @return {@code true} si la cuenta está suspendida
     */
    public boolean isSuspended() {
        return suspended;
    }

    /**
     * @return {@code true} si ya registró su perfil personal
     */
    public boolean isProfileCompleted() {
        return profileCompleted;
    }
}
