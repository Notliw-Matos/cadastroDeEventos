package infrastructure.persistence;

import domain.model.avaliacao.Pergunta;
import domain.model.avaliacao.Questionario;
import domain.model.avaliacao.TipoPergunta;
import domain.ports.QuestionarioRepository;

import java.sql.Array;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Adaptador de saída (Postgres) para questionários. Tabelas: aval_questionarios e aval_perguntas
 * (ver Database/09_questionarios.sql). As opções de ESCOLHA_UNICA ficam num array text[] da própria pergunta.
 *
 * O Questionario é imutável no domínio; salvar de novo o mesmo id substitui as perguntas.
 */
public class QuestionarioRepositoryDatabase implements QuestionarioRepository {

    @Override
    public void salvar(Questionario q) {
        try (Connection conn = ConexaoDatabase.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement st = conn.prepareStatement(
                        "INSERT INTO aval_questionarios (id, atividade_id, titulo) VALUES (?, ?, ?) " +
                        "ON CONFLICT (id) DO UPDATE SET titulo = EXCLUDED.titulo")) {
                    st.setObject(1, q.getId());
                    st.setObject(2, q.getAtividadeId());
                    st.setString(3, q.getTitulo());
                    st.executeUpdate();
                }
                try (PreparedStatement st = conn.prepareStatement(
                        "DELETE FROM aval_perguntas WHERE questionario_id = ?")) {
                    st.setObject(1, q.getId());
                    st.executeUpdate();
                }
                try (PreparedStatement st = conn.prepareStatement(
                        "INSERT INTO aval_perguntas (id, questionario_id, ordem, enunciado, tipo, opcoes) " +
                        "VALUES (?, ?, ?, ?, ?, ?)")) {
                    int ordem = 0;
                    for (Pergunta p : q.getPerguntas()) {
                        st.setObject(1, p.getId());
                        st.setObject(2, q.getId());
                        st.setInt(3, ordem++);
                        st.setString(4, p.getEnunciado());
                        st.setString(5, p.getTipo().name());
                        st.setArray(6, conn.createArrayOf("text", p.getOpcoes().toArray(new String[0])));
                        st.executeUpdate();
                    }
                }
                conn.commit();
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao salvar questionário no banco: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Questionario> buscarPorId(UUID id) {
        try (Connection conn = ConexaoDatabase.getConnection();
             PreparedStatement st = conn.prepareStatement(
                     "SELECT id, atividade_id, titulo FROM aval_questionarios WHERE id = ?")) {
            st.setObject(1, id);
            try (ResultSet rs = st.executeQuery()) {
                return rs.next() ? Optional.of(montar(conn, rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao buscar questionário: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Questionario> listarPorAtividade(UUID atividadeId) {
        List<Questionario> resultado = new ArrayList<>();
        try (Connection conn = ConexaoDatabase.getConnection();
             PreparedStatement st = conn.prepareStatement(
                     "SELECT id, atividade_id, titulo FROM aval_questionarios WHERE atividade_id = ? ORDER BY titulo")) {
            st.setObject(1, atividadeId);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) resultado.add(montar(conn, rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao listar questionários: " + e.getMessage(), e);
        }
        return resultado;
    }

    private Questionario montar(Connection conn, ResultSet rs) throws SQLException {
        UUID id = rs.getObject("id", UUID.class);
        List<Pergunta> perguntas = new ArrayList<>();
        try (PreparedStatement st = conn.prepareStatement(
                "SELECT id, enunciado, tipo, opcoes FROM aval_perguntas WHERE questionario_id = ? ORDER BY ordem")) {
            st.setObject(1, id);
            try (ResultSet pr = st.executeQuery()) {
                while (pr.next()) {
                    Array arr = pr.getArray("opcoes");
                    List<String> opcoes = arr == null
                            ? new ArrayList<>()
                            : new ArrayList<>(Arrays.asList((String[]) arr.getArray()));
                    perguntas.add(new Pergunta(
                            pr.getObject("id", UUID.class),
                            pr.getString("enunciado"),
                            TipoPergunta.valueOf(pr.getString("tipo")),
                            opcoes));
                }
            }
        }
        return new Questionario(id, rs.getObject("atividade_id", UUID.class), rs.getString("titulo"), perguntas);
    }
}
