package infrastructure;

import domain.model.Atividade;
import domain.model.Certificado;
import infrastructure.pdf.GeradorCertificadoPdfSimples;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeradorCertificadoPdfSimplesTest {

    private Certificado certificado(String nome, String titulo) {
        return new Certificado(null, "A1B2-C3D4-E5F6-0789", UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                nome, titulo, Atividade.TipoAtividade.PALESTRA, "Anápolis",
                LocalDateTime.of(2026, 11, 12, 8, 0), LocalDateTime.of(2026, 11, 12, 10, 30),
                "Organizadora", "Anápolis", LocalDateTime.of(2026, 11, 21, 16, 0));
    }

    private String gerar(Certificado c) {
        return new String(new GeradorCertificadoPdfSimples().gerar(c), StandardCharsets.ISO_8859_1);
    }

    @Test
    void geraUmPdfValido() {
        String pdf = gerar(certificado("Maria Souza", "Introdução ao Java"));
        assertTrue(pdf.startsWith("%PDF-1.4"));
        assertTrue(pdf.endsWith("%%EOF\n"));
        // o ponteiro "startxref" precisa apontar exatamente para a tabela "xref"
        int xrefDeclarado = Integer.parseInt(pdf.substring(pdf.indexOf("startxref") + 10).split("\n")[0]);
        assertEquals(pdf.indexOf("\nxref\n") + 1, xrefDeclarado);
    }

    @Test
    void imprimeNomeCodigoEAcentosCodificados() {
        String pdf = gerar(certificado("Maria Conceição", "Introdução ao Java"));
        assertTrue(pdf.contains("A1B2-C3D4-E5F6-0789"), "código de verificação deve estar no PDF");
        assertTrue(pdf.contains("Concei\\347\\343o"), "ç e ã em WinAnsi (octal)");
    }

    @Test
    void parentesesENomesLongosNaoQuebramOArquivo() {
        String titulo = "Palestra (com parênteses) e uma barra \\ num título bem longo ".repeat(4);
        String pdf = gerar(certificado("Fulano", titulo));
        assertTrue(pdf.contains("\\(com par"), "parênteses precisam ser escapados");
        assertTrue(pdf.endsWith("%%EOF\n"));
    }
}
