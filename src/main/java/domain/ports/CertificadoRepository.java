package domain.ports;

import domain.model.Certificado;

import java.util.Optional;
import java.util.UUID;

public interface CertificadoRepository {
    void salvar(Certificado certificado);

    /** Um participante tem no máximo um certificado por atividade: emitir de novo devolve o mesmo (RN-17). */
    Optional<Certificado> buscarPorParticipanteEAtividade(UUID participanteId, UUID atividadeId);

    /** Verificação pública: acha o certificado pelo código impresso no PDF. */
    Optional<Certificado> buscarPorCodigo(String codigo);
}
