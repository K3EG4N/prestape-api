package com.prestape.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.prestape.dto.common.ApiResponse;
import com.prestape.dto.common.PageResponse;
import com.prestape.dto.common.PaginationRequest;
import com.prestape.dto.common.SelectOption;
import com.prestape.dto.request.category.create.CreateCategoryRequest;
import com.prestape.dto.request.category.update.UpdateCategoryRequest;
import com.prestape.dto.response.EquipmentCategoryListResponse;
import com.prestape.report.CategoryExcelReport;
import com.prestape.service.EquipmentCategoryService;

import jakarta.validation.Valid;

/**
 * Consulta y mantenimiento de categorías de equipos ({@code /api/equipment-categories}).
 *
 * <p>La lectura está disponible para cualquier usuario autenticado; la edición, eliminación y
 * exportación están restringidas a {@code ADMIN} y {@code SUPERVISOR}.</p>
 */
@RestController
@RequestMapping("/api/equipment-categories")
public class EquipmentCategoryController {

    private final EquipmentCategoryService categoryService;
    private final CategoryExcelReport categoryExcelReport;

    public EquipmentCategoryController(
            EquipmentCategoryService categoryService,
            CategoryExcelReport categoryExcelReport
    ) {
        this.categoryService = categoryService;
        this.categoryExcelReport = categoryExcelReport;
    }

    /**
     * Lista las categorías paginadas, con búsqueda opcional por nombre.
     *
     * @param pagination página (desde 1), tamaño y texto de búsqueda
     * @return página de categorías con la cantidad de equipos de cada una
     */
    @GetMapping
    public ApiResponse<PageResponse<EquipmentCategoryListResponse>> list(
            @Valid @ModelAttribute PaginationRequest pagination) {
        return ApiResponse.ok(categoryService.list(pagination));
    }

    /**
     * Exporta las categorías a Excel (XLSX). Requiere rol {@code ADMIN} o {@code SUPERVISOR}.
     *
     * @param search texto de búsqueda opcional
     * @return archivo XLSX como descarga
     */
    @GetMapping("/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) String search) {
        return categoryExcelReport.generate(categoryService.listForExport(search)).toResponse();
    }

    /**
     * Devuelve las categorías como opciones para selectores.
     *
     * @return pares id/etiqueta ordenados por nombre
     */
    @GetMapping("/options")
    public ApiResponse<List<SelectOption>> options() {
        return ApiResponse.ok(categoryService.options());
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
    public ApiResponse<Void> create(@Valid @RequestBody CreateCategoryRequest request) {
        categoryService.create(request);
        return ApiResponse.success("Categoría registrada correctamente");
    }

    /**
     * Actualiza una categoría. Requiere rol {@code ADMIN} o {@code SUPERVISOR}.
     *
     * @param id identificador de la categoría
     * @param request nuevos datos; el nombre debe ser único
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
    public ApiResponse<Void> update(@PathVariable Long id, @Valid @RequestBody UpdateCategoryRequest request) {
        categoryService.update(id, request);
        return ApiResponse.success("Categoría actualizada correctamente");
    }

    /**
     * Elimina una categoría sin equipos asociados. Requiere rol {@code ADMIN} o {@code SUPERVISOR}.
     *
     * @param id identificador de la categoría
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERVISOR')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return ApiResponse.success("Categoría eliminada correctamente");
    }
}
