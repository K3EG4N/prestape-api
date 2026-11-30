package com.prestape.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import com.prestape.dto.CustomUserDetails;
import com.prestape.dto.common.ApiResponse;
import com.prestape.dto.common.PageResponse;
import com.prestape.dto.request.user.create.CreateUserRequest;
import com.prestape.dto.common.PaginationRequest;
import com.prestape.dto.request.user.list.UserFilterRequest;
import com.prestape.dto.request.user.update.UpdateUserRequest;
import com.prestape.dto.response.UserListResponse;
import com.prestape.report.UserExcelReport;
import com.prestape.service.UserService;

import jakarta.validation.Valid;

/**
 * Administración de cuentas de usuario ({@code /api/users}). Requiere rol {@code ADMIN} o {@code SUPERVISOR}.
 *
 * <p>Un supervisor no puede asignar el rol {@code ADMIN} ni modificar o suspender a un administrador.</p>
 */
@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
public class UserController {

    private final UserService userService;
    private final UserExcelReport userExcelReport;

    public UserController(UserService userService, UserExcelReport userExcelReport) {
        this.userService = userService;
        this.userExcelReport = userExcelReport;
    }

    /**
     * Lista usuarios paginados con filtros por rol y estado.
     *
     * @param pagination página (desde 1), tamaño y texto de búsqueda
     * @param filter filtros opcionales
     * @return página de usuarios con su perfil
     */
    @GetMapping
    public ApiResponse<PageResponse<UserListResponse>> list(
            @Valid @ModelAttribute PaginationRequest pagination,
            @Valid @ModelAttribute UserFilterRequest filter) {
        return ApiResponse.ok(userService.list(pagination, filter));
    }

    /**
     * Exporta los usuarios filtrados a Excel (XLSX).
     *
     * @param search texto de búsqueda opcional
     * @param filter filtros opcionales
     * @return archivo XLSX
     */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) String search,
            @Valid @ModelAttribute UserFilterRequest filter) {
        return userExcelReport.generate(userService.listForExport(search, filter)).toResponse();
    }

    /**
     * Crea una cuenta con su perfil personal. No permite asignar el rol {@code ADMIN}.
     *
     * @param request credenciales, rol y datos personales
     */
    @PostMapping
    public ApiResponse<Void> create(@Valid @RequestBody CreateUserRequest request) {
        userService.create(request);
        return ApiResponse.success("Usuario creado correctamente");
    }

    /**
     * Actualiza el email y los datos personales de un usuario.
     *
     * @param id identificador del usuario
     * @param request nuevos datos
     * @param currentUser usuario que realiza el cambio (se usa para impedir que un supervisor edite a un admin)
     */
    @PutMapping("/{id}")
    public ApiResponse<Void> update(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest request,
                                    @AuthenticationPrincipal CustomUserDetails currentUser) {
        userService.update(id, request, currentUser);
        return ApiResponse.success("Usuario actualizado correctamente");
    }

    /**
     * Suspende una cuenta: el usuario sólo podrá consultar información.
     * No se puede suspender la propia cuenta ni a un administrador.
     *
     * @param id identificador del usuario
     * @param currentUser usuario que suspende
     */
    @PutMapping("/{id}/suspend")
    public ApiResponse<Void> suspend(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails currentUser) {
        userService.suspend(id, currentUser.getId());
        return ApiResponse.success("Usuario suspendido correctamente");
    }

    /**
     * Reactiva una cuenta suspendida.
     *
     * @param id identificador del usuario
     */
    @PutMapping("/{id}/reactivate")
    public ApiResponse<Void> reactivate(@PathVariable Long id) {
        userService.reactivate(id);
        return ApiResponse.success("Usuario reactivado correctamente");
    }
}
