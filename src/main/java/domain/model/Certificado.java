package domain.model;

import domain.exception.ValorInvalidoException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Certificado de participação em UMA atividade (RF-33). É um "retrato" do momento da emissão:
 * nome, título, horários e cidade ficam gravados aqui, então mudar a atividade ou o nome do
 * usuário depois NÃO altera um certificado já emitido (RN-17).
 *
 * O {@code codigo} é o identificador verificável impresso no PDF: qualquer pessoa pode conferir
 * a autenticidade em GET /api/certificados/{codigo}/verificacao.
 */
public class Certificado {

    private final UUID id;
    private final String codigo;
    private final UUID participanteId;
    private final UUID atividadeId;
    private final UUID eventoId;
    private final String nomeParticipante;
    private final String tituloAtividade;
    private final Atividade.TipoAtividade tipoAtividade;
    private final String cidadeEvento;
    private final LocalDateTime inicio;
    private final LocalDateTime fim;
    private final String nomeOrganizador;   // pode ser nulo (organizador removido): o PDF usa um texto padrão
    private final String cidadeEmissao;
    private final LocalDateTime emitidoEm;

    /** Construtor completo: usado também para reconstituir o certificado a partir do banco. */
    public Certificado(UUID id, String codigo, UUID participanteId, UUID atividadeId, UUID eventoId,
                       String nomeParticipante, String tituloAtividade, Atividade.TipoAtividade tipoAtividade,
                       String cidadeEvento, LocalDateTime inicio, LocalDateTime fim, String nomeOrganizador,
                       String cidadeEmissao, LocalDateTime emitidoEm) {
        exigirTexto(codigo, "código de verificação");
        exigirTexto(nomeParticipante, "nome do participante");
        exigirTexto(tituloAtividade, "título da atividade");
        exigirTexto(cidadeEvento, "cidade do evento");
        exigirTexto(cidadeEmissao, "cidade de emissão");
        if (participanteId == null || atividadeId == null || eventoId == null) {
            throw new ValorInvalidoException("Certificado precisa de participante, atividade e evento.");
        }
        if (tipoAtividade == null || inicio == null || fim == null || emitidoEm == null) {
            throw new ValorInvalidoException("Certificado precisa de tipo, horários e data de emissão.");
        }
        if (!fim.isAfter(inicio)) {
            throw new ValorInvalidoException("O fim da atividade deve ser posterior ao início.");
        }
        this.id = id != null ? id : UUID.randomUUID();
        this.codigo = codigo.trim();
        this.participanteId = participanteId;
        this.atividadeId = atividadeId;
        this.eventoId = eventoId;
        this.nomeParticipante = nomeParticipante.trim();
        this.tituloAtividade = tituloAtividade.trim();
        this.tipoAtividade = tipoAtividade;
        this.cidadeEvento = cidadeEvento.trim();
        this.inicio = inicio;
        this.fim = fim;
        this.nomeOrganizador = nomeOrganizador;
        this.cidadeEmissao = cidadeEmissao.trim();
        this.emitidoEm = emitidoEm;
    }

    /** Certificado novo: gera id e um código de verificação aleatório (formato XXXX-XXXX-XXXX-XXXX). */
    public static Certificado emitir(Usuario participante, Atividade atividade, Evento evento, String cidadeEvento,
                                     String nomeOrganizador, String cidadeEmissao, LocalDateTime agora) {
        return new Certificado(null, gerarCodigo(), participante.getId(), atividade.getId(), evento.getId(),
                participante.getNome(), atividade.getTitulo(), atividade.getTipo(), cidadeEvento,
                atividade.getIntervalo().getInicio(), atividade.getIntervalo().getFim(), nomeOrganizador,
                cidadeEmissao, agora);
    }

    /** Carga horária = horário final menos horário inicial da atividade. */
    public Duration cargaHoraria() {
        return Duration.between(inicio, fim);
    }

    private static String gerarCodigo() {
        String hex = UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
        return hex.substring(0, 4) + "-" + hex.substring(4, 8) + "-" + hex.substring(8, 12) + "-" + hex.substring(12);
    }

    private static void exigirTexto(String valor, String campo) {
        if (valor == null || valor.trim().isEmpty()) {
            throw new ValorInvalidoException("O " + campo + " do certificado é obrigatório.");
        }
    }

    public UUID getId() { return id; }
    public String getCodigo() { return codigo; }
    public UUID getParticipanteId() { return participanteId; }
    public UUID getAtividadeId() { return atividadeId; }
    public UUID getEventoId() { return eventoId; }
    public String getNomeParticipante() { return nomeParticipante; }
    public String getTituloAtividade() { return tituloAtividade; }
    public Atividade.TipoAtividade getTipoAtividade() { return tipoAtividade; }
    public String getCidadeEvento() { return cidadeEvento; }
    public LocalDateTime getInicio() { return inicio; }
    public LocalDateTime getFim() { return fim; }
    public String getNomeOrganizador() { return nomeOrganizador; }
    public String getCidadeEmissao() { return cidadeEmissao; }
    public LocalDateTime getEmitidoEm() { return emitidoEm; }
}
