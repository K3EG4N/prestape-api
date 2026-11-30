package com.prestape.service;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.prestape.config.ReportProperties;
import com.prestape.constants.KitConstants;
import com.prestape.constants.LoanConstants;
import com.prestape.dto.CustomUserDetails;
import com.prestape.dto.common.PageResponse;
import com.prestape.dto.common.PaginationRequest;
import com.prestape.dto.common.SelectOption;
import com.prestape.dto.loan.LoanLimit;
import com.prestape.dto.loan.LoanRules;
import com.prestape.dto.request.loan.create.CreateLoanRequest;
import com.prestape.dto.request.loan.list.LoanFilterRequest;
import com.prestape.dto.request.loan.item.LoanItemConditionRequest;
import com.prestape.dto.request.loan.pickup.RegisterPickupRequest;
import com.prestape.dto.request.loan.returns.RegisterReturnRequest;
import com.prestape.dto.response.LoanEquipmentOption;
import com.prestape.dto.response.LoanKitOption;
import com.prestape.dto.response.LoanListResponse;
import com.prestape.dto.response.LoanRulesResponse;
import com.prestape.entity.Equipment;
import com.prestape.entity.Kit;
import com.prestape.entity.Loan;
import com.prestape.entity.LoanItem;
import com.prestape.entity.Person;
import com.prestape.entity.User;
import com.prestape.entity.enums.EquipmentAvailability;
import com.prestape.entity.enums.EquipmentCondition;
import com.prestape.entity.enums.KitAvailability;
import com.prestape.entity.enums.LoanStatus;
import com.prestape.exception.custom.BusinessException;
import com.prestape.exception.custom.ConflictException;
import com.prestape.exception.custom.ResourceNotFoundException;
import com.prestape.repository.EquipmentRepository;
import com.prestape.repository.KitRepository;
import com.prestape.repository.LoanRepository;
import com.prestape.repository.PersonRepository;
import com.prestape.repository.UserRepository;
import com.prestape.security.Roles;
import com.prestape.specifications.EquipmentSpecifications;
import com.prestape.specifications.LoanSpecifications;
import com.prestape.util.RandomCodeGenerator;
import com.prestape.util.TextUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Reglas de negocio de los préstamos de equipos.
 *
 * <h2>Estados</h2>
 * <pre>
 * PENDING_PICKUP ──recojo──▶ ACTIVE ──devolución──▶ RETURNED (a tiempo o tardío)
 *       │
 *       └──cancelación manual o automática──▶ CANCELLED
 * </pre>
 *
 * <h2>Reglas principales</h2>
 * <ul>
 *   <li>Recojo y devolución dentro del horario de atención y con duración máxima configurable.</li>
 *   <li>Anticipación mínima para estudiantes y docentes; los roles de gestión están exentos.</li>
 *   <li>Límite de equipos sueltos y de préstamos abiertos por rol; los equipos de un kit no cuentan
 *       para el límite de sueltos. {@code ADMIN} y {@code SUPERVISOR} no tienen límites.</li>
 *   <li>Sólo se prestan equipos disponibles y no dañados; al registrar el préstamo pasan a {@code LOANED}.</li>
 *   <li>Un préstamo no recogido dentro del plazo se cancela automáticamente
 *       ({@link com.prestape.scheduler.LoanAutoCancelJob}).</li>
 *   <li>Un usuario sin rol de gestión sólo ve, crea y cancela sus propios préstamos.</li>
 * </ul>
 */
@Service
public class LoanService {
    private static final Logger log = LoggerFactory.getLogger(LoanService.class);
    private static final Set<String> MANAGER_AUTHORITIES = Set.of("ROLE_" + Roles.ADMIN, "ROLE_" + Roles.SUPERVISOR);
    private final LoanRepository loanRepository;
    private final UserRepository userRepository;
    private final PersonRepository personRepository;
    private final EquipmentRepository equipmentRepository;
    private final KitRepository kitRepository;
    private final ReportProperties reportProperties;
    private final SettingsService settingsService;

    public LoanService(
            LoanRepository loanRepository,
            UserRepository userRepository,
            PersonRepository personRepository,
            EquipmentRepository equipmentRepository,
            KitRepository kitRepository,
            ReportProperties reportProperties,
            SettingsService settingsService
    ) {
        this.loanRepository = loanRepository;
        this.userRepository = userRepository;
        this.personRepository = personRepository;
        this.equipmentRepository = equipmentRepository;
        this.kitRepository = kitRepository;
        this.reportProperties = reportProperties;
        this.settingsService = settingsService;
    }

    /**
     * Lista préstamos paginados; para usuarios sin rol de gestión agrega siempre el filtro
     * por solicitante.
     *
     * @param pagination página (desde 1), tamaño y búsqueda
     * @param filter estados y rangos de fechas
     * @param currentUser usuario autenticado
     * @return página de préstamos visibles para el usuario
     */
    @Transactional(readOnly = true)
    public PageResponse<LoanListResponse> list(
            PaginationRequest pagination, LoanFilterRequest filter, CustomUserDetails currentUser) {
        Duration tolerance = settingsService.tolerance();
        Specification<Loan> spec = buildSpecification(pagination.search(), filter, tolerance);
        if (!isManager(currentUser)) {
            spec = spec.and(LoanSpecifications.requestedBy(currentUser.getId()));
        }

        Page<Loan> loans = loanRepository.findAll(spec, pagination.toPageable(LoanConstants.DEFAULT_SORT));
        Map<Long, Person> peopleByUserId = findPeopleByUserId(loans.getContent());

        return PageResponse.from(loans.map(loan -> LoanListResponse.from(loan, peopleByUserId, tolerance)));
    }

    /**
     * Combina las reglas generales con el límite que aplica al usuario.
     *
     * @param currentUser usuario autenticado
     * @return reglas vigentes; sin límites para roles de gestión
     */
    @Transactional(readOnly = true)
    public LoanRulesResponse rules(CustomUserDetails currentUser) {
        LoanRules rules = settingsService.loanRules();
        LoanLimit limit = isManager(currentUser)
                ? null
                : settingsService.limitFor(findUser(currentUser.getId())).orElse(null);
        return LoanRulesResponse.from(rules, limit);
    }

    /**
     * Obtiene todos los préstamos filtrados para el reporte Excel.
     *
     * <p>Rechaza la exportación si el resultado supera {@code app.report.max-rows}
     * ({@code REPORT_MAX_ROWS}) para no generar archivos que agoten la memoria.</p>
     *
     * @param search texto de búsqueda opcional
     * @param filter estados y rangos de fechas
     * @return préstamos a exportar
     */
    @Transactional(readOnly = true)
    public List<LoanListResponse> listForExport(String search, LoanFilterRequest filter) {
        Duration tolerance = settingsService.tolerance();
        Specification<Loan> spec = buildSpecification(search, filter, tolerance);

        int maxRows = reportProperties.maxRows();
        if (loanRepository.count(spec) > maxRows) {
            throw new BusinessException(
                    "La exportación supera las " + maxRows + " filas. Aplica más filtros");
        }

        List<Loan> loans = loanRepository.findAll(spec, LoanConstants.DEFAULT_SORT);
        Map<Long, Person> peopleByUserId = findPeopleByUserId(loans);

        return loans.stream()
                .map(loan -> LoanListResponse.from(loan, peopleByUserId, tolerance))
                .toList();
    }

    /**
     * Usuarios que pueden solicitar préstamos: activos y con perfil completo.
     *
     * @return opciones de solicitante
     */
    @Transactional(readOnly = true)
    public List<SelectOption> requesterOptions() {
        return personRepository.findLoanRequesters().stream()
                .map(person -> new SelectOption(person.getUser().getId(), person.getFullName(), person.getCode()))
                .toList();
    }

    /**
     * Equipos disponibles y no dañados para un nuevo préstamo, con un máximo de resultados.
     *
     * @param search texto de búsqueda opcional
     * @return equipos prestables
     */
    @Transactional(readOnly = true)
    public List<LoanEquipmentOption> equipmentOptions(String search) {
        Specification<Equipment> spec = EquipmentSpecifications.isLendable();
        if (StringUtils.hasText(search)) {
            spec = spec.and(EquipmentSpecifications.matchesSearch(search.trim()));
        }

        PageRequest page = PageRequest.of(0, LoanConstants.OPTIONS_LIMIT, LoanConstants.OPTIONS_SORT);
        return equipmentRepository.findAll(spec, page).stream()
                .map(LoanEquipmentOption::from)
                .toList();
    }

    /**
     * Kits con disponibilidad {@code AVAILABLE}.
     *
     * @return kits prestables
     */
    @Transactional(readOnly = true)
    public List<LoanKitOption> kitOptions() {
        return kitRepository.findAll(KitConstants.DEFAULT_SORT).stream()
                .filter(kit -> kit.getAvailability() == KitAvailability.AVAILABLE)
                .map(LoanKitOption::from)
                .toList();
    }

    /**
     * Registra un préstamo en estado {@code PENDING_PICKUP} y reserva sus equipos.
     *
     * <p>Si quien registra no es de gestión, el solicitante es él mismo aunque el cuerpo indique otro
     * {@code requesterId} (protección contra IDOR). El solicitante debe estar activo y con perfil completo.</p>
     *
     * @param request equipos y/o kit, fechas programadas y observaciones
     * @param currentUser usuario que registra
     */
    @Transactional
    public void create(CreateLoanRequest request, CustomUserDetails currentUser) {
        if (request.equipmentIds().isEmpty() && request.kitId() == null) {
            throw new BusinessException("Debe seleccionar al menos un equipo o un kit");
        }
        if (!request.scheduledReturnAt().isAfter(request.scheduledPickupAt())) {
            throw new BusinessException("La devolución debe ser posterior al recojo");
        }
        validateSchedule(request, settingsService.loanRules(), isManager(currentUser));

        User requester = findRequester(resolveRequesterId(request, currentUser));
        lockEquipments(request);
        validateLimits(requester, request.equipmentIds().size());

        Loan loan = new Loan();
        loan.setCode(RandomCodeGenerator.generateUnique(
                LoanConstants.CODE_PREFIX, LoanConstants.CODE_LENGTH, loanRepository::existsByCode));
        loan.setRequester(requester);
        loan.setRegisteredBy(findUser(currentUser.getId()));
        loan.setScheduledPickupAt(request.scheduledPickupAt());
        loan.setScheduledReturnAt(request.scheduledReturnAt());
        loan.setNotes(TextUtils.trimToNull(request.notes()));

        Kit kit = request.kitId() == null ? null : findLendableKit(request.kitId());
        loan.setKit(kit);

        List<Equipment> equipments = findLendableEquipments(request.equipmentIds(), kit);
        equipments.forEach(equipment -> {
            LoanItem item = new LoanItem();
            item.setEquipment(equipment);
            loan.addItem(item);
            equipment.setAvailability(EquipmentAvailability.LOANED);
        });

        Loan saved = loanRepository.save(loan);
        log.info("Préstamo registrado: loanId={}, code={}, items={}", saved.getId(), saved.getCode(), equipments.size());
    }

    /**
     * Cancela un préstamo pendiente de recojo y libera sus equipos.
     *
     * <p>Un préstamo ajeno se trata como inexistente (404) para usuarios sin rol de gestión.</p>
     *
     * @param loanId préstamo a cancelar
     * @param currentUser usuario autenticado
     */
    @Transactional
    public void cancel(Long loanId, CustomUserDetails currentUser) {
        Loan loan = loanRepository.findById(loanId)
                .filter(found -> isManager(currentUser) || found.getRequester().getId().equals(currentUser.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Préstamo no encontrado"));

        if (loan.getStatus() != LoanStatus.PENDING_PICKUP) {
            throw new BusinessException("Solo se pueden cancelar préstamos pendientes de recojo");
        }

        markCancelled(loan, Instant.now());

        log.info("Préstamo cancelado: loanId={}, code={}, by={}", loan.getId(), loan.getCode(), currentUser.getId());
    }

    /**
     * Registra la entrega: el préstamo pasa a {@code ACTIVE} y se guarda la condición de
     * cada equipo. Falla si venció el plazo de recojo o si algún equipo está dañado.
     *
     * @param loanId préstamo pendiente
     * @param request condición de entrega por equipo (por defecto, la condición actual)
     * @param currentUser responsable de la entrega
     */
    @Transactional
    public void registerPickup(Long loanId, RegisterPickupRequest request, CustomUserDetails currentUser) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Préstamo no encontrado"));

        if (loan.getStatus() != LoanStatus.PENDING_PICKUP) {
            throw new BusinessException("Solo se puede registrar el recojo de préstamos pendientes");
        }
        Instant now = Instant.now();
        if (now.isAfter(loan.getScheduledPickupAt().plus(settingsService.loanRules().autoCancel()))) {
            throw new BusinessException("Venció el plazo de recojo; el préstamo se cancelará automáticamente");
        }

        request.items().stream()
                .filter(item -> item.condition() == EquipmentCondition.DAMAGED)
                .findFirst()
                .ifPresent(item -> {
                    throw new BusinessException("No se puede entregar un equipo dañado; retíralo del préstamo o cancélalo");
                });
        loan.getItems().forEach(item -> item.setPickupCondition(item.getEquipment().getCondition()));
        applyConditions(loan, request.items(), LoanItem::setPickupCondition);

        loan.setStatus(LoanStatus.ACTIVE);
        loan.setPickedUpAt(now);
        loan.setDeliveredBy(findUser(currentUser.getId()));

        log.info("Recojo registrado: loanId={}, code={}, by={}", loan.getId(), loan.getCode(), currentUser.getId());
    }

    /**
     * Registra la devolución: el préstamo pasa a {@code RETURNED}, los equipos vuelven a
     * estar disponibles y se marca como tardío si se excedió la tolerancia configurada.
     *
     * @param loanId préstamo en curso
     * @param request condición de devolución por equipo (por defecto, la de entrega)
     * @param currentUser responsable de la recepción
     */
    @Transactional
    public void registerReturn(Long loanId, RegisterReturnRequest request, CustomUserDetails currentUser) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Préstamo no encontrado"));

        if (loan.getStatus() != LoanStatus.ACTIVE) {
            throw new BusinessException("Solo se puede registrar la devolución de préstamos en curso");
        }

        loan.getItems().forEach(item -> item.setReturnCondition(item.getPickupCondition()));
        applyConditions(loan, request.items(), LoanItem::setReturnCondition);
        loan.getItems().stream()
                .map(LoanItem::getEquipment)
                .filter(equipment -> equipment.getAvailability() == EquipmentAvailability.LOANED)
                .forEach(Equipment::releaseFromLoan);

        Instant now = Instant.now();
        loan.setStatus(LoanStatus.RETURNED);
        loan.setReturnedAt(now);
        loan.setReturnedLate(loan.isPastDue(now, settingsService.tolerance()));
        loan.setReceivedBy(findUser(currentUser.getId()));

        log.info("Devolución registrada: loanId={}, code={}, late={}, by={}",
                loan.getId(), loan.getCode(), loan.isReturnedLate(), currentUser.getId());
    }

    /**
     * Cancela los préstamos pendientes cuyo recojo programado venció hace más que el plazo
     * de cancelación automática y libera sus equipos.
     *
     * @return cantidad de préstamos cancelados
     */
    @Transactional
    public int cancelExpiredPickups() {
        Instant now = Instant.now();
        Duration autoCancel = settingsService.loanRules().autoCancel();
        List<Loan> expired = loanRepository.findAllByStatusAndScheduledPickupAtBefore(
                LoanStatus.PENDING_PICKUP, now.minus(autoCancel));

        expired.forEach(loan -> {
            markCancelled(loan, now);
            log.info("Préstamo cancelado automáticamente: loanId={}, code={}", loan.getId(), loan.getCode());
        });
        return expired.size();
    }

    private void markCancelled(Loan loan, Instant cancelledAt) {
        loan.setStatus(LoanStatus.CANCELLED);
        loan.setCancelledAt(cancelledAt);
        loan.getItems().stream()
                .map(LoanItem::getEquipment)
                .filter(equipment -> equipment.getAvailability() == EquipmentAvailability.LOANED)
                .forEach(Equipment::releaseFromLoan);
    }

    private void validateSchedule(CreateLoanRequest request, LoanRules rules, boolean manager) {
        Instant pickupAt = request.scheduledPickupAt();
        Instant returnAt = request.scheduledReturnAt();

        if (!manager && pickupAt.isBefore(Instant.now().plus(rules.minAdvance()))) {
            throw new BusinessException("El recojo debe programarse con al menos "
                    + rules.minAdvance().toHours() + " h de anticipación");
        }
        if (Duration.between(pickupAt, returnAt).compareTo(rules.maxDuration()) > 0) {
            throw new BusinessException("El préstamo no puede durar más de "
                    + rules.maxDuration().toDays() + " días");
        }
        if (!rules.isWithinBusinessHours(pickupAt)) {
            throw new BusinessException("El recojo debe programarse dentro del horario de atención");
        }
        if (!rules.isWithinBusinessHours(returnAt)) {
            throw new BusinessException("La devolución debe programarse dentro del horario de atención");
        }
    }

    private void validateLimits(User requester, int looseEquipments) {
        settingsService.limitFor(requester).ifPresent(limit -> {
            if (looseEquipments > limit.maxEquipments()) {
                throw new BusinessException("El solicitante puede llevar como máximo "
                        + limit.maxEquipments() + " equipos sueltos; usa un kit para llevar más");
            }
            long openLoans = loanRepository.countByRequesterIdAndStatusIn(
                    requester.getId(), LoanConstants.OPEN_STATUSES);
            if (openLoans >= limit.maxActiveLoans()) {
                throw new BusinessException("El solicitante ya alcanzó el máximo de "
                        + limit.maxActiveLoans() + " préstamo(s) pendiente(s) o en curso para su rol");
            }
        });
    }

    private void applyConditions(
            Loan loan, List<LoanItemConditionRequest> conditions, BiConsumer<LoanItem, EquipmentCondition> setter) {
        Map<Long, LoanItem> itemsByEquipmentId = loan.getItems().stream()
                .collect(Collectors.toMap(item -> item.getEquipment().getId(), Function.identity()));

        conditions.forEach(request -> {
            LoanItem item = itemsByEquipmentId.get(request.equipmentId());
            if (item == null) {
                throw new BusinessException("Uno o más equipos no pertenecen al préstamo");
            }
            setter.accept(item, request.condition());
            item.getEquipment().setCondition(request.condition());
        });
    }

    private List<Equipment> findLendableEquipments(List<Long> equipmentIds, Kit kit) {
        Set<Long> ids = new HashSet<>(equipmentIds);
        List<Equipment> selected = equipmentRepository.findAllById(ids);

        if (selected.size() != ids.size()) {
            throw new ResourceNotFoundException("Uno o más equipos seleccionados no existen");
        }

        selected.stream()
                .filter(equipment -> !equipment.isLendable())
                .findFirst()
                .ifPresent(equipment -> {
                    throw new BusinessException("El equipo " + equipment.getName() + " no está disponible para préstamo");
                });

        if (kit == null) {
            return selected;
        }

        Set<Long> kitEquipmentIds = kit.getEquipments().stream()
                .map(Equipment::getId)
                .collect(Collectors.toSet());
        selected.stream()
                .filter(equipment -> kitEquipmentIds.contains(equipment.getId()))
                .findFirst()
                .ifPresent(equipment -> {
                    throw new ConflictException(
                            "El equipo " + equipment.getName() + " ya está incluido en el kit " + kit.getName());
                });

        return Stream.concat(selected.stream(), kit.getEquipments().stream()).toList();
    }

    private Kit findLendableKit(Long kitId) {
        Kit kit = kitRepository.findById(kitId)
                .orElseThrow(() -> new ResourceNotFoundException("Kit no encontrado"));

        if (kit.getAvailability() != KitAvailability.AVAILABLE) {
            throw new BusinessException("El kit " + kit.getName() + " no está disponible para préstamo");
        }
        return kit;
    }

    private Long resolveRequesterId(CreateLoanRequest request, CustomUserDetails currentUser) {
        if (!isManager(currentUser)) {
            return currentUser.getId();
        }
        if (request.requesterId() == null) {
            throw new BusinessException("Seleccione al solicitante");
        }
        return request.requesterId();
    }

    /**
     * Bloquea (SELECT ... FOR UPDATE) los equipos del préstamo antes de validar su disponibilidad,
     * para que dos registros simultáneos no puedan tomar el mismo equipo. Se bloquean en orden de id
     * para evitar interbloqueos entre transacciones.
     */
    private void lockEquipments(CreateLoanRequest request) {
        Set<Long> ids = new TreeSet<>(request.equipmentIds());
        if (request.kitId() != null) {
            ids.addAll(kitRepository.findEquipmentIds(request.kitId()));
        }
        if (!ids.isEmpty()) {
            equipmentRepository.lockAllById(ids);
        }
    }

    private User findRequester(Long requesterId) {
        User requester = userRepository.lockById(requesterId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));

        if (requester.isSuspended()) {
            throw new BusinessException("El solicitante está suspendido");
        }
        if (!requester.isProfileCompleted()) {
            throw new BusinessException("El solicitante aún no completa su perfil");
        }
        return requester;
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
    }

    private Specification<Loan> buildSpecification(String search, LoanFilterRequest filter, Duration tolerance) {
        Specification<Loan> spec = Specification.unrestricted();

        if (StringUtils.hasText(search)) {
            spec = spec.and(LoanSpecifications.matchesSearch(search.trim()));
        }
        if (!filter.statuses().isEmpty()) {
            spec = spec.and(LoanSpecifications.hasAnyStatus(filter.statuses(), tolerance));
        }
        if (filter.pickupFrom() != null) {
            spec = spec.and(LoanSpecifications.scheduledPickupFrom(filter.pickupFrom()));
        }
        if (filter.pickupTo() != null) {
            spec = spec.and(LoanSpecifications.scheduledPickupBefore(filter.pickupTo()));
        }
        if (filter.returnFrom() != null) {
            spec = spec.and(LoanSpecifications.scheduledReturnFrom(filter.returnFrom()));
        }
        if (filter.returnTo() != null) {
            spec = spec.and(LoanSpecifications.scheduledReturnBefore(filter.returnTo()));
        }

        return spec;
    }

    private Map<Long, Person> findPeopleByUserId(List<Loan> loans) {
        Set<Long> userIds = loans.stream()
                .flatMap(loan -> Stream.of(loan.getRequester(), loan.getDeliveredBy(), loan.getReceivedBy(), loan.getRegisteredBy()))
                .filter(Objects::nonNull)
                .map(User::getId)
                .collect(Collectors.toSet());

        if (userIds.isEmpty()) {
            return Map.of();
        }
        return personRepository.findByUserIdInAndDeletedAtIsNull(userIds).stream()
                .collect(Collectors.toMap(p -> p.getUser().getId(), Function.identity()));
    }

    private static boolean isManager(CustomUserDetails user) {
        return user.getAuthorities().stream()
                .anyMatch(authority -> MANAGER_AUTHORITIES.contains(authority.getAuthority()));
    }
}
