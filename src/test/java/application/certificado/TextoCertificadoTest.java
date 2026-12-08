package application.certificado;

import domain.model.Atividade;
import domain.model.Certificado;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** As frases do layout: nome da palestra, cidade, horários, mês/ano, carga horária e data de emissão. */
class TextoCertificadoTest {

    private Certificado certificado(LocalDateTime inicio, LocalDateTime fim, LocalDateTime emitidoEm) {
        return new Certificado(null, "AAAA-BBBB-CCCC-DDDD", UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "Maria Souza", "Introdução ao Java", Atividade.TipoAtividade.PALESTRA, "Anápolis",
                inicio, fim, "Organizadora", "Anápolis", emitidoEm);
    }

    @Test
    void cargaHorariaEmHorasInteiras() {
        assertEquals("2 horas", TextoCertificado.cargaHoraria(Duration.ofHours(2)));
        assertEquals("1 hora", TextoCertificado.cargaHoraria(Duration.ofHours(1)));
    }

    @Test
    void cargaHorariaComMinutos() {
        assertEquals("1 hora e 30 minutos", TextoCertificado.cargaHoraria(Duration.ofMinutes(90)));
        assertEquals("2 horas e 1 minuto", TextoCertificado.cargaHoraria(Duration.ofMinutes(121)));
    }

    @Test
    void cargaHorariaMenorQueUmaHora() {
        assertEquals("45 minutos", TextoCertificado.cargaHoraria(Duration.ofMinutes(45)));
    }

    @Test
    void corpoSegueOModeloDoLayout() {
        Certificado c = certificado(LocalDateTime.of(2026, 11, 12, 8, 0), LocalDateTime.of(2026, 11, 12, 10, 30),
                LocalDateTime.of(2026, 11, 21, 16, 0));
        assertEquals("Participou da palestra “Introdução ao Java”, realizado na cidade de Anápolis "
                + "no período de 08h00 a 10h30 de novembro de 2026, com carga horária de 2 horas e 30 minutos.",
                TextoCertificado.corpo(c));
    }

    @Test
    void cargaHorariaEhHorarioFinalMenosInicial() {
        Certificado c = certificado(LocalDateTime.of(2026, 6, 3, 14, 15), LocalDateTime.of(2026, 6, 3, 17, 45),
                LocalDateTime.of(2026, 6, 10, 9, 0));
        assertEquals(Duration.ofMinutes(210), c.cargaHoraria());
        assertEquals("3 horas e 30 minutos", TextoCertificado.cargaHoraria(c.cargaHoraria()));
    }

    @Test
    void linhaDeEmissaoUsaCidadeEDataDeEmissao() {
        Certificado c = certificado(LocalDateTime.of(2026, 11, 12, 8, 0), LocalDateTime.of(2026, 11, 12, 10, 0),
                LocalDateTime.of(2026, 3, 5, 16, 0));
        assertEquals("Anápolis, 5 de março de 2026.", TextoCertificado.linhaDeEmissao(c));
    }

    @Test
    void mesEAnoVemDaDataDaAtividadeNaoDaEmissao() {
        Certificado c = certificado(LocalDateTime.of(2026, 6, 20, 8, 0), LocalDateTime.of(2026, 6, 20, 9, 0),
                LocalDateTime.of(2026, 11, 21, 16, 0));
        assertEquals("junho de 2026", TextoCertificado.mesEAno(c.getInicio()));
    }
}
