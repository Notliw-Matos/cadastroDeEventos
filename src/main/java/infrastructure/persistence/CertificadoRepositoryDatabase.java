package infrastructure.persistence;

import domain.model.Atividade;
import domain.model.Certificado;
import domain.ports.CertificadoRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/** Adaptador de saída (Postgres). Tabela criada por Database/10_certificados_emitidos.sql. */
public class CertificadoRepositoryDatabase implements CertificadoRepository {

    private static final String SELECT_BASE =
            "SELECT id, codigo, participante_id, atividade_id, evento_id, nome_participante, titulo_atividade, " +
            "tipo_atividade, cidade_evento, data_hora_inicio, data_hora_fim, nome_organizador, cidade_emissao, " +
            "emitido_em FROM certificados_emitidos ";

    @Override
    public void salvar(Certificado c) {
        // Certificado é imutável depois de emitido (RN-17): se o id já existe, não sobrescreve nada.
        String sql = "INSERT INTO certificados_emitidos (id, codigo, participante_id, atividade_id, evento_id, " +
                     "nome_participante, titulo_atividade, tipo_atividade, cidade_evento, data_hora_inicio, " +
                     "data_hora_fim, nome_organizador, cidade_emissao, emitido_em) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT (id) DO NOTHING";
        try (Connection conn = ConexaoDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setObject(1, c.getId());
            stmt.setString(2, c.getCodigo());
            stmt.setObject(3, c.getParticipanteId());
            stmt.setObject(4, c.getAtividadeId());
            stmt.setObject(5, c.getEventoId());
            stmt.setString(6, c.getNomeParticipante());
            stmt.setString(7, c.getTituloAtividade());
            stmt.setString(8, c.getTipoAtividade().name());
            stmt.setString(9, c.getCidadeEvento());
            stmt.setObject(10, c.getInicio());
            stmt.setObject(11, c.getFim());
            stmt.setString(12, c.getNomeOrganizador());
            stmt.setString(13, c.getCidadeEmissao());
            stmt.setObject(14, c.getEmitidoEm());
            stmt.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao salvar certificado no banco: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Certificado> buscarPorParticipanteEAtividade(UUID participanteId, UUID atividadeId) {
        try (Connection conn = ConexaoDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(SELECT_BASE + "WHERE participante_id = ? AND atividade_id = ?")) {
            stmt.setObject(1, participanteId);
            stmt.setObject(2, atividadeId);
            return primeiro(stmt);
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao buscar certificado: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Certificado> buscarPorCodigo(String codigo) {
        if (codigo == null) return Optional.empty();
        try (Connection conn = ConexaoDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(SELECT_BASE + "WHERE upper(codigo) = upper(?)")) {
            stmt.setString(1, codigo.trim());
            return primeiro(stmt);
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao buscar certificado: " + e.getMessage(), e);
        }
    }

    private Optional<Certificado> primeiro(PreparedStatement stmt) throws SQLException {
        try (ResultSet rs = stmt.executeQuery()) {
            return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
        }
    }

    private Certificado mapear(ResultSet rs) throws SQLException {
        return new Certificado(
                rs.getObject("id", UUID.class),
                rs.getString("codigo"),
                rs.getObject("participante_id", UUID.class),
                rs.getObject("atividade_id", UUID.class),
                rs.getObject("evento_id", UUID.class),
                rs.getString("nome_participante"),
                rs.getString("titulo_atividade"),
                Atividade.TipoAtividade.valueOf(rs.getString("tipo_atividade")),
                rs.getString("cidade_evento"),
                rs.getObject("data_hora_inicio", LocalDateTime.class),
                rs.getObject("data_hora_fim", LocalDateTime.class),
                rs.getString("nome_organizador"),
                rs.getString("cidade_emissao"),
                rs.getObject("emitido_em", LocalDateTime.class));
    }
}
