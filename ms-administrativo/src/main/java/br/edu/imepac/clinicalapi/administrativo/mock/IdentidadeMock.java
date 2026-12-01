package br.edu.imepac.clinicalapi.administrativo.mock;

import br.edu.imepac.clinicalapi.administrativo.identidade.ProvedorIdentidade;
import br.edu.imepac.clinicalapi.common.exception.BusinessRuleException;
import br.edu.imepac.clinicalapi.common.exception.ConflictException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Perfil "mock": Keycloak em memória no lugar do {@code KeycloakProvedorIdentidade}. Guarda login, nome, e-mail,
 * situação e grupos de cada usuário; os grupos válidos são os de {@link MockAcessos}. A senha é aceita e ignorada.
 */
@Component
@Profile("mock")
public class IdentidadeMock implements ProvedorIdentidade {

    private static final Logger log = LoggerFactory.getLogger(IdentidadeMock.class);

    private final Map<String, Usuario> usuarios = new ConcurrentHashMap<>();

    @Override
    public String criarUsuario(NovoUsuario novo) {
        validarGrupos(novo.grupos());
        boolean loginEmUso = usuarios.values().stream().anyMatch(u -> u.login.equals(novo.login()));
        if (loginEmUso) {
            throw new ConflictException("Já existe usuário com o login informado");
        }
        String id = UUID.randomUUID().toString();
        registrar(id, novo.login(), novo.nome(), novo.email(), novo.ativo(), novo.grupos());
        log.info("[mock-keycloak] usuário {} criado (login {}, grupos {})", id, novo.login(), novo.grupos());
        return id;
    }

    /** Usado na carga inicial: registra um usuário já existente no banco. */
    public void registrar(String id, String login, String nome, String email, boolean ativo, Set<String> grupos) {
        usuarios.put(id, new Usuario(login, nome, email, ativo, new HashSet<>(grupos == null ? Set.of() : grupos)));
    }

    @Override
    public void atualizarDados(String id, String login, String nome, String email) {
        Usuario u = obter(id);
        u.login = login;
        u.nome = nome;
        u.email = email;
    }

    @Override
    public void definirSenha(String id, String senha) {
        obter(id);
    }

    @Override
    public void definirAtivo(String id, boolean ativo) {
        obter(id).ativo = ativo;
    }

    @Override
    public List<String> grupos(String id) {
        return new TreeSet<>(obter(id).grupos).stream().toList();
    }

    @Override
    public void definirGrupos(String id, Set<String> grupos) {
        validarGrupos(grupos);
        Usuario u = obter(id);
        u.grupos.clear();
        u.grupos.addAll(grupos);
    }

    @Override
    public void removerUsuario(String id) {
        usuarios.remove(id);
    }

    @Override
    public List<String> listarGrupos() {
        return MockAcessos.grupos();
    }

    private Usuario obter(String id) {
        Usuario u = usuarios.get(id);
        if (u == null) {
            throw new BusinessRuleException("Usuário não encontrado no Keycloak (mock): " + id);
        }
        return u;
    }

    private static void validarGrupos(Set<String> grupos) {
        if (grupos == null) {
            return;
        }
        Set<String> faltando = new TreeSet<>(grupos);
        faltando.removeAll(MockAcessos.grupos());
        if (!faltando.isEmpty()) {
            throw new BusinessRuleException("Grupo(s) de acesso não encontrado(s): " + faltando);
        }
    }

    private static final class Usuario {
        private String login;
        private String nome;
        private String email;
        private boolean ativo;
        private final Set<String> grupos;

        private Usuario(String login, String nome, String email, boolean ativo, Set<String> grupos) {
            this.login = login;
            this.nome = nome;
            this.email = email;
            this.ativo = ativo;
            this.grupos = grupos;
        }
    }
}
