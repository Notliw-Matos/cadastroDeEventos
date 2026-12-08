package application;

import domain.exception.EstadoInvalidoException;
import domain.exception.RecursoNaoEncontradoException;
import domain.model.Atividade;
import domain.model.Certificado;
import domain.model.Evento;
import domain.model.Inscricao;
import domain.model.Usuario;
import domain.ports.AtividadeRepository;
import domain.ports.CertificadoRepository;
import domain.ports.EventoRepository;
import domain.ports.InscricaoRepository;
import domain.ports.RegistroFrequenciaRepository;
import domain.ports.UsuarioRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * RF-33 / RN-16 / RN-17 / CA-08. O participante emite o certificado de uma atividade quando tem
 * presença VÁLIDA nela (o critério é o da própria atividade: check-in único, entrada/saída ou
 * manual — o mesmo de RF-23). Emitir de novo devolve o mesmo certificado, com o mesmo código.
 */
public class EmitirCertificadoUseCase {

    /** Cidade impressa na linha de data ("Anápolis, 21 de novembro de 2026."). */
    public static final String CIDADE_EMISSAO = "Anápolis";

    /**
     * O modelo de Evento ainda não tem um campo "cidade" (só local/modalidade em texto livre).
     * Até existir, a cidade do evento é este padrão — ponto de evolução, ver docs.
     */
    public static final String CIDADE_EVENTO_PADRAO = "Anápolis";

    private final InscricaoRepository inscricaoRepository;
    private final AtividadeRepository atividadeRepository;
    private final EventoRepository eventoRepository;
    private final UsuarioRepository usuarioRepository;
    private final RegistroFrequenciaRepository registroFrequenciaRepository;
    private final CertificadoRepository certificadoRepository;
    private final Clock relogio;

    public EmitirCertificadoUseCase(InscricaoRepository inscricaoRepository, AtividadeRepository atividadeRepository,
                                    EventoRepository eventoRepository, UsuarioRepository usuarioRepository,
                                    RegistroFrequenciaRepository registroFrequenciaRepository,
                                    CertificadoRepository certificadoRepository) {
        this(inscricaoRepository, atividadeRepository, eventoRepository, usuarioRepository,
                registroFrequenciaRepository, certificadoRepository, Clock.system(Evento.FUSO_PADRAO));
    }

    /** O relógio é injetável para os testes controlarem a "data de hoje". */
    public EmitirCertificadoUseCase(InscricaoRepository inscricaoRepository, AtividadeRepository atividadeRepository,
                                    EventoRepository eventoRepository, UsuarioRepository usuarioRepository,
                                    RegistroFrequenciaRepository registroFrequenciaRepository,
                                    CertificadoRepository certificadoRepository, Clock relogio) {
        this.inscricaoRepository = inscricaoRepository;
        this.atividadeRepository = atividadeRepository;
        this.eventoRepository = eventoRepository;
        this.usuarioRepository = usuarioRepository;
        this.registroFrequenciaRepository = registroFrequenciaRepository;
        this.certificadoRepository = certificadoRepository;
        this.relogio = relogio;
    }

    /** CA-08: diz se o participante pode emitir e, se não puder, o motivo. */
    public ElegibilidadeCertificado consultarElegibilidade(UUID participanteId, UUID atividadeId) {
        Atividade atividade = buscarAtividade(atividadeId);

        Optional<Inscricao> inscricao = inscricaoRepository.buscarPorParticipanteEAtividade(participanteId, atividadeId);
        if (!inscricao.isPresent()) {
            return ElegibilidadeCertificado.inelegivel("Você não está inscrito nesta atividade.");
        }
        if (!inscricao.get().isAtiva()) {
            return ElegibilidadeCertificado.inelegivel("Sua inscrição está cancelada.");
        }
        boolean presente = atividade.presencaValida(registroFrequenciaRepository.listarPorInscricao(inscricao.get().getId()));
        if (!presente) {
            return ElegibilidadeCertificado.inelegivel(
                    "Sua presença não foi validada nesta atividade. O certificado só é emitido para quem teve presença registrada.");
        }
        return ElegibilidadeCertificado.elegivel();
    }

    /** Emite (ou devolve o já emitido). Lança {@link EstadoInvalidoException} com a justificativa se inelegível. */
    public Certificado emitir(UUID participanteId, UUID atividadeId) {
        // RN-17: um certificado já emitido nunca é recalculado nem alterado.
        Optional<Certificado> existente = certificadoRepository.buscarPorParticipanteEAtividade(participanteId, atividadeId);
        if (existente.isPresent()) return existente.get();

        ElegibilidadeCertificado elegibilidade = consultarElegibilidade(participanteId, atividadeId);
        if (!elegibilidade.isElegivel()) {
            throw new EstadoInvalidoException(elegibilidade.getJustificativa());
        }

        Usuario participante = usuarioRepository.buscarPorId(participanteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));
        Atividade atividade = buscarAtividade(atividadeId);
        Evento evento = eventoRepository.buscarPorId(atividade.getEventoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Evento não encontrado."));
        String nomeOrganizador = usuarioRepository.buscarPorId(evento.getOrganizadorId())
                .map(Usuario::getNome).orElse(null);

        Certificado certificado = Certificado.emitir(participante, atividade, evento, CIDADE_EVENTO_PADRAO,
                nomeOrganizador, CIDADE_EMISSAO, LocalDateTime.now(relogio));
        certificadoRepository.salvar(certificado);
        return certificado;
    }

    private Atividade buscarAtividade(UUID atividadeId) {
        return atividadeRepository.buscarPorId(atividadeId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Atividade não encontrada."));
    }
}
