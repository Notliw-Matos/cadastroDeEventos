package infrastructure.persistence;

import domain.model.avaliacao.Resposta;
import domain.model.avaliacao.RespostaQuestionario;
import domain.ports.RespostaQuestionarioRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Adaptador de saída (Postgres) para respostas de questionário. Tabelas: aval_respostas_questionario
 * (um "envelope" por participante x questionário, com UNIQUE — RN-14) e aval_respostas (uma linha por pergunta).
 */
public class RespostaQuestionarioRepositoryDatabase implements RespostaQuestionarioRepository {

    @Override
    public void salvar(RespostaQuestionario r) {
        try (Connection conn = ConexaoDatabase.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement st = conn.prepareStatement(
                        "INSERT INTO aval_respostas_questionario (id, questionario_id, participante_id) VALUES (?, ?, ?)")) {
                    st.setObject(1, r.getId());
                    st.setObject(2, r.getQuestionarioId());
                    st.setObject(3, r.getParticipanteId());
                    st.executeUpdate();
                }
                try (PreparedStatement st = conn.prepareStatement(
                        "INSERT INTO aval_respostas (id, resposta_questionario_id, pergunta_id, valor) VALUES (?, ?, ?, ?)")) {
                    for (Resposta item : r.getRespostas()) {
                        st.setObject(1, item.getId());
                        st.setObject(2, r.getId());
                        st.setObject(3, item.getPerguntaId());
                        st.setString(4, item.getValor());
                        st.executeUpdate();
                    }
                }
                conn.commit();
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao salvar resposta de questionário no banco: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<RespostaQuestionario> buscarPorParticipanteEQuestionario(UUID participanteId, UUID questionarioId) {
        try (Connection conn = ConexaoDatabase.getConnection();
             PreparedStatement st = conn.prepareStatement(
                     "SELECT id, questionario_id, participante_id FROM aval_respostas_questionario " +
                     "WHERE participante_id = ? AND questionario_id = ?")) {
            st.setObject(1, participanteId);
            st.setObject(2, questionarioId);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() ? Optional.of(montar(conn, rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao buscar resposta de questionário: " + e.getMessage(), e);
        }
    }

    @Override
    public List<RespostaQuestionario> listarPorQuestionario(UUID questionarioId) {
        List<RespostaQuestionario> resultado = new ArrayList<>();
        try (Connection conn = ConexaoDatabase.getConnection();
             PreparedStatement st = conn.prepareStatement(
                     "SELECT id, questionario_id, participante_id FROM aval_respostas_questionario " +
                     "WHERE questionario_id = ? ORDER BY criado_em")) {
            st.setObject(1, questionarioId);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) resultado.add(montar(conn, rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao listar respostas do questionário: " + e.getMessage(), e);
        }
        return resultado;
    }

    private RespostaQuestionario montar(Connection conn, ResultSet rs) throws SQLException {
        UUID id = rs.getObject("id", UUID.class);
        List<Resposta> itens = new ArrayList<>();
        try (PreparedStatement st = conn.prepareStatement(
                "SELECT id, pergunta_id, valor FROM aval_respostas WHERE resposta_questionario_id = ?")) {
            st.setObject(1, id);
            try (ResultSet ir = st.executeQuery()) {
                while (ir.next()) {
                    itens.add(new Resposta(ir.getObject("id", UUID.class),
                            ir.getObject("pergunta_id", UUID.class), ir.getString("valor")));
                }
            }
        }
        return RespostaQuestionario.reconstituir(id, rs.getObject("questionario_id", UUID.class),
                rs.getObject("participante_id", UUID.class), itens);
    }
}
