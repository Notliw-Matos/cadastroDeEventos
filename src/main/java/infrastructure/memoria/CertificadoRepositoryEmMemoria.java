package infrastructure.memoria;

import domain.model.Certificado;
import domain.ports.CertificadoRepository;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class CertificadoRepositoryEmMemoria implements CertificadoRepository {
    private final Map<UUID, Certificado> porId = new ConcurrentHashMap<>();

    @Override
    public void salvar(Certificado certificado) {
        porId.put(certificado.getId(), certificado);
    }

    @Override
    public Optional<Certificado> buscarPorParticipanteEAtividade(UUID participanteId, UUID atividadeId) {
        return porId.values().stream()
                .filter(c -> c.getParticipanteId().equals(participanteId) && c.getAtividadeId().equals(atividadeId))
                .findFirst();
    }

    @Override
    public Optional<Certificado> buscarPorCodigo(String codigo) {
        if (codigo == null) return Optional.empty();
        return porId.values().stream().filter(c -> c.getCodigo().equalsIgnoreCase(codigo.trim())).findFirst();
    }
}
