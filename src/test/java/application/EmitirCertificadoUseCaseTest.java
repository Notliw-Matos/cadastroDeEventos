package application;

import domain.exception.EstadoInvalidoException;
import domain.exception.RecursoNaoEncontradoException;
import domain.model.Atividade;
import domain.model.Certificado;
import domain.model.CriterioFrequencia;
import domain.model.Evento;
import domain.model.Inscricao;
import domain.model.RegistroPresenca;
import domain.model.RegistroPresenca.TipoMarcacao;
import domain.model.Usuario;
import domain.vo.Email;
import domain.vo.IntervaloTempo;
import domain.vo.Vagas;
import infrastructure.memoria.AtividadeRepositoryEmMemoria;
import infrastructure.memoria.CertificadoRepositoryEmMemoria;
import infrastructure.memoria.EventoRepositoryEmMemoria;
import infrastructure.memoria.InscricaoRepositoryEmMemoria;
import infrastructure.memoria.RegistroFrequenciaRepositoryEmMemoria;
import infrastructure.memoria.UsuarioRepositoryEmMemoria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** RF-33, RN-16, RN-17, CA-08: elegibilidade por presença válida e certificado imutável depois de emitido. */
class EmitirCertificadoUseCaseTest {

    private InscricaoRepositoryEmMemoria inscricoes;
    private AtividadeRepositoryEmMemoria atividades;
    private RegistroFrequenciaRepositoryEmMemoria registros;
    private CertificadoRepositoryEmMemoria certificados;
    private EmitirCertificadoUseCase casoDeUso;

    private Usuario organizador;
    private Usuario participante;
    private Evento evento;

    @BeforeEach
    void preparar() {
        UsuarioRepositoryEmMemoria usuarios = new UsuarioRepositoryEmMemoria();
        EventoRepositoryEmMemoria eventos = new EventoRepositoryEmMemoria();
        atividades = new AtividadeRepositoryEmMemoria();
        inscricoes = new InscricaoRepositoryEmMemoria();
        registros = new RegistroFrequenciaRepositoryEmMemoria();
        certificados = new CertificadoRepositoryEmMemoria();

        // "hoje" fixo: 21/11/2026 16:00 no fuso do evento
        Clock relogio = Clock.fixed(LocalDateTime.of(2026, 11, 21, 16, 0).atZone(Evento.FUSO_PADRAO).toInstant(),
                Evento.FUSO_PADRAO);
        casoDeUso = new EmitirCertificadoUseCase(inscricoes, atividades, eventos, usuarios, registros, certificados, relogio);

        organizador = new Usuario(null, "Organizadora Teste", new Email("org@teste.com"), "hash", Usuario.Perfil.ORGANIZADOR);
        participante = new Usuario(null, "Maria Souza", new Email("maria@teste.com"), "hash", Usuario.Perfil.PARTICIPANTE);
        usuarios.salvar(organizador);
        usuarios.salvar(participante);

        evento = Evento.novo(organizador.getId(), "Semana de Tecnologia", null,
                new IntervaloTempo(LocalDateTime.of(2026, 11, 12, 8, 0), LocalDateTime.of(2026, 11, 12, 18, 0)), "Auditório");
        eventos.salvar(evento);
    }

    private Atividade novaAtividade(CriterioFrequencia criterio) {
        Atividade a = new Atividade(null, evento.getId(), "Introdução ao Java", Atividade.TipoAtividade.PALESTRA, null, null,
                new IntervaloTempo(LocalDateTime.of(2026, 11, 12, 8, 0), LocalDateTime.of(2026, 11, 12, 10, 30)),
                Vagas.ilimitadas(), criterio, 0);
        atividades.salvar(a);
        return a;
    }

    private Inscricao inscrever(Atividade a) {
        Inscricao i = new Inscricao(null, participante.getId(), a.getId());
        inscricoes.salvar(i);
        return i;
    }

    private void registrar(Inscricao i, TipoMarcacao tipo) {
        registros.salvar(new RegistroPresenca(null, i.getId(), tipo, organizador.getId()));
    }

    @Test
    void semInscricaoNaoEhElegivel() {
        Atividade a = novaAtividade(CriterioFrequencia.CHECK_IN_UNICO);
        ElegibilidadeCertificado e = casoDeUso.consultarElegibilidade(participante.getId(), a.getId());
        assertFalse(e.isElegivel());
        assertTrue(e.getJustificativa().contains("não está inscrito"));
        assertThrows(EstadoInvalidoException.class, () -> casoDeUso.emitir(participante.getId(), a.getId()));
    }

    @Test
    void inscritoSemPresencaNaoEhElegivelEVeAJustificativa() {
        Atividade a = novaAtividade(CriterioFrequencia.CHECK_IN_UNICO);
        inscrever(a);
        ElegibilidadeCertificado e = casoDeUso.consultarElegibilidade(participante.getId(), a.getId());
        assertFalse(e.isElegivel());
        assertTrue(e.getJustificativa().contains("presença não foi validada"));
        EstadoInvalidoException ex = assertThrows(EstadoInvalidoException.class,
                () -> casoDeUso.emitir(participante.getId(), a.getId()));
        assertEquals(e.getJustificativa(), ex.getMessage());
        assertTrue(certificados.buscarPorParticipanteEAtividade(participante.getId(), a.getId()).isEmpty());
    }

    @Test
    void inscricaoCanceladaNaoEhElegivel() {
        Atividade a = novaAtividade(CriterioFrequencia.CHECK_IN_UNICO);
        Inscricao i = inscrever(a);
        registrar(i, TipoMarcacao.CHECK_IN);
        i.cancelar();
        ElegibilidadeCertificado e = casoDeUso.consultarElegibilidade(participante.getId(), a.getId());
        assertFalse(e.isElegivel());
        assertTrue(e.getJustificativa().contains("cancelada"));
    }

    @Test
    void respeitaOCriterioDaAtividadeEntradaSaida() {
        Atividade a = novaAtividade(CriterioFrequencia.ENTRADA_SAIDA);
        Inscricao i = inscrever(a);
        registrar(i, TipoMarcacao.CHECK_IN);   // só entrada: ainda não vale
        assertFalse(casoDeUso.consultarElegibilidade(participante.getId(), a.getId()).isElegivel());
        registrar(i, TipoMarcacao.CHECK_OUT);  // entrada + saída: vale
        assertTrue(casoDeUso.consultarElegibilidade(participante.getId(), a.getId()).isElegivel());
    }

    @Test
    void comPresencaValidaEmiteCertificadoComTodosOsCampos() {
        Atividade a = novaAtividade(CriterioFrequencia.CHECK_IN_UNICO);
        registrar(inscrever(a), TipoMarcacao.CHECK_IN);

        Certificado c = casoDeUso.emitir(participante.getId(), a.getId());

        assertEquals("Maria Souza", c.getNomeParticipante());
        assertEquals("Introdução ao Java", c.getTituloAtividade());
        assertEquals("Anápolis", c.getCidadeEvento());
        assertEquals("Anápolis", c.getCidadeEmissao());
        assertEquals(LocalDateTime.of(2026, 11, 21, 16, 0), c.getEmitidoEm());
        assertEquals(LocalDateTime.of(2026, 11, 12, 8, 0), c.getInicio());
        assertEquals(LocalDateTime.of(2026, 11, 12, 10, 30), c.getFim());
        assertEquals(Duration.ofMinutes(150), c.cargaHoraria());
        assertEquals("Organizadora Teste", c.getNomeOrganizador());
        assertTrue(c.getCodigo().matches("[0-9A-F]{4}(-[0-9A-F]{4}){3}"), c.getCodigo());
        assertTrue(certificados.buscarPorCodigo(c.getCodigo().toLowerCase()).isPresent());
    }

    @Test
    void emitirDeNovoDevolveOMesmoCertificado() {
        Atividade a = novaAtividade(CriterioFrequencia.CHECK_IN_UNICO);
        registrar(inscrever(a), TipoMarcacao.CHECK_IN);

        Certificado primeiro = casoDeUso.emitir(participante.getId(), a.getId());
        Certificado segundo = casoDeUso.emitir(participante.getId(), a.getId());

        assertEquals(primeiro.getId(), segundo.getId());
        assertEquals(primeiro.getCodigo(), segundo.getCodigo());
    }

    @Test
    void certificadoJaEmitidoNaoEhRecalculadoDepois() {
        // RN-17: mudanças posteriores (aqui, cancelar a inscrição) não alteram o histórico.
        Atividade a = novaAtividade(CriterioFrequencia.CHECK_IN_UNICO);
        Inscricao i = inscrever(a);
        registrar(i, TipoMarcacao.CHECK_IN);
        Certificado emitido = casoDeUso.emitir(participante.getId(), a.getId());

        i.cancelar();

        assertEquals(emitido.getCodigo(), casoDeUso.emitir(participante.getId(), a.getId()).getCodigo());
    }

    @Test
    void atividadeInexistenteLancaNaoEncontrado() {
        assertThrows(RecursoNaoEncontradoException.class,
                () -> casoDeUso.consultarElegibilidade(participante.getId(), UUID.randomUUID()));
    }
}
