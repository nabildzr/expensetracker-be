package com.nabil.expensetracker.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.nabil.expensetracker.model.Transaction;
import com.nabil.expensetracker.repository.TransactionRepository;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class ReportService {

    private final TransactionRepository transactionRepository;

    public ReportService(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    public ByteArrayInputStream generateExcelReport(UUID userId, LocalDate startDate, LocalDate endDate) throws IOException {
        List<Transaction> transactions = transactionRepository.searchTransactionsList(userId, startDate, endDate, null, null);

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Transactions");

            // Define header style
            java.awt.Font font = new java.awt.Font("Arial", java.awt.Font.BOLD, 12);
            CellStyle headerCellStyle = workbook.createCellStyle();
            headerCellStyle.setFillForegroundColor(IndexedColors.BLUE_GREY.getIndex());
            headerCellStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            
            // Create headers
            Row headerRow = sheet.createRow(0);
            String[] columns = {"Date", "Type", "Category", "Amount", "Description"};
            for (int col = 0; col < columns.length; col++) {
                Cell cell = headerRow.createCell(col);
                cell.setCellValue(columns[col]);
                cell.setCellStyle(headerCellStyle);
            }

            // Date format cell style
            CellStyle dateCellStyle = workbook.createCellStyle();
            CreationHelper createHelper = workbook.getCreationHelper();
            dateCellStyle.setDataFormat(createHelper.createDataFormat().getFormat("yyyy-mm-dd"));

            // Populate data
            int rowIdx = 1;
            for (Transaction transaction : transactions) {
                Row row = sheet.createRow(rowIdx++);

                Cell dateCell = row.createCell(0);
                dateCell.setCellValue(java.sql.Date.valueOf(transaction.getTransactionDate()));
                dateCell.setCellStyle(dateCellStyle);

                row.createCell(1).setCellValue(transaction.getType().name());
                row.createCell(2).setCellValue(transaction.getCategory().getName());
                
                Cell amountCell = row.createCell(3);
                amountCell.setCellValue(transaction.getAmount().doubleValue());

                row.createCell(4).setCellValue(transaction.getDescription() != null ? transaction.getDescription() : "");
            }

            // Auto-size columns
            for (int i = 0; i < columns.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return new ByteArrayInputStream(out.toByteArray());
        }
    }

    public ByteArrayInputStream generatePdfReport(UUID userId, LocalDate startDate, LocalDate endDate) {
        List<Transaction> transactions = transactionRepository.searchTransactionsList(userId, startDate, endDate, null, null);

        Document document = new Document(PageSize.A4);
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        try {
            PdfWriter.getInstance(document, out);
            document.open();

            // Set Title Font
            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
            Paragraph title = new Paragraph("Expense Tracker - Transaction Report", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(20);
            document.add(title);

            // Date Range info
            Font infoFont = FontFactory.getFont(FontFactory.HELVETICA, 10);
            String dateRange = "Report Period: " + 
                    (startDate != null ? startDate.toString() : "Beginning") + " to " + 
                    (endDate != null ? endDate.toString() : "Present");
            Paragraph info = new Paragraph(dateRange, infoFont);
            info.setSpacingAfter(15);
            document.add(info);

            // Table with 5 columns
            PdfPTable table = new PdfPTable(5);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{3f, 2f, 3f, 2.5f, 4.5f});

            // Headers
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
            String[] headers = {"Date", "Type", "Category", "Amount", "Description"};
            for (String header : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(header, headerFont));
                cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                cell.setBackgroundColor(java.awt.Color.LIGHT_GRAY);
                cell.setPadding(6);
                table.addCell(cell);
            }

            // Populate rows
            Font rowFont = FontFactory.getFont(FontFactory.HELVETICA, 10);
            BigDecimal totalIncome = BigDecimal.ZERO;
            BigDecimal totalExpense = BigDecimal.ZERO;

            for (Transaction t : transactions) {
                table.addCell(new PdfPCell(new Phrase(t.getTransactionDate().toString(), rowFont)));
                table.addCell(new PdfPCell(new Phrase(t.getType().name(), rowFont)));
                table.addCell(new PdfPCell(new Phrase(t.getCategory().getName(), rowFont)));
                
                String amountText = "$" + t.getAmount().toString();
                table.addCell(new PdfPCell(new Phrase(amountText, rowFont)));
                table.addCell(new PdfPCell(new Phrase(t.getDescription() != null ? t.getDescription() : "", rowFont)));

                if (t.getType() == com.nabil.expensetracker.model.CategoryType.INCOME) {
                    totalIncome = totalIncome.add(t.getAmount());
                } else {
                    totalExpense = totalExpense.add(t.getAmount());
                }
            }
            document.add(table);

            // Add summary section
            Paragraph summaryTitle = new Paragraph("\nSummary", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14));
            summaryTitle.setSpacingBefore(15);
            summaryTitle.setSpacingAfter(10);
            document.add(summaryTitle);

            Font summaryFont = FontFactory.getFont(FontFactory.HELVETICA, 11);
            document.add(new Paragraph("Total Income: $" + totalIncome, summaryFont));
            document.add(new Paragraph("Total Expense: $" + totalExpense, summaryFont));
            document.add(new Paragraph("Net Balance: $" + totalIncome.subtract(totalExpense), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11)));

            document.close();
        } catch (DocumentException e) {
            e.printStackTrace();
        }

        return new ByteArrayInputStream(out.toByteArray());
    }
}
