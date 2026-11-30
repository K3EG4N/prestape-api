package com.prestape.report;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import com.prestape.config.ReportProperties;
import com.prestape.report.configuration.ReportFileConfiguration;

/** Utilidades para leer el Excel generado por los reportes en las pruebas. */
final class ExcelTestSupport {

    static final ZoneId LIMA = ZoneId.of("America/Lima");

    private ExcelTestSupport() {
    }

    static ExcelReportWriter writer() {
        return new ExcelReportWriter(new ReportProperties(LIMA, 10000));
    }

    static Workbook open(ReportFileConfiguration report) {
        try {
            return new XSSFWorkbook(new ByteArrayInputStream(report.content()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static List<String> headers(Sheet sheet) {
        Row row = sheet.getRow(0);
        List<String> headers = new ArrayList<>();
        for (int i = 0; i < row.getLastCellNum(); i++) {
            headers.add(row.getCell(i).getStringCellValue());
        }
        return headers;
    }

    /** Devuelve el valor de la celda como texto, número (Double) o fecha (LocalDateTime). */
    static Object value(Sheet sheet, int rowIndex, int columnIndex) {
        Row row = sheet.getRow(rowIndex);
        if (row == null) return null;
        Cell cell = row.getCell(columnIndex);
        if (cell == null) return null;
        if (cell.getCellType() == CellType.NUMERIC) {
            return DateUtil.isCellDateFormatted(cell) ? cell.getLocalDateTimeCellValue() : cell.getNumericCellValue();
        }
        return cell.getStringCellValue();
    }

    static Object value(Sheet sheet, int rowIndex, String header) {
        int column = headers(sheet).indexOf(header);
        if (column < 0) throw new IllegalArgumentException("Columna no encontrada: " + header);
        return value(sheet, rowIndex, column);
    }
}
