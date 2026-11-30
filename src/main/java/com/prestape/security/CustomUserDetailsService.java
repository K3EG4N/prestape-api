package com.prestape.security;

import com.prestape.dto.CustomUserDetails;
import com.prestape.repository.UserRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Carga los usuarios para Spring Security a partir del email.
 */
@Service
public class CustomUserDetailsService implements UserDetailsService {
    private final UserRepository _userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        _userRepository = userRepository;
    }

    /**
     * Busca el usuario por email y arma sus autoridades ({@code ROLE_<NOMBRE>}),
     * estado de suspensión y si completó el perfil.
     *
     * @param email email del usuario
     * @return detalles del usuario
     * @throws UsernameNotFoundException si no existe
     */
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        com.prestape.entity.User user = _userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));

        var authorities = user.getRoles().stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role.getName().toUpperCase()))
                .toList();

        return new CustomUserDetails(
                user.getId(),
                user.getEmail(),
                user.getPassword(),
                authorities,
                user.isSuspended(),
                user.isProfileCompleted());
    }
}