package com.prestape.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import com.prestape.dto.CustomUserDetails;
import com.prestape.dto.common.ApiResponse;
import com.prestape.dto.common.PageResponse;
import com.prestape.dto.common.PaginationRequest;
import com.prestape.dto.common.SelectOption;
import com.prestape.dto.request.loan.create.CreateLoanRequest;
import com.prestape.dto.request.loan.list.LoanFilterRequest;
import com.prestape.dto.request.loan.pickup.RegisterPickupRequest;
import com.prestape.dto.request.loan.returns.RegisterReturnRequest;
import com.prestape.dto.response.LoanEquipmentOption;
import com.prestape.dto.response.LoanKitOption;
import com.prestape.dto.response.LoanListResponse;
import com.prestape.report.LoanExcelReport;
import com.prestape.dto.response.LoanRulesResponse;
import com.prestape.service.LoanService;

import jakarta.validation.Valid;

/**
 * Ciclo de vida de los préstamos ({@code /api/loans}).
 *
 * <p>Flujo: registro ({@code PENDING_PICKUP}) → recojo ({@code ACTIVE}) → devolución ({@code RETURNED}),
 * o cancelación ({@code CANCELLED}) manual o automática si no se recoge a tiempo.</p>
 *
 * <p>Los estudiantes y docentes sólo ven, crean y cancelan sus propios préstamos; los roles de gestión
 * ven todos, registran a nombre de otros y confirman recojos y devoluciones.</p>
 */
@RestController
@RequestMapping("/api/loans")
public class LoanController {

    private final LoanService loanService;
    private final LoanExcelReport loanExcelReport;

    public LoanController(LoanService loanService, LoanExcelReport loanExcelReport) {
        this.loanService = loanService;
        this.loanExcelReport = loanExcelReport;
    }

    /**
     * Lista préstamos paginados. Para usuarios sin rol de gestión se filtra
     * automáticamente por solicitante, por lo que nunca ven préstamos ajenos.
     *
     * @param pagination página (desde 1), tamaño y texto de búsqueda
     * @param filter filtros por estado y fechas
     * @param currentUser usuario autenticado
     * @return página de préstamos visibles para el usuario
     */
    @GetMapping
    public ApiResponse<PageResponse<LoanListResponse>> list(
            @Valid @ModelAttribute PaginationRequest pagination,
            @Valid @ModelAttribute LoanFilterRequest filter,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        return ApiResponse.ok(loanService.list(pagination, filter, currentUser));
    }


    /**
     * Exporta los préstamos filtrados a Excel (XLSX). Requiere rol {@code ADMIN} o {@code SUPERVISOR}.
     *
     * @param search texto de búsqueda opcional
     * @param filter filtros por estado y fechas
     * @return archivo XLSX
     */
    @GetMapping("/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) String search, @Valid @ModelAttribute LoanFilterRequest filter) {
        return loanExcelReport.generate(loanService.listForExport(search, filter)).toResponse();
    }
      
    /**
     * Devuelve las reglas vigentes (horario, anticipación, duración, tolerancia)
     * y los límites que aplican al usuario actual.
     *
     * @param currentUser usuario autenticado
     * @return reglas de préstamo; los roles de gestión no tienen límites
     */
    @GetMapping("/rules")
    public ApiResponse<LoanRulesResponse> rules(@AuthenticationPrincipal CustomUserDetails currentUser) {
        return ApiResponse.ok(loanService.rules(currentUser));
    }

    /**
     * Lista los usuarios que pueden ser solicitantes. Requiere rol {@code ADMIN} o {@code SUPERVISOR}.
     *
     * @return usuarios activos con perfil completo
     */
    @GetMapping("/options/requesters")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
    public ApiResponse<List<SelectOption>> requesterOptions() {
        return ApiResponse.ok(loanService.requesterOptions());
    }

    /**
     * Lista los equipos sueltos disponibles para prestar.
     *
     * @param search texto de búsqueda opcional
     * @return hasta un máximo de equipos disponibles y no dañados
     */
    @GetMapping("/options/equipments")
    public ApiResponse<List<LoanEquipmentOption>> equipmentOptions(@RequestParam(required = false) String search) {
        return ApiResponse.ok(loanService.equipmentOptions(search));
    }

    /**
     * Lista los kits disponibles para prestar.
     *
     * @return kits con disponibilidad {@code AVAILABLE}
     */
    @GetMapping("/options/kits")
    public ApiResponse<List<LoanKitOption>> kitOptions() {
        return ApiResponse.ok(loanService.kitOptions());
    }

    /**
     * Registra un préstamo y reserva sus equipos.
     *
     * <p>Valida horario de atención, anticipación mínima (salvo gestión), duración máxima y los límites
     * por rol. Si quien registra no es de gestión, el solicitante es siempre el propio usuario y se
     * ignora {@code requesterId}.</p>
     *
     * @param request equipos y/o kit, fechas programadas y observaciones
     * @param currentUser usuario autenticado
     */
    @PostMapping
    public ApiResponse<Void> create(
            @Valid @RequestBody CreateLoanRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        loanService.create(request, currentUser);
        return ApiResponse.success("Préstamo registrado correctamente");
    }

    /**
     * Confirma la entrega de los equipos. Requiere rol {@code ADMIN} o {@code SUPERVISOR}.
     *
     * <p>Sólo para préstamos pendientes y dentro del plazo de recojo; no permite entregar equipos dañados.</p>
     *
     * @param id identificador del préstamo
     * @param request condición de cada equipo al entregarlo
     * @param currentUser responsable de la entrega
     */
    @PutMapping("/{id}/pickup")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
    public ApiResponse<Void> registerPickup(
            @PathVariable Long id,
            @Valid @RequestBody RegisterPickupRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        loanService.registerPickup(id, request, currentUser);
        return ApiResponse.success("Recojo registrado correctamente");
    }

    /**
     * Registra la devolución, libera los equipos y marca el préstamo como tardío
     * si se excedió la tolerancia. Requiere rol {@code ADMIN} o {@code SUPERVISOR}.
     *
     * @param id identificador del préstamo
     * @param request condición de cada equipo al recibirlo
     * @param currentUser responsable de la recepción
     */
    @PutMapping("/{id}/return")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
    public ApiResponse<Void> registerReturn(
            @PathVariable Long id,
            @Valid @RequestBody RegisterReturnRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        loanService.registerReturn(id, request, currentUser);
        return ApiResponse.success("Devolución registrada correctamente");
    }

    /**
     * Cancela un préstamo pendiente de recojo y libera sus equipos.
     *
     * <p>Un usuario sin rol de gestión sólo puede cancelar sus propios préstamos; uno ajeno responde
     * 404, igual que uno inexistente, para no revelar qué identificadores existen.</p>
     *
     * @param id identificador del préstamo
     * @param currentUser usuario autenticado
     */
    @PutMapping("/{id}/cancel")
    public ApiResponse<Void> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        loanService.cancel(id, currentUser);
        return ApiResponse.success("Préstamo cancelado correctamente");
    }
}
