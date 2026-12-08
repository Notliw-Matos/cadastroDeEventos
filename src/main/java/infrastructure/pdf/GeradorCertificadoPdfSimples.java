package infrastructure.pdf;

import application.certificado.TextoCertificado;
import domain.model.Certificado;
import domain.ports.GeradorCertificadoPdf;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Adaptador de saída: desenha o certificado (A4 paisagem) escrevendo o PDF direto, SEM biblioteca
 * externa — o projeto não usa Maven, então isso evita baixar jar e mexer em classpath/scripts.
 *
 * Usa só as fontes padrão do PDF (Helvetica, Helvetica-Bold, Times-Italic), que qualquer leitor
 * tem, com acentos (WinAnsi). Como o PDF não centraliza texto sozinho, a largura de cada letra
 * (tabelas AFM abaixo) é usada para centralizar e quebrar linhas.
 *
 * Se um dia o visual precisar de algo mais sofisticado (fonte cursiva, imagem), a troca é só criar
 * outro implementador de {@link GeradorCertificadoPdf} (ex.: com OpenPDF) — nada mais muda.
 */
public class GeradorCertificadoPdfSimples implements GeradorCertificadoPdf {

    private static final double LARGURA = 841.89;   // A4 paisagem, em pontos
    private static final double ALTURA = 595.28;
    private static final Charset WIN_ANSI = Charset.forName("windows-1252");

    private static final String F_NORMAL = "F1";
    private static final String F_NEGRITO = "F2";
    private static final String F_ITALICO = "F3";

    // Larguras (milésimos de em) dos caracteres 32..126 de Helvetica e Helvetica-Bold.
    private static final int[] LARG_NORMAL = tabela(
            "278 278 355 556 556 889 667 191 333 333 389 584 278 333 278 278 "
          + "556 556 556 556 556 556 556 556 556 556 278 278 584 584 584 556 "
          + "1015 667 667 722 722 667 611 778 722 278 500 667 556 833 722 778 "
          + "667 778 722 667 611 722 667 944 667 667 611 278 278 278 469 556 "
          + "333 556 556 500 556 556 278 556 556 222 222 500 222 833 556 556 "
          + "556 556 333 500 278 556 500 722 500 500 500 334 260 334 584");
    private static final int[] LARG_NEGRITO = tabela(
            "278 333 474 556 556 889 722 238 333 333 389 584 278 333 278 278 "
          + "556 556 556 556 556 556 556 556 556 556 333 333 584 584 584 611 "
          + "975 722 722 722 722 667 611 778 722 278 556 722 611 833 722 778 "
          + "667 778 722 667 611 722 667 944 667 667 611 333 278 333 584 556 "
          + "333 556 611 556 611 556 333 611 611 278 278 556 278 889 611 611 "
          + "611 611 389 556 333 611 556 778 556 556 500 389 280 389 584");

    @Override
    public byte[] gerar(Certificado c) {
        StringBuilder p = new StringBuilder();   // conteúdo da página (operadores gráficos)

        moldura(p);
        ornamentos(p);

        // Título: texto fixo, então basta a largura de "Certificado" em Times-Italic.
        double larguraTitulo = 4.556 * 72;       // soma das larguras das letras × corpo 72
        texto(p, F_ITALICO, 72, (LARGURA - larguraTitulo) / 2, ALTURA - 150, "Certificado");

        centralizado(p, F_NORMAL, 13, ALTURA - 205, "Certificamos que");
        centralizado(p, F_NEGRITO, 28, ALTURA - 255, c.getNomeParticipante());

        // Parágrafo principal, quebrado em linhas de no máximo ~520pt.
        double y = ALTURA - 312;
        for (String linha : quebrar(TextoCertificado.corpo(c), F_NORMAL, 14, 520)) {
            centralizado(p, F_NORMAL, 14, y, linha);
            y -= 22;
        }
        centralizado(p, F_NORMAL, 14, y - 18, TextoCertificado.linhaDeEmissao(c));

        // Assinatura: linha + nome do organizador do evento.
        p.append("0.55 G 0.8 w ").append(n(LARGURA / 2 - 105)).append(" 112 m ")
         .append(n(LARGURA / 2 + 105)).append(" 112 l S\n");
        String organizador = c.getNomeOrganizador() != null ? c.getNomeOrganizador() : "Organização do evento";
        p.append("0 g\n");
        centralizado(p, F_NEGRITO, 11, 96, organizador.toUpperCase(Locale.forLanguageTag("pt-BR")));
        centralizado(p, F_NORMAL, 7, 85, "ORGANIZADOR(A) DO EVENTO");

        p.append("0.35 g\n");
        centralizado(p, F_NORMAL, 8, 46, "Código de verificação: " + c.getCodigo());
        p.append("0 g\n");

        return montarPdf(p.toString());
    }

    // ---------------- desenho ----------------

    private static void moldura(StringBuilder p) {
        p.append("0 G 6 w 1 j ")
         .append("22 22 ").append(n(LARGURA - 44)).append(' ').append(n(ALTURA - 44)).append(" re S\n");
    }

    /** Floreios nos cantos superior direito e inferior esquerdo (o segundo é o primeiro girado 180°). */
    private static void ornamentos(StringBuilder p) {
        p.append("q 0 G 2.4 w 1 J 1 j\n");
        cantoSuperiorDireito(p);
        p.append("Q\nq -1 0 0 -1 ").append(n(LARGURA)).append(' ').append(n(ALTURA)).append(" cm 0 G 2.4 w 1 J 1 j\n");
        cantoSuperiorDireito(p);
        p.append("Q\n");
    }

    private static void cantoSuperiorDireito(StringBuilder p) {
        double cx = LARGURA - 22, cy = ALTURA - 22;     // quina da moldura

        double[] fim1 = espiral(p, cx - 46, cy - 46, 26, 2.3, Math.PI * 0.2, 1);
        double[] fim2 = espiral(p, cx - 24, cy - 24, 11, 1.8, Math.PI * 1.1, -1);

        // rabiscos que seguem pelas bordas superior e direita
        p.append(n(fim1[0])).append(' ').append(n(fim1[1])).append(" m ")
         .append(n(fim1[0] - 40)).append(' ').append(n(fim1[1] + 22)).append(' ')
         .append(n(cx - 120)).append(' ').append(n(cy - 4)).append(' ')
         .append(n(cx - 170)).append(' ').append(n(cy - 20)).append(" c S\n");
        espiral(p, cx - 176, cy - 26, 7, 1.7, 0, -1);

        p.append(n(fim1[0])).append(' ').append(n(fim1[1])).append(" m ")
         .append(n(fim1[0] + 22)).append(' ').append(n(fim1[1] - 40)).append(' ')
         .append(n(cx - 4)).append(' ').append(n(cy - 120)).append(' ')
         .append(n(cx - 20)).append(' ').append(n(cy - 170)).append(" c S\n");
        espiral(p, cx - 26, cy - 176, 7, 1.7, 0, 1);

        // ligação entre a espiral pequena e a grande
        p.append(n(fim2[0])).append(' ').append(n(fim2[1])).append(" m ")
         .append(n(fim2[0] - 8)).append(' ').append(n(fim2[1] - 14)).append(' ')
         .append(n(cx - 60)).append(' ').append(n(cy - 14)).append(' ')
         .append(n(cx - 86)).append(' ').append(n(cy - 12)).append(" c S\n");
    }

    /** Traça uma espiral do centro para fora e devolve o ponto final. */
    private static double[] espiral(StringBuilder p, double cx, double cy, double raio, double voltas,
                                    double fase, int sentido) {
        int passos = (int) (voltas * 40);
        double x = cx, y = cy;
        for (int i = 0; i <= passos; i++) {
            double t = i / (double) passos;
            double ang = fase + sentido * t * voltas * 2 * Math.PI;
            x = cx + raio * t * Math.cos(ang);
            y = cy + raio * t * Math.sin(ang);
            p.append(n(x)).append(' ').append(n(y)).append(i == 0 ? " m " : " l ");
        }
        p.append("S\n");
        return new double[] { x, y };
    }

    // ---------------- texto ----------------

    private static void centralizado(StringBuilder p, String fonte, double corpo, double y, String texto) {
        texto(p, fonte, corpo, (LARGURA - largura(texto, fonte, corpo)) / 2, y, texto);
    }

    private static void texto(StringBuilder p, String fonte, double corpo, double x, double y, String texto) {
        p.append("BT /").append(fonte).append(' ').append(n(corpo)).append(" Tf ")
         .append(n(x)).append(' ').append(n(y)).append(" Td (").append(escapar(texto)).append(") Tj ET\n");
    }

    /** Escapa para uma string literal PDF; tudo fora de ASCII vira \ddd (octal) — o arquivo fica 100% ASCII. */
    private static String escapar(String texto) {
        StringBuilder sb = new StringBuilder();
        for (byte b : texto.getBytes(WIN_ANSI)) {
            int v = b & 0xFF;
            if (v == '(' || v == ')' || v == '\\') sb.append('\\').append((char) v);
            else if (v < 32 || v > 126) sb.append(String.format("\\%03o", v));
            else sb.append((char) v);
        }
        return sb.toString();
    }

    private static double largura(String texto, String fonte, double corpo) {
        // letras acentuadas medem o mesmo que a letra base
        String base = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        int[] tab = F_NEGRITO.equals(fonte) ? LARG_NEGRITO : LARG_NORMAL;
        double total = 0;
        for (char ch : base.toCharArray()) {
            if (ch >= 32 && ch <= 126) total += tab[ch - 32];
            else total += F_NEGRITO.equals(fonte) ? 500 : 333;   // aspas curvas e demais
        }
        return total * corpo / 1000.0;
    }

    private static List<String> quebrar(String texto, String fonte, double corpo, double larguraMax) {
        List<String> linhas = new ArrayList<>();
        StringBuilder atual = new StringBuilder();
        for (String palavra : texto.split(" ")) {
            String tentativa = atual.length() == 0 ? palavra : atual + " " + palavra;
            if (atual.length() > 0 && largura(tentativa, fonte, corpo) > larguraMax) {
                linhas.add(atual.toString());
                atual = new StringBuilder(palavra);
            } else {
                atual = new StringBuilder(tentativa);
            }
        }
        if (atual.length() > 0) linhas.add(atual.toString());
        return linhas;
    }

    // ---------------- estrutura do arquivo PDF ----------------

    private static byte[] montarPdf(String conteudo) {
        List<String> objetos = new ArrayList<>();
        objetos.add("<< /Type /Catalog /Pages 2 0 R >>");
        objetos.add("<< /Type /Pages /Kids [3 0 R] /Count 1 >>");
        objetos.add("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + n(LARGURA) + " " + n(ALTURA) + "] "
                + "/Resources << /Font << /F1 5 0 R /F2 6 0 R /F3 7 0 R >> >> /Contents 4 0 R >>");
        objetos.add("<< /Length " + conteudo.length() + " >>\nstream\n" + conteudo + "endstream");
        objetos.add(fonte("Helvetica"));
        objetos.add(fonte("Helvetica-Bold"));
        objetos.add(fonte("Times-Italic"));

        StringBuilder pdf = new StringBuilder("%PDF-1.4\n");
        List<Integer> posicoes = new ArrayList<>();
        for (int i = 0; i < objetos.size(); i++) {
            posicoes.add(pdf.length());
            pdf.append(i + 1).append(" 0 obj\n").append(objetos.get(i)).append("\nendobj\n");
        }
        int xref = pdf.length();
        pdf.append("xref\n0 ").append(objetos.size() + 1).append("\n0000000000 65535 f \n");
        for (int pos : posicoes) pdf.append(String.format("%010d 00000 n \n", pos));
        pdf.append("trailer\n<< /Size ").append(objetos.size() + 1).append(" /Root 1 0 R >>\n")
           .append("startxref\n").append(xref).append("\n%%EOF\n");
        return pdf.toString().getBytes(StandardCharsets.ISO_8859_1);   // tudo ASCII: 1 char = 1 byte
    }

    private static String fonte(String nome) {
        return "<< /Type /Font /Subtype /Type1 /BaseFont /" + nome + " /Encoding /WinAnsiEncoding >>";
    }

    private static int[] tabela(String valores) {
        String[] partes = valores.trim().split("\\s+");
        int[] t = new int[partes.length];
        for (int i = 0; i < partes.length; i++) t[i] = Integer.parseInt(partes[i]);
        return t;
    }

    /** Número com ponto decimal (independe do idioma do computador). */
    private static String n(double v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }
}
