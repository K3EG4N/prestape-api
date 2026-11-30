package com.prestape.service;

import com.prestape.dto.CustomUserDetails;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.prestape.constants.UserConstants;
import com.prestape.config.ReportProperties;
import com.prestape.dto.request.me.ChangePasswordRequest;
import com.prestape.dto.request.me.UpdateProfileRequest;
import com.prestape.dto.request.person.create.CreatePersonRequest;
import com.prestape.dto.response.PersonSummaryResponse;
import com.prestape.dto.request.user.create.CreateUserRequest;
import com.prestape.dto.response.MeResponse;
import com.prestape.dto.request.user.update.UpdateUserRequest;
import com.prestape.exception.custom.BusinessException;
import com.prestape.exception.custom.ConflictException;
import com.prestape.exception.custom.ResourceNotFoundException;
import com.prestape.security.Roles;
import com.prestape.repository.RoleRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.prestape.dto.common.PageResponse;
import com.prestape.dto.common.PaginationRequest;
import com.prestape.dto.request.user.list.UserFilterRequest;
import com.prestape.dto.response.UserListResponse;
import com.prestape.entity.Person;
import com.prestape.entity.Role;
import com.prestape.entity.User;
import com.prestape.repository.PersonRepository;
import com.prestape.repository.UserRepository;
import com.prestape.specifications.UserSpecifications;

/**
 * Gestión de cuentas de usuario y de la sesión propia.
 *
 * <p>Reglas de autorización a nivel de dominio (además de las reglas por URL de
 * {@link com.prestape.security.SecurityConfig}):</p>
 * <ul>
 *   <li>Nadie puede asignar el rol {@code ADMIN} al crear una cuenta.</li>
 *   <li>Un supervisor no puede modificar a un administrador.</li>
 *   <li>No se puede suspender la propia cuenta ni a un administrador.</li>
 * </ul>
 */
@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final PersonRepository personRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final PersonService personService;
    private final ReportProperties reportProperties;

    public UserService(
            UserRepository userRepository,
            PersonRepository personRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            PersonService personService,
            ReportProperties reportProperties
    ) {
        this.userRepository = userRepository;
        this.personRepository = personRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.personService = personService;
        this.reportProperties = reportProperties;
    }

    /**
     * Lista usuarios paginados con búsqueda por texto, rol y estado.
     *
     * @param pagination página (desde 1), tamaño y búsqueda
     * @param filter roles y estados
     * @return página de usuarios con su perfil
     */
    @Transactional(readOnly = true)
    public PageResponse<UserListResponse> list(PaginationRequest pagination, UserFilterRequest filter) {
        Page<User> users = userRepository.findAll(
                buildSpecification(pagination.search(), filter), pagination.toPageable(UserConstants.DEFAULT_SORT));

        Map<Long, Person> peopleByUserId = findPeopleByUserId(users.map(User::getId).toList());

        return PageResponse.from(users.map(u -> UserListResponse.from(u, peopleByUserId.get(u.getId()))));
    }

    /**
     * Obtiene todos los usuarios filtrados para el reporte Excel.
     *
     * <p>Rechaza la exportación si el resultado supera {@code app.report.max-rows}
     * ({@code REPORT_MAX_ROWS}) para no generar archivos que agoten la memoria.</p>
     *
     * @param search texto de búsqueda opcional
     * @param filter roles y estados
     * @return usuarios a exportar
     */
    @Transactional(readOnly = true)
    public List<UserListResponse> listForExport(String search, UserFilterRequest filter) {
        Specification<User> spec = buildSpecification(search, filter);

        int maxRows = reportProperties.maxRows();
        if (userRepository.count(spec) > maxRows) {
            throw new BusinessException(
                    "La exportación supera las " + maxRows + " filas. Aplica más filtros");
        }

        List<User> users = userRepository.findAll(spec, UserConstants.DEFAULT_SORT);
        Map<Long, Person> peopleByUserId = findPeopleByUserId(users.stream().map(User::getId).toList());

        return users.stream()
                .map(u -> UserListResponse.from(u, peopleByUserId.get(u.getId())))
                .toList();
    }

    private Map<Long, Person> findPeopleByUserId(List<Long> userIds) {
        return personRepository.findByUserIdInAndDeletedAtIsNull(userIds).stream()
                .collect(Collectors.toMap(p -> p.getUser().getId(), Function.identity()));
    }

    private Specification<User> buildSpecification(String search, UserFilterRequest filter) {
        Specification<User> spec = Specification.unrestricted();

        if (StringUtils.hasText(search)) {
            spec = spec.and(UserSpecifications.matchesSearch(search.trim()));
        }

        List<String> roles = filter.roles().stream()
                .filter(StringUtils::hasText)
                .map(r -> r.trim().toUpperCase())
                .toList();
        if (!roles.isEmpty()) {
            spec = spec.and(UserSpecifications.hasAnyRole(roles));
        }

        if (filter.createdFrom() != null) {
            spec = spec.and(UserSpecifications.createdFrom(filter.createdFrom()));
        }
        if (filter.createdTo() != null) {
            spec = spec.and(UserSpecifications.createdBefore(filter.createdTo()));
        }

        if (!filter.statuses().isEmpty()) {
            spec = spec.and(UserSpecifications.hasAnyStatus(filter.statuses()));
        }

        return spec;
    }

    /**
     * Crea una cuenta con su perfil personal en una sola transacción.
     *
     * @param request credenciales, rol (distinto de {@code ADMIN}) y datos personales
     */
    @Transactional
    public void create(CreateUserRequest request) {
        if (!request.password().equals(request.confirmPassword())) {
            throw new BusinessException("Las contraseñas no coinciden");
        }

        if (userRepository.existsByEmail(request.email())) {
            throw new ConflictException("El email ya está registrado");
        }

        Role role = roleRepository.findById(request.role())
                .orElseThrow(() -> new BusinessException("El rol no existe"));

        if (Roles.ADMIN.equalsIgnoreCase(role.getName())) {
            throw new BusinessException("No se puede asignar el rol de administrador al crear un usuario");
        }

        User newUser = new User(null, request.email(), passwordEncoder.encode(request.password()));
        newUser.setRoles(new HashSet<>(Set.of(role)));

        User saved = userRepository.save(newUser);
        personService.createForUser(saved, request.person());
        log.info("Usuario creado: userId={}, role={}", saved.getId(), role.getName());
    }

    /**
     * Actualiza el email y el perfil de un usuario.
     *
     * @param id usuario a modificar
     * @param request nuevos datos
     * @param currentUser quien realiza el cambio; si el objetivo es admin, debe ser admin
     */
    @Transactional
    public void update(Long id, UpdateUserRequest request, CustomUserDetails currentUser) {
        User user = findUser(id);

        // A01: un supervisor no puede modificar la cuenta de un administrador.
        if (isAdmin(user) && !hasAuthority(currentUser, "ROLE_" + Roles.ADMIN)) {
            throw new AccessDeniedException("No tienes permisos para modificar a un administrador");
        }

        Person person = personService.findActiveByUserId(id)
                .orElseThrow(() -> new BusinessException(
                        "El usuario no tiene un perfil registrado. Complete el perfil antes de editarlo"));

        if (userRepository.existsByEmailAndIdNot(request.email(), id)) {
            throw new ConflictException("El email ya está registrado");
        }

        user.setEmail(request.email());
        personService.update(person, request.person());
        log.info("Usuario actualizado: userId={}", id);
    }

    /**
     * Suspende una cuenta. Un usuario suspendido conserva el acceso de lectura
     * (ver {@link com.prestape.security.SuspendedAccountFilter}).
     *
     * @param id usuario a suspender
     * @param currentUserId quien suspende; no puede ser el mismo usuario
     */
    @Transactional
    public void suspend(Long id, Long currentUserId) {
        if (id.equals(currentUserId)) {
            throw new BusinessException("No puedes suspender tu propia cuenta");
        }

        User user = findUser(id);

        if (user.getRoles().stream().anyMatch(r -> Roles.ADMIN.equalsIgnoreCase(r.getName()))) {
            throw new BusinessException("No se puede suspender a un administrador");
        }

        if (user.isSuspended()) {
            throw new ConflictException("El usuario ya está suspendido");
        }

        user.suspend();
        log.info("Usuario suspendido: userId={}, por userId={}", id, currentUserId);
    }

    /**
     * Reactiva una cuenta suspendida.
     *
     * @param id usuario a reactivar
     */
    @Transactional
    public void reactivate(Long id) {
        User user = findUser(id);

        if (!user.isSuspended()) {
            throw new ConflictException("El usuario no está suspendido");
        }

        user.reactivate();
        log.info("Usuario reactivado: userId={}", id);
    }

    /**
     * Devuelve la cuenta y el perfil del usuario autenticado.
     *
     * @param userId identificador tomado del token
     * @return datos de la sesión; el perfil es {@code null} si aún no se completó
     */
    @Transactional(readOnly = true)
    public MeResponse getMe(Long userId) {
        User user = findUser(userId);
        Person person = personService.findActiveByUserId(userId).orElse(null);
        return MeResponse.from(user, person);
    }

    /**
     * Registra el perfil personal obligatorio de una cuenta recién creada.
     *
     * @param userId identificador tomado del token
     * @param request datos personales; el DNI debe ser único
     */
    @Transactional
    public void completeProfile(Long userId, CreatePersonRequest request) {
        personService.createForUser(findUser(userId), request);
        log.info("Perfil completado: userId={}", userId);
    }

    @Transactional(readOnly = true)
    public PersonSummaryResponse getMyProfile(Long userId) {
        return PersonSummaryResponse.from(findMyPerson(userId));
    }

    @Transactional
    public void updateMyProfile(Long userId, UpdateProfileRequest request) {
        personService.updateOwn(findMyPerson(userId), request);
        log.info("Perfil actualizado por el usuario: userId={}", userId);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = findUser(userId);

        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new BusinessException("La contraseña actual es incorrecta");
        }
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new BusinessException("Las contraseñas no coinciden");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw new BusinessException("La nueva contraseña debe ser distinta a la actual");
        }

        user.changePassword(passwordEncoder.encode(request.newPassword()));
        log.info("Contraseña actualizada: userId={}", userId);
    }

    private Person findMyPerson(Long userId) {
        return personService.findActiveByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Aún no completas tu perfil"));
    }

    private static boolean isAdmin(User user) {
        return user.getRoles().stream().anyMatch(r -> Roles.ADMIN.equalsIgnoreCase(r.getName()));
    }

    private static boolean hasAuthority(CustomUserDetails user, String authority) {
        return user != null && user.getAuthorities().stream().anyMatch(a -> authority.equals(a.getAuthority()));
    }

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
    }
}
