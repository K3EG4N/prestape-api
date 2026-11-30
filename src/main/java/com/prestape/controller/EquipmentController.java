package com.prestape.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.prestape.dto.common.ApiResponse;
import com.prestape.dto.common.PageResponse;
import com.prestape.dto.common.PaginationRequest;
import com.prestape.dto.common.SelectOption;
import com.prestape.dto.request.equipment.create.CreateEquipmentRequest;
import com.prestape.dto.request.equipment.list.EquipmentFilterRequest;
import com.prestape.dto.request.equipment.update.UpdateEquipmentRequest;
import com.prestape.dto.response.EquipmentListResponse;
import com.prestape.report.EquipmentExcelReport;
import com.prestape.service.EquipmentService;

import jakarta.validation.Valid;

/**
 * Inventario de equipos ({@code /api/equipments}).
 *
 * <p>Cualquier usuario autenticado puede consultar; crear, editar, eliminar y exportar
 * requiere {@code ADMIN} o {@code SUPERVISOR}.</p>
 */
@RestController
@RequestMapping("/api/equipments")
public class EquipmentController {

    private final EquipmentService equipmentService;
    private final EquipmentExcelReport equipmentExcelReport;

    public EquipmentController(EquipmentService equipmentService, EquipmentExcelReport equipmentExcelReport) {
        this.equipmentService = equipmentService;
        this.equipmentExcelReport = equipmentExcelReport;
    }

    /**
     * Lista los equipos paginados con filtros de búsqueda, categoría, condición y disponibilidad.
     *
     * @param pagination página (desde 1), tamaño y texto de búsqueda
     * @param filter filtros opcionales
     * @return página de equipos
     */
    @GetMapping
    public ApiResponse<PageResponse<EquipmentListResponse>> list(
            @Valid @ModelAttribute PaginationRequest pagination,
            @Valid @ModelAttribute EquipmentFilterRequest filter) {
        return ApiResponse.ok(equipmentService.list(pagination, filter));
    }

    /**
     * Exporta los equipos filtrados a Excel (XLSX). Requiere rol {@code ADMIN} o {@code SUPERVISOR}.
     *
     * @param search texto de búsqueda opcional
     * @param filter filtros opcionales
     * @return archivo XLSX; falla si supera el máximo de filas configurado ({@code REPORT_MAX_ROWS})
     */
    @GetMapping("/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) String search,
            @Valid @ModelAttribute EquipmentFilterRequest filter) {
        return equipmentExcelReport.generate(equipmentService.listForExport(search, filter)).toResponse();
    }

    /**
     * Devuelve los equipos que se pueden asignar a un kit, es decir, los que no
     * pertenecen a otro kit.
     *
     * @param kitId kit que se está editando; sus propios equipos también se incluyen
     * @return pares id/etiqueta
     */
    @GetMapping("/options")
    public ApiResponse<List<SelectOption>> options(@RequestParam(required = false) Long kitId) {
        return ApiResponse.ok(equipmentService.options(kitId));
    }

    /**
     * Registra un equipo con código autogenerado. Requiere rol {@code ADMIN} o {@code SUPERVISOR}.
     *
     * @param request datos del equipo; el número de serie debe ser único
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
    public ApiResponse<Void> create(@Valid @RequestBody CreateEquipmentRequest request) {
        equipmentService.create(request);
        return ApiResponse.success("Equipo creado correctamente");
    }

    /**
     * Actualiza un equipo y valida las transiciones de disponibilidad
     * (por ejemplo, un equipo dañado sólo puede pasar a mantenimiento o baja). Requiere rol {@code ADMIN} o {@code SUPERVISOR}.
     *
     * @param id identificador del equipo
     * @param request nuevos datos
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
    public ApiResponse<Void> update(@PathVariable Long id, @Valid @RequestBody UpdateEquipmentRequest request) {
        equipmentService.update(id, request);
        return ApiResponse.success("Equipo actualizado correctamente");
    }

    /**
     * Elimina un equipo que no está prestado y lo retira de los kits. Requiere rol {@code ADMIN} o {@code SUPERVISOR}.
     *
     * @param id identificador del equipo
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        equipmentService.delete(id);
        return ApiResponse.success("Equipo eliminado correctamente");
    }
}
