package application;

import domain.exception.RecursoNaoEncontradoException;
import domain.model.Evento;
import domain.model.Usuario;
import domain.ports.EventoRepository;
import domain.ports.UsuarioRepository;

import java.util.UUID;

/**
 * RN-04: o estado do evento (RASCUNHO -> PUBLICADO -> ENCERRADO) controla visibilidade e inscrições.
 * Só quem gerencia o evento (organizador dono ou administrador) muda o estado (RN-18); as regras de
 * transição ficam no próprio {@link Evento}.
 */
public class AlterarEstadoEventoUseCase {

    private final EventoRepository eventoRepository;
    private final UsuarioRepository usuarioRepository;

    public AlterarEstadoEventoUseCase(EventoRepository eventoRepository, UsuarioRepository usuarioRepository) {
        this.eventoRepository = eventoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    public Evento publicar(UUID solicitanteId, UUID eventoId) {
        Evento evento = carregarAutorizado(solicitanteId, eventoId);
        evento.publicar();
        eventoRepository.salvar(evento);
        return evento;
    }

    public Evento encerrar(UUID solicitanteId, UUID eventoId) {
        Evento evento = carregarAutorizado(solicitanteId, eventoId);
        evento.encerrar();
        eventoRepository.salvar(evento);
        return evento;
    }

    private Evento carregarAutorizado(UUID solicitanteId, UUID eventoId) {
        Usuario solicitante = usuarioRepository.buscarPorId(solicitanteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));
        Evento evento = eventoRepository.buscarPorId(eventoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Evento não encontrado."));
        evento.exigirGerenciadoPor(solicitante);
        return evento;
    }
}
