package application;

import domain.exception.RecursoNaoEncontradoException;
import domain.model.Evento;
import domain.model.Usuario;
import domain.ports.EventoRepository;
import domain.ports.UsuarioRepository;

import java.util.List;
import java.util.UUID;

/**
 * Painel de quem gerencia eventos: o organizador vê os SEUS eventos (rascunhos e encerrados
 * inclusive); o administrador vê todos (RN-18). Participante não tem painel: AcessoNegadoException.
 */
public class ListarMeusEventosUseCase {

    private final EventoRepository eventoRepository;
    private final UsuarioRepository usuarioRepository;

    public ListarMeusEventosUseCase(EventoRepository eventoRepository, UsuarioRepository usuarioRepository) {
        this.eventoRepository = eventoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    public List<Evento> executar(UUID solicitanteId) {
        Usuario solicitante = usuarioRepository.buscarPorId(solicitanteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));
        solicitante.exigirPermissaoParaGerenciarEventos();
        return solicitante.isAdministrador()
                ? eventoRepository.listarTodos()
                : eventoRepository.listarPorOrganizador(solicitante.getId());
    }
}
