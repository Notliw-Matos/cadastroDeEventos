package application;

import domain.exception.AcessoNegadoException;
import domain.exception.EstadoInvalidoException;
import domain.exception.RecursoNaoEncontradoException;
import domain.model.Evento;
import domain.model.Usuario;
import infrastructure.memoria.EventoRepositoryEmMemoria;
import infrastructure.memoria.UsuarioRepositoryEmMemoria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import support.Fabrica;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** RN-04 / RN-18: só quem gerencia o evento o publica ou encerra; o painel lista só o que cabe a cada perfil. */
class AlterarEstadoEventoUseCaseTest {

    private EventoRepositoryEmMemoria eventos;
    private AlterarEstadoEventoUseCase estado;
    private ListarMeusEventosUseCase meusEventos;
    private Usuario dono, outro, admin, participante;
    private Evento evento;

    @BeforeEach
    void preparar() {
        UsuarioRepositoryEmMemoria usuarios = new UsuarioRepositoryEmMemoria();
        eventos = new EventoRepositoryEmMemoria();
        estado = new AlterarEstadoEventoUseCase(eventos, usuarios);
        meusEventos = new ListarMeusEventosUseCase(eventos, usuarios);

        dono = Fabrica.usuario("dono@exemplo.com", Usuario.Perfil.ORGANIZADOR);
        outro = Fabrica.usuario("outro@exemplo.com", Usuario.Perfil.ORGANIZADOR);
        admin = Fabrica.usuario("admin@exemplo.com", Usuario.Perfil.ADMINISTRADOR);
        participante = Fabrica.usuario("part@exemplo.com", Usuario.Perfil.PARTICIPANTE);
        for (Usuario u : new Usuario[] { dono, outro, admin, participante }) usuarios.salvar(u);

        evento = Evento.novo(dono.getId(), "Evento", null, Fabrica.intervalo(1, 8, 18), "Sala");
        eventos.salvar(evento);
    }

    @Test
    void donoPublicaEEncerra() {
        assertEquals(Evento.Estado.PUBLICADO, estado.publicar(dono.getId(), evento.getId()).getEstado());
        assertEquals(1, eventos.listarPublicados().size());
        assertEquals(Evento.Estado.ENCERRADO, estado.encerrar(dono.getId(), evento.getId()).getEstado());
        assertTrue(eventos.listarPublicados().isEmpty());
    }

    @Test
    void administradorTambemPublica() {
        assertEquals(Evento.Estado.PUBLICADO, estado.publicar(admin.getId(), evento.getId()).getEstado());
    }

    @Test
    void outroOrganizadorEParticipanteSaoBarrados() {
        assertThrows(AcessoNegadoException.class, () -> estado.publicar(outro.getId(), evento.getId()));
        assertThrows(AcessoNegadoException.class, () -> estado.publicar(participante.getId(), evento.getId()));
        assertEquals(Evento.Estado.RASCUNHO, eventos.buscarPorId(evento.getId()).orElseThrow().getEstado());
    }

    @Test
    void naoEncerraRascunhoNemReabreEncerrado() {
        assertThrows(EstadoInvalidoException.class, () -> estado.encerrar(dono.getId(), evento.getId()));
        estado.publicar(dono.getId(), evento.getId());
        estado.encerrar(dono.getId(), evento.getId());
        assertThrows(EstadoInvalidoException.class, () -> estado.publicar(dono.getId(), evento.getId()));
    }

    @Test
    void eventoOuUsuarioInexistenteLancaNaoEncontrado() {
        assertThrows(RecursoNaoEncontradoException.class, () -> estado.publicar(dono.getId(), UUID.randomUUID()));
        assertThrows(RecursoNaoEncontradoException.class, () -> estado.publicar(UUID.randomUUID(), evento.getId()));
    }

    @Test
    void painelMostraSoOsDoOrganizadorETodosParaOAdmin() {
        assertEquals(1, meusEventos.executar(dono.getId()).size());
        assertEquals(0, meusEventos.executar(outro.getId()).size());
        assertEquals(1, meusEventos.executar(admin.getId()).size());
        assertThrows(AcessoNegadoException.class, () -> meusEventos.executar(participante.getId()));
    }
}
