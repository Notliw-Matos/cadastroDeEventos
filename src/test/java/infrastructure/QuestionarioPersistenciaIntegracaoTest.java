package infrastructure;

import domain.model.Atividade;
import domain.model.Evento;
import domain.model.Usuario;
import domain.model.avaliacao.Pergunta;
import domain.model.avaliacao.Questionario;
import domain.model.avaliacao.RespostaQuestionario;
import domain.model.avaliacao.TipoPergunta;
import domain.vo.Email;
import domain.vo.IntervaloTempo;
import domain.vo.Vagas;
import infrastructure.persistence.AtividadeRepositoryDatabase;
import infrastructure.persistence.ConexaoDatabase;
import infrastructure.persistence.EventoRepositoryDatabase;
import infrastructure.persistence.QuestionarioRepositoryDatabase;
import infrastructure.persistence.RespostaQuestionarioRepositoryDatabase;
import infrastructure.persistence.UsuarioRepositoryDatabase;
import infrastructure.security.BCryptPasswordHasher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integração com Postgres real para questionários e respostas (exige Database/09_questionarios.sql aplicado).
 * Só roda com DB_URL/DB_USER/DB_PASSWORD definidos; tudo que cria é apagado no final.
 */
@EnabledIfEnvironmentVariable(named = "DB_PASSWORD", matches = ".+")
class QuestionarioPersistenciaIntegracaoTest {

    private final UsuarioRepositoryDatabase usuarios = new UsuarioRepositoryDatabase();
    private final EventoRepositoryDatabase eventos = new EventoRepositoryDatabase();
    private final AtividadeRepositoryDatabase atividades = new AtividadeRepositoryDatabase();
    private final QuestionarioRepositoryDatabase questionarios = new QuestionarioRepositoryDatabase();
    private final RespostaQuestionarioRepositoryDatabase respostas = new RespostaQuestionarioRepositoryDatabase();
    private final BCryptPasswordHasher hasher = new BCryptPasswordHasher();

    private final List<UUID> usuariosCriados = new ArrayList<>();
    private final List<UUID> eventosCriados = new ArrayList<>();
    private final List<UUID> atividadesCriadas = new ArrayList<>();

    @AfterEach
    void limpar() throws Exception {
        try (Connection c = ConexaoDatabase.getConnection()) {
            // aval_* caem em cascata ao apagar a atividade; depois evento e usuários.
            apagar(c, "atividades", atividadesCriadas);
            apagar(c, "eventos", eventosCriados);
            apagar(c, "usuarios", usuariosCriados);
        }
    }

    private void apagar(Connection c, String tabela, List<UUID> ids) throws Exception {
        for (UUID id : ids) {
            try (PreparedStatement s = c.prepareStatement("DELETE FROM " + tabela + " WHERE id = ?")) {
                s.setObject(1, id);
                s.executeUpdate();
            }
        }
    }

    private Usuario novoUsuario(Usuario.Perfil perfil) {
        Usuario u = new Usuario(null, "Usuario IT", new Email("it." + UUID.randomUUID() + "@exemplo-teste.com"),
                hasher.hash("Senha123"), perfil);
        usuarios.salvar(u);
        usuariosCriados.add(u.getId());
        return u;
    }

    private Atividade novaAtividade() {
        Usuario org = novoUsuario(Usuario.Perfil.ORGANIZADOR);
        LocalDateTime inicio = LocalDateTime.of(2026, 11, 10, 9, 0);
        Evento evento = Evento.novo(org.getId(), "Evento IT", null, new IntervaloTempo(inicio, inicio.plusHours(8)), "x");
        eventosCriados.add(evento.getId());
        eventos.salvar(evento);
        Atividade atividade = Atividade.nova(evento.getId(), "Atividade IT", Atividade.TipoAtividade.PALESTRA,
                new IntervaloTempo(inicio, inicio.plusHours(1)), Vagas.limitadas(10));
        atividadesCriadas.add(atividade.getId());
        atividades.salvar(atividade);
        return atividade;
    }

    private Questionario novoQuestionario(UUID atividadeId) {
        return new Questionario(null, atividadeId, "Avaliação IT", Arrays.asList(
                new Pergunta(null, "O que achou?", TipoPergunta.TEXTO_LIVRE, null),
                new Pergunta(null, "Qual formato prefere?", TipoPergunta.ESCOLHA_UNICA, Arrays.asList("Presencial", "Online")),
                new Pergunta(null, "Nota de 1 a 10", TipoPergunta.ESCALA_NUMERICA, null)));
    }

    @Test
    void questionarioVoltaIgualComPerguntasNaMesmaOrdemEComOpcoes() {
        Atividade atividade = novaAtividade();
        Questionario q = novoQuestionario(atividade.getId());
        questionarios.salvar(q);

        Questionario lido = questionarios.buscarPorId(q.getId()).orElseThrow(AssertionError::new);
        assertEquals("Avaliação IT", lido.getTitulo());
        assertEquals(atividade.getId(), lido.getAtividadeId());
        assertEquals(3, lido.getPerguntas().size());
        for (int i = 0; i < 3; i++) {
            assertEquals(q.getPerguntas().get(i).getId(), lido.getPerguntas().get(i).getId());
            assertEquals(q.getPerguntas().get(i).getTipo(), lido.getPerguntas().get(i).getTipo());
        }
        assertEquals(Arrays.asList("Presencial", "Online"), lido.getPerguntas().get(1).getOpcoes());
        assertTrue(lido.getPerguntas().get(0).getOpcoes().isEmpty());
        assertEquals(1, questionarios.listarPorAtividade(atividade.getId()).size());
    }

    @Test
    void respostaPersisteEBancoImpedeSegundaRespostaDoMesmoParticipante() {
        Atividade atividade = novaAtividade();
        Questionario q = novoQuestionario(atividade.getId());
        questionarios.salvar(q);
        Usuario participante = novoUsuario(Usuario.Perfil.PARTICIPANTE);

        Map<UUID, String> valores = new LinkedHashMap<>();
        valores.put(q.getPerguntas().get(0).getId(), "Muito bom");
        valores.put(q.getPerguntas().get(1).getId(), "Online");
        valores.put(q.getPerguntas().get(2).getId(), "9");
        RespostaQuestionario r = RespostaQuestionario.criar(null, q, participante.getId(), valores);
        respostas.salvar(r);

        RespostaQuestionario lida = respostas.buscarPorParticipanteEQuestionario(participante.getId(), q.getId())
                .orElseThrow(AssertionError::new);
        assertEquals(r.getId(), lida.getId());
        assertEquals(3, lida.getRespostas().size());
        assertEquals(1, respostas.listarPorQuestionario(q.getId()).size());
        assertFalse(respostas.buscarPorParticipanteEQuestionario(UUID.randomUUID(), q.getId()).isPresent());

        RespostaQuestionario segunda = RespostaQuestionario.criar(null, q, participante.getId(), valores);
        assertThrows(RuntimeException.class, () -> respostas.salvar(segunda));
        // a tentativa falha inteira (transação): continua só uma resposta
        assertEquals(1, respostas.listarPorQuestionario(q.getId()).size());
    }
}
