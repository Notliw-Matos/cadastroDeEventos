package application.certificado;

import domain.model.Atividade;
import domain.model.Certificado;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Monta as frases do certificado a partir dos dados gravados nele. Fica separado do desenho do
 * PDF para poder ser testado sem gerar arquivo.
 *
 * Modelo do layout: "Participou do CURSO X, realizado na cidade de CIDADE no período de YY a ZZ
 * de MÊS de ANO, com carga horária de HH horas."
 */
public final class TextoCertificado {

    private static final String[] MESES = {
            "janeiro", "fevereiro", "março", "abril", "maio", "junho",
            "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"
    };

    private TextoCertificado() {}

    /** Parágrafo principal (abaixo do nome do participante). */
    public static String corpo(Certificado c) {
        return "Participou " + artigoETipo(c.getTipoAtividade()) + " “" + c.getTituloAtividade() + "”"
                + ", realizado na cidade de " + c.getCidadeEvento()
                + " no período de " + hora(c.getInicio()) + " a " + hora(c.getFim())
                + " de " + mesEAno(c.getInicio())
                + ", com carga horária de " + cargaHoraria(c.cargaHoraria()) + ".";
    }

    /** "Anápolis, 21 de novembro de 2026." */
    public static String linhaDeEmissao(Certificado c) {
        LocalDateTime d = c.getEmitidoEm();
        return c.getCidadeEmissao() + ", " + d.getDayOfMonth() + " de " + mesEAno(d) + ".";
    }

    /** "novembro de 2026" */
    public static String mesEAno(LocalDateTime data) {
        return MESES[data.getMonthValue() - 1] + " de " + data.getYear();
    }

    /** "08h00" */
    public static String hora(LocalDateTime data) {
        return String.format("%02dh%02d", data.getHour(), data.getMinute());
    }

    /** Horas inteiras: "2 horas"; com resto: "1 hora e 30 minutos"; menos de 1h: "45 minutos". */
    public static String cargaHoraria(Duration duracao) {
        long horas = duracao.toHours();
        long minutos = duracao.toMinutes() % 60;
        String h = horas + (horas == 1 ? " hora" : " horas");
        String m = minutos + (minutos == 1 ? " minuto" : " minutos");
        if (horas == 0) return m;
        return minutos == 0 ? h : h + " e " + m;
    }

    private static String artigoETipo(Atividade.TipoAtividade tipo) {
        switch (tipo) {
            case PALESTRA: return "da palestra";
            case APRESENTACAO_ORAL: return "da apresentação oral";
            case POSTER: return "da sessão de pôster";
            case PRODUTO: return "da apresentação de produto";
            case MESA: return "da mesa";
            case OFICINA: return "da oficina";
            default: return "da atividade";
        }
    }
}
