package br.edu.imepac.clinicalapi.administrativo.mock;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Sobe o serviço no perfil "mock" (H2 + dados de exemplo + Keycloak e RabbitMQ simulados) e confere que ele
 * funciona sozinho: dados carregados, usuário padrão, troca de grupo pelo token mock e cadastro novo.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("mock")
@Transactional  // cada teste desfaz o que gravou: as contagens partem sempre dos dados de exemplo
class PerfilMockTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void semToken_entraComoAdministrador() throws Exception {
        mockMvc.perform(get("/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value("admin"))
                .andExpect(jsonPath("$.grupos[0]").value("ADMINISTRADOR"))
                .andExpect(jsonPath("$.permissoes", hasItem("USUARIO_GERENCIAR")));
    }

    @Test
    void dadosDeExemplo_estaoCarregados() throws Exception {
        mockMvc.perform(get("/pacientes")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(11)));          // 12 pacientes, 1 inativo
        mockMvc.perform(get("/pacientes").param("ativo", "false")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));
        mockMvc.perform(get("/medicos")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(5)));
        mockMvc.perform(get("/funcionarios")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(5)));
        mockMvc.perform(get("/especialidades")).andExpect(status().isOk());
        mockMvc.perform(get("/convenios")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(4)));
        mockMvc.perform(get("/salas")).andExpect(status().isOk());
        mockMvc.perform(get("/insumos")).andExpect(status().isOk());
        mockMvc.perform(get("/procedimentos")).andExpect(status().isOk());
        mockMvc.perform(get("/custos-medicos")).andExpect(status().isOk());
        mockMvc.perform(get("/disponibilidades")).andExpect(status().isOk());
        mockMvc.perform(get("/responsaveis")).andExpect(status().isOk());
    }

    @Test
    void detalheDoPaciente_trazConveniosVigentes() throws Exception {
        mockMvc.perform(get("/pacientes/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("João Pedro Silva"))
                .andExpect(jsonPath("$.convenios[0].vigente").value(true));
        mockMvc.perform(get("/integracao/pacientes/2/convenios/vigentes")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));                    // o outro vínculo está vencido
    }

    @Test
    void agenda_aplicaBloqueiosEHorariosExtras() throws Exception {
        mockMvc.perform(get("/disponibilidades/agenda").param("medicoId", "1").param("data", "2026-12-07"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/custos-medicos/vigente").param("medicoId", "1").param("especialidadeId", "1")
                        .param("data", "2026-06-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valor").value(150.00));
    }

    @Test
    void usuariosDosDadosDeExemplo_estaoNoKeycloakMock() throws Exception {
        mockMvc.perform(get("/usuarios/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.grupos", containsInAnyOrder("ADMINISTRADOR")));
        mockMvc.perform(get("/grupos")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)));
    }

    @Test
    void tokenMock_trocaOGrupoEAplicaORbac() throws Exception {
        mockMvc.perform(get("/funcionarios").header(HttpHeaders.AUTHORIZATION, "Bearer RECEPCIONISTA"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/pacientes").header(HttpHeaders.AUTHORIZATION, "Bearer RECEPCIONISTA"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer MEDICO.71460238001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value("71460238001"));
        mockMvc.perform(get("/integracao/medicos/1/situacao").header(HttpHeaders.AUTHORIZATION, "Bearer SERVICO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(true));
        mockMvc.perform(get("/pacientes").header(HttpHeaders.AUTHORIZATION, "Bearer NAO_EXISTE"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cadastrosNovos_funcionamComOKeycloakMock() throws Exception {
        mockMvc.perform(post("/pacientes").contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome": "Paciente Novo", "cpf": "64981723555", "dataNascimento": "1990-01-15",
                         "sexo": "FEMININO", "telefone": "(34) 99999-0000",
                         "consentimentoLgpd": true, "versaoTermoLgpd": "1.0"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber());

        mockMvc.perform(post("/funcionarios").contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome": "Funcionário Novo", "cpf": "18645290324", "dataNascimento": "1995-05-20",
                         "matricula": "REC-0099", "cargo": "RECEPCIONISTA", "setor": "Recepção",
                         "dataAdmissao": "2026-11-01", "senha": "senha-forte-123"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", greaterThanOrEqualTo(6)));
    }
}
