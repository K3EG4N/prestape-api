package com.prestape.report;

import static com.prestape.report.ExcelTestSupport.headers;
import static com.prestape.report.ExcelTestSupport.open;
import static com.prestape.report.ExcelTestSupport.value;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.prestape.dto.response.EquipmentCategoryListResponse;
import com.prestape.report.configuration.ReportFileConfiguration;

@DisplayName("Reporte Excel de categorías")
class CategoryExcelReportTest {

    private final CategoryExcelReport report = new CategoryExcelReport(ExcelTestSupport.writer());

    @Test
    @DisplayName("Genera la hoja Categorías con sus encabezados y nombre de archivo")
    void hojaYEncabezados() throws IOException {
        ReportFileConfiguration file = report.generate(List.of());

        assertThat(file.filename()).startsWith("reporte_categorias_").endsWith(".xlsx");
        try (Workbook workbook = open(file)) {
            assertThat(headers(workbook.getSheet("Categorías")))
                    .containsExactly("N°", "Nombre", "Descripción", "Cantidad de equipos");
        }
    }

    @Test
    @DisplayName("Escribe una fila por categoría con la cantidad de equipos como número")
    void filasPorCategoria() throws IOException {
        List<EquipmentCategoryListResponse> categorias = List.of(
                new EquipmentCategoryListResponse(1L, "Medición", "Instrumentos de medición", 5),
                new EquipmentCategoryListResponse(2L, "Redes", null, 0));

        try (Workbook workbook = open(report.generate(categorias))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(sheet.getLastRowNum()).isEqualTo(2);
            assertThat(value(sheet, 1, "Nombre")).isEqualTo("Medición");
            assertThat(value(sheet, 1, "Descripción")).isEqualTo("Instrumentos de medición");
            assertThat(value(sheet, 1, "Cantidad de equipos")).isEqualTo(5.0);
            assertThat(value(sheet, 2, 0)).isEqualTo(2.0);
            assertThat(value(sheet, 2, "Descripción")).isEqualTo("");
            assertThat(value(sheet, 2, "Cantidad de equipos")).isEqualTo(0.0);
        }
    }
}
