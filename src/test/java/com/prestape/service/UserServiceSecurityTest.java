package com.prestape.service;

import static com.prestape.support.TestFixtures.ADMIN;
import static com.prestape.support.TestFixtures.SUPERVISOR;
import static com.prestape.support.TestFixtures.principal;
import static com.prestape.support.TestFixtures.role;
import static com.prestape.support.TestFixtures.user;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.prestape.config.ReportProperties;
import com.prestape.dto.request.user.update.UpdateUserRequest;
import com.prestape.entity.User;
import com.prestape.repository.PersonRepository;
import com.prestape.repository.RoleRepository;
import com.prestape.repository.UserRepository;

@DisplayName("Seguridad: control de acceso al editar usuarios")
class UserServiceSecurityTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final PersonService personService = mock(PersonService.class);
    private final UserService service = new UserService(userRepository, mock(PersonRepository.class),
            mock(RoleRepository.class), mock(PasswordEncoder.class), personService, mock(ReportProperties.class));

    @Test
    @DisplayName("Un supervisor no puede modificar a un administrador")
    void supervisorCannotEditAdmin() {
        User admin = user(1L, role(1L, ADMIN));
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> service.update(1L, mock(UpdateUserRequest.class), principal(2L, SUPERVISOR)))
                .isInstanceOf(AccessDeniedException.class);

        verify(personService, never()).update(any(), any());
    }
}
