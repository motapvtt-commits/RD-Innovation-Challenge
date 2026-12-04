package com.codenova.backend.service;

import com.codenova.backend.entity.DocumentKind;
import com.codenova.backend.error.ApiException;
import com.codenova.backend.error.ErrorCode;
import com.codenova.backend.support.SampleFiles;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ParsingServiceTest {

    private static final String LONG_CV = "Senior Java developer with six years of experience building REST APIs "
            + "with Spring Boot, MySQL and Docker. Led a team of four engineers, introduced automated testing and "
            + "continuous delivery, and migrated a monolith to services running on AWS.";

    private final ParsingService parsing = new ParsingService();

    @Test
    void parsesPdfText() {
        ParsedText parsed = parsing.parse("cv.pdf", SampleFiles.pdf(LONG_CV), DocumentKind.CV);
        assertThat(parsed.text()).contains("Senior Java developer");
        assertThat(parsed.warnings()).isEmpty();
    }

    @Test
    void parsesDocxParagraphsAndTables() {
        byte[] docx = SampleFiles.docx("Profile " + LONG_CV, List.of(List.of("Java", "5 years")));
        ParsedText parsed = parsing.parse("cv.docx", docx, DocumentKind.CV);
        assertThat(parsed.text()).contains("Profile Senior Java developer").contains("Java | 5 years");
    }

    @Test
    void parsesTxt() {
        ParsedText parsed = parsing.parse("cv.txt", LONG_CV.getBytes(StandardCharsets.UTF_8), DocumentKind.CV);
        assertThat(parsed.text()).isEqualTo(LONG_CV);
    }

    @Test
    void rejectsUnknownExtension() {
        expectCode(() -> parsing.parse("cv.png", LONG_CV.getBytes(StandardCharsets.UTF_8), DocumentKind.CV),
                ErrorCode.INVALID_FILE);
    }

    @Test
    void rejectsPdfExtensionWithTextContent() {
        expectCode(() -> parsing.parse("cv.pdf", "hello world".getBytes(StandardCharsets.UTF_8), DocumentKind.CV),
                ErrorCode.INVALID_FILE);
    }

    @Test
    void binaryTxtIsInvalidFile() {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R'};
        expectCode(() -> parsing.parse("cv.txt", png, DocumentKind.CV), ErrorCode.INVALID_FILE);
    }

    @Test
    void emptyFileIsEmptyText() {
        expectCode(() -> parsing.parse("cv.txt", new byte[0], DocumentKind.CV), ErrorCode.EMPTY_TEXT);
    }

    @Test
    void shortCvIsEmptyText() {
        String text = "x".repeat(150);
        assertThatThrownBy(() -> parsing.parse("cv.txt", text.getBytes(StandardCharsets.UTF_8), DocumentKind.CV))
                .isInstanceOf(ApiException.class)
                .hasMessage("No readable text. Is this a scanned PDF?")
                .extracting("code").isEqualTo(ErrorCode.EMPTY_TEXT);
    }

    @Test
    void shortJdIsAccepted() {
        String text = "y".repeat(150);
        assertThat(parsing.parse("jd.txt", text.getBytes(StandardCharsets.UTF_8), DocumentKind.JD).text())
                .hasSize(150);
    }

    @Test
    void corruptPdfIsParseFailed() {
        expectCode(() -> parsing.parse("cv.pdf", "%PDF-1.7 garbage".getBytes(StandardCharsets.UTF_8), DocumentKind.CV),
                ErrorCode.PARSE_FAILED);
    }

    @Test
    void encryptedPdfIsParseFailed() {
        assertThatThrownBy(() -> parsing.parse("cv.pdf", SampleFiles.encryptedPdf(LONG_CV), DocumentKind.CV))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Password-protected")
                .extracting("code").isEqualTo(ErrorCode.PARSE_FAILED);
    }

    @Test
    void truncatesLongJd() {
        ParsedText parsed = parsing.fromPastedText("z".repeat(9000), DocumentKind.JD);
        assertThat(parsed.text()).hasSize(8000);
        assertThat(parsed.warnings()).containsExactly("Text truncated to 8000 characters");
    }

    @Test
    void cleansWhitespace() {
        ParsedText parsed = parsing.fromPastedText("a \t\t b\r\n\r\n\r\n\r\nc " + "w".repeat(120), DocumentKind.JD);
        assertThat(parsed.text()).startsWith("a b\n\nc");
    }

    private static void expectCode(ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOf(ApiException.class).extracting("code").isEqualTo(code);
    }
}
