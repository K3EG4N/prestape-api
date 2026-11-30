package com.prestape.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.prestape.dto.common.ApiResponse;
import com.prestape.dto.common.PageResponse;
import com.prestape.dto.common.PaginationRequest;
import com.prestape.dto.request.kit.create.CreateKitRequest;
import com.prestape.dto.request.kit.list.KitFilterRequest;
import com.prestape.dto.request.kit.update.UpdateKitRequest;
import com.prestape.dto.response.KitListResponse;
import com.prestape.report.KitExcelReport;
import com.prestape.service.KitService;

import jakarta.validation.Valid;

/**
 * Kits de equipos que se prestan como una unidad ({@code /api/kits}).
 *
 * <p>Consulta abierta a usuarios autenticados; gestión restringida a {@code ADMIN} y {@code SUPERVISOR}.</p>
 */
@RestController
@RequestMapping("/api/kits")
public class KitController {

    private final KitService kitService;
    private final KitExcelReport kitExcelReport;

    public KitController(KitService kitService, KitExcelReport kitExcelReport) {
        this.kitService = kitService;
        this.kitExcelReport = kitExcelReport;
    }

    /**
     * Lista los kits paginados con sus equipos.
     *
     * @param pagination página (desde 1), tamaño y texto de búsqueda
     * @param filter filtros opcionales
     * @return página de kits
     */
    @GetMapping
    public ApiResponse<PageResponse<KitListResponse>> list(
            @Valid @ModelAttribute PaginationRequest pagination,
            @Valid @ModelAttribute KitFilterRequest filter) {
        return ApiResponse.ok(kitService.list(pagination, filter));
    }

    /**
     * Exporta los kits y sus equipos a Excel (XLSX). Requiere rol {@code ADMIN} o {@code SUPERVISOR}.
     *
     * @param search texto de búsqueda opcional
     * @param filter filtros opcionales
     * @return archivo XLSX
     */
    @GetMapping("/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) String search,
            @Valid @ModelAttribute KitFilterRequest filter) {
        return kitExcelReport.generate(kitService.listForExport(search, filter)).toResponse();
    }

    /**
     * Crea un kit con los equipos indicados. Requiere rol {@code ADMIN} o {@code SUPERVISOR}.
     *
     * @param request nombre y equipos; un equipo no puede pertenecer a dos kits
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
    public ApiResponse<Void> create(@Valid @RequestBody CreateKitRequest request) {
        kitService.create(request);
        return ApiResponse.success("Kit creado correctamente");
    }

    /**
     * Actualiza un kit y su composición. Requiere rol {@code ADMIN} o {@code SUPERVISOR}.
     *
     * @param id identificador del kit
     * @param request nuevos datos
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
    public ApiResponse<Void> update(@PathVariable Long id, @Valid @RequestBody UpdateKitRequest request) {
        kitService.update(id, request);
        return ApiResponse.success("Kit actualizado correctamente");
    }

    /**
     * Elimina un kit; sus equipos quedan como equipos sueltos. Requiere rol {@code ADMIN} o {@code SUPERVISOR}.
     *
     * @param id identificador del kit
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        kitService.delete(id);
        return ApiResponse.success("Kit eliminado correctamente");
    }
}
