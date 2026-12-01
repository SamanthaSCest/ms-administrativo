package br.edu.imepac.clinicalapi.administrativo.mock;

import br.edu.imepac.clinicalapi.administrativo.entities.Permissao;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static br.edu.imepac.clinicalapi.administrativo.entities.Permissao.*;

/**
 * Perfil "mock": permissões de cada grupo, iguais às do realm do Keycloak (keycloak/realm-clinical.json e
 * migration V14). {@link #SERVICO} é a service account do ms-agendamento (outro microserviço).
 */
public final class MockAcessos {

    public static final String SERVICO = "SERVICO";

    private static final Map<String, List<Permissao>> PERMISSOES = new LinkedHashMap<>();

    static {
        PERMISSOES.put("ADMINISTRADOR", Arrays.asList(Permissao.values()));
        PERMISSOES.put("RECEPCIONISTA", List.of(PACIENTE_CONSULTAR, PACIENTE_GERENCIAR, MEDICO_CONSULTAR,
                ESPECIALIDADE_CONSULTAR, CONVENIO_CONSULTAR, SALA_CONSULTAR, PROCEDIMENTO_CONSULTAR,
                CUSTO_MEDICO_CONSULTAR, DISPONIBILIDADE_CONSULTAR));
        PERMISSOES.put("ESTOQUISTA", List.of(INSUMO_CONSULTAR, INSUMO_GERENCIAR, PROCEDIMENTO_CONSULTAR,
                SALA_CONSULTAR));
        PERMISSOES.put("RESPONSAVEL_FINANCEIRO", List.of(CUSTO_MEDICO_CONSULTAR, CUSTO_MEDICO_GERENCIAR,
                CONVENIO_CONSULTAR, PROCEDIMENTO_CONSULTAR, INSUMO_CONSULTAR, MEDICO_CONSULTAR,
                ESPECIALIDADE_CONSULTAR, PACIENTE_CONSULTAR));
        PERMISSOES.put("MEDICO", List.of(PACIENTE_CONSULTAR, MEDICO_CONSULTAR, ESPECIALIDADE_CONSULTAR,
                CONVENIO_CONSULTAR, SALA_CONSULTAR, PROCEDIMENTO_CONSULTAR, INSUMO_CONSULTAR,
                DISPONIBILIDADE_CONSULTAR));
        PERMISSOES.put(SERVICO, List.of(MEDICO_CONSULTAR, ESPECIALIDADE_CONSULTAR, PACIENTE_CONSULTAR,
                CONVENIO_CONSULTAR, SALA_CONSULTAR, PROCEDIMENTO_CONSULTAR, INSUMO_CONSULTAR, INSUMO_GERENCIAR,
                CUSTO_MEDICO_CONSULTAR, DISPONIBILIDADE_CONSULTAR, INTEGRACAO_CONSULTAR));
    }

    private MockAcessos() {
    }

    /** Nome do grupo normalizado (maiúsculas) se ele existe. */
    public static Optional<String> grupo(String nome) {
        if (nome == null) {
            return Optional.empty();
        }
        String normalizado = nome.trim().toUpperCase(Locale.ROOT);
        return PERMISSOES.containsKey(normalizado) ? Optional.of(normalizado) : Optional.empty();
    }

    public static List<String> roles(String grupo) {
        return PERMISSOES.getOrDefault(grupo, List.of()).stream().map(Enum::name).toList();
    }

    /** Grupos de usuários (sem a pseudo-conta de serviço), em ordem alfabética. */
    public static List<String> grupos() {
        return PERMISSOES.keySet().stream().filter(g -> !SERVICO.equals(g)).sorted().toList();
    }

    public static List<String> todos() {
        return List.copyOf(PERMISSOES.keySet());
    }
}
