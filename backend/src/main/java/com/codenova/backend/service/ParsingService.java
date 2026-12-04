package com.codenova.backend.service;

import com.codenova.backend.entity.DocumentKind;
import com.codenova.backend.error.ApiException;
import com.codenova.backend.error.ErrorCode;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Turns an uploaded PDF, DOCX or TXT file (or pasted text) into clean text. Files are parsed in memory only. */
@Service
public class ParsingService {

    private static final Set<String> EXTENSIONS = Set.of("pdf", "docx", "txt");
    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F'};
    private static final byte[] ZIP_MAGIC = {'P', 'K', 3, 4};

    public ParsedText parse(String filename, byte[] bytes, DocumentKind kind) {
        String extension = extension(filename);
        if (!EXTENSIONS.contains(extension)) {
            throw new ApiException(ErrorCode.INVALID_FILE, "Only PDF, DOCX or TXT files are accepted");
        }
        if (bytes == null || bytes.length == 0) {
            throw emptyText();
        }
        if (!contentMatches(extension, bytes)) {
            throw new ApiException(ErrorCode.INVALID_FILE, "File content does not match its extension");
        }
        String raw = switch (extension) {
            case "pdf" -> readPdf(bytes);
            case "docx" -> readDocx(bytes);
            default -> new String(bytes, StandardCharsets.UTF_8);
        };
        return finish(raw, kind);
    }

    public ParsedText fromPastedText(String text, DocumentKind kind) {
        return finish(text == null ? "" : text, kind);
    }

    private ParsedText finish(String raw, DocumentKind kind) {
        String text = clean(raw);
        if (text.length() < kind.minChars()) {
            throw emptyText();
        }
        List<String> warnings = new ArrayList<>();
        if (text.length() > kind.maxChars()) {
            text = text.substring(0, kind.maxChars());
            warnings.add("Text truncated to " + kind.maxChars() + " characters");
        }
        return new ParsedText(text, warnings);
    }

    static String clean(String raw) {
        String text = raw.replace("\r\n", "\n").replace('\r', '\n').replace("\u0000", "");
        text = text.replaceAll("[ \\t]+", " ");
        text = text.replaceAll("\\n{3,}", "\n\n");
        return text.strip();
    }

    private static String extension(String filename) {
        if (filename == null) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static boolean contentMatches(String extension, byte[] bytes) {
        return switch (extension) {
            case "pdf" -> startsWith(bytes, PDF_MAGIC);
            case "docx" -> startsWith(bytes, ZIP_MAGIC);
            default -> !containsNul(bytes, 1024);
        };
    }

    private static boolean startsWith(byte[] bytes, byte[] prefix) {
        if (bytes.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (bytes[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean containsNul(byte[] bytes, int limit) {
        for (int i = 0; i < Math.min(bytes.length, limit); i++) {
            if (bytes[i] == 0) {
                return true;
            }
        }
        return false;
    }

    private static String readPdf(byte[] bytes) {
        try (PDDocument pdf = Loader.loadPDF(bytes)) {
            return new PDFTextStripper().getText(pdf);
        } catch (InvalidPasswordException e) {
            throw new ApiException(ErrorCode.PARSE_FAILED, "Password-protected PDFs are not supported");
        } catch (Exception e) {
            throw parseFailed();
        }
    }

    private static String readDocx(byte[] bytes) {
        try (XWPFDocument docx = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            List<String> parts = new ArrayList<>();
            for (XWPFParagraph paragraph : docx.getParagraphs()) {
                parts.add(paragraph.getText());
            }
            for (XWPFTable table : docx.getTables()) {
                for (XWPFTableRow row : table.getRows()) {
                    List<String> cells = new ArrayList<>();
                    for (XWPFTableCell cell : row.getTableCells()) {
                        cells.add(cell.getText());
                    }
                    parts.add(String.join(" | ", cells));
                }
            }
            return String.join("\n", parts);
        } catch (Exception e) {
            throw parseFailed();
        }
    }

    private static ApiException emptyText() {
        return new ApiException(ErrorCode.EMPTY_TEXT, "No readable text. Is this a scanned PDF?");
    }

    private static ApiException parseFailed() {
        return new ApiException(ErrorCode.PARSE_FAILED, "Could not read this file. Is it corrupt?");
    }
}
