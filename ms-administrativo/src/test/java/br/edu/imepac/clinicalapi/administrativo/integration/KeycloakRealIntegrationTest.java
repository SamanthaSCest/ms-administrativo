package br.edu.imepac.clinicalapi.administrativo.integration;

import br.edu.imepac.clinicalapi.administrativo.entities.Funcionario;
import br.edu.imepac.clinicalapi.administrativo.identidade.ProvedorIdentidade;
import br.edu.imepac.clinicalapi.administrativo.repositories.EspecialidadeRepository;
import br.edu.imepac.clinicalapi.administrativo.repositories.FuncionarioRepository;
import br.edu.imepac.clinicalapi.administrativo.repositories.MedicoRepository;
import br.edu.imepac.clinicalapi.administrativo.repositories.PacienteRepository;
import br.edu.imepac.clinicalapi.administrativo.repositories.UsuarioRepository;
import br.edu.imepac.clinicalapi.administrativo.services.UsuarioService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integração síncrona com um Keycloak DE VERDADE (container com a mesma imagem do docker-compose e o
 * keycloak/realm-clinical.json): tokens emitidos pelo Keycloak e validados pela assinatura, usuário criado,
 * inativado e removido pela Admin API, compensação quando o banco desfaz a transação, client credentials de outro
 * serviço e o Keycloak travado (container pausado) respondendo 503 dentro do timeout, sem gravar nada.
 * <p>
 * Os demais testes usam o {@code IdentidadeEmMemoria}; o perfil "keycloak-real" o desliga. Sem Docker, esta
 * classe é pulada.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"test", "keycloak-real"})
@Testcontainers(disabledWithoutDocker = true)
class KeycloakRealIntegrationTest {

    private static final String ADMIN_SENHA = "adminSenhaTeste1";
    private static final String SECRET_ADMINISTRATIVO = "segredo-administrativo-teste";
    private static final String SECRET_AGENDAMENTO = "segredo-agendamento-teste";
    private static final String SECRET_ATENDIMENTO = "segredo-atendimento-teste";
    private static final String CPF = "52998224725";
    private static final String SENHA = "funcSenha123";
    /** Curto para o teste do Keycloak travado não demorar; em produção o padrão é 5 s. */
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(2);

    @Container
    static final GenericContainer<?> KEYCLOAK = new GenericContainer<>(
            DockerImageName.parse("quay.io/keycloak/keycloak:26.0.7"))
            .withCommand("start-dev", "--import-realm")
            .withEnv("KC_HEALTH_ENABLED", "true")
            // Lidos pelos placeholders ${...} do realm-clinical.json no import
            .withEnv("KEYCLOAK_CLINICAL_ADMIN_PASSWORD", ADMIN_SENHA)
            .withEnv("KEYCLOAK_ADMINISTRATIVO_SECRET", SECRET_ADMINISTRATIVO)
            .withEnv("KEYCLOAK_AGENDAMENTO_SECRET", SECRET_AGENDAMENTO)
            .withEnv("KEYCLOAK_ATENDIMENTO_SECRET", SECRET_ATENDIMENTO)
            .withCopyFileToContainer(MountableFile.forHostPath(realm()), "/opt/keycloak/data/import/realm-clinical.json")
            .withExposedPorts(8080, 9000)
            .waitingFor(Wait.forHttp("/health/ready").forPort(9000).withStartupTimeout(Duration.ofMinutes(3)));

    /** Sem KC_HOSTNAME o "iss" é o endereço pedido: o mesmo para o teste (tokens) e para o serviço (validação). */
    @DynamicPropertySource
    static void keycloak(DynamicPropertyRegistry registry) {
        registry.add("keycloak.url", KeycloakRealIntegrationTest::url);
        registry.add("keycloak.issuer", () -> url() + "/realms/clinical");
        registry.add("keycloak.client-secret", () -> SECRET_ADMINISTRATIVO);
        registry.add("keycloak.read-timeout", READ_TIMEOUT::toString);
    }

    private final RestClient http = RestClient.create();

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private FuncionarioRepository funcionarioRepository;
    @Autowired
    private MedicoRepository medicoRepository;
    @Autowired
    private PacienteRepository pacienteRepository;
    @Autowired
    private EspecialidadeRepository especialidadeRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private UsuarioService usuarioService;
    @Autowired
    private ProvedorIdentidade identidade;
    @Autowired
    private TransactionTemplate transacao;

    @BeforeEach
    void limpar() {
        funcionarioRepository.deleteAll();
        medicoRepository.deleteAll();
        pacienteRepository.deleteAll();
        especialidadeRepository.deleteAll();
        // O banco é limpo sem passar pelo serviço: o usuário de um teste anterior pode ter ficado no Keycloak
        usuarioNoKeycloak(CPF).ifPresent(u -> http.delete().uri(url() + "/admin/realms/clinical/users/{id}", u.get("id"))
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenDoServico("ms-administrativo", SECRET_ADMINISTRATIVO)))
                .retrieve().toBodilessEntity());
    }

    @Test
    void cicloDoUsuario_cadastroLoginPermissoesInativacaoERemocao() throws Exception {
        String admin = bearer(tokenDoUsuario("admin", ADMIN_SENHA));

        // Cadastro cria o usuário no Keycloak, no grupo do cargo
        MvcResult criado = mockMvc.perform(post("/funcionarios").header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON).content(funcionarioJson()))
                .andExpect(status().isCreated()).andReturn();
        long id = objectMapper.readTree(criado.getResponse().getContentAsString()).get("id").asLong();
        assertThat(usuarioNoKeycloak(CPF)).isPresent();

        // O funcionário faz login no Keycloak com a senha do cadastro e o token traz as roles do grupo
        String recepcionista = bearer(tokenDoUsuario(CPF, SENHA));
        mockMvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, recepcionista))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value(CPF))
                .andExpect(jsonPath("$.grupos.length()").value(1))
                .andExpect(jsonPath("$.grupos[0]").value("RECEPCIONISTA"))
                .andExpect(jsonPath("$.permissoes", hasItem("PACIENTE_GERENCIAR")))
                .andExpect(jsonPath("$.permissoes", not(hasItem("USUARIO_GERENCIAR"))));
        mockMvc.perform(post("/especialidades").header(HttpHeaders.AUTHORIZATION, recepcionista)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Cardiologia\"}"))
                .andExpect(status().isForbidden());

        // Inativado: o Keycloak recusa o login
        long usuarioId = usuarioRepository.findByLogin(CPF).orElseThrow().getId();
        mockMvc.perform(patch("/usuarios/{id}/status", usuarioId).header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ativo\":false}"))
                .andExpect(status().isOk());
        assertThat(loginAceito(CPF, SENHA)).isFalse();

        // Removido: sai do banco e do Keycloak
        mockMvc.perform(delete("/funcionarios/{id}", id).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isNoContent());
        assertThat(usuarioRepository.existsByLogin(CPF)).isFalse();
        assertThat(usuarioNoKeycloak(CPF)).isEmpty();
    }

    @Test
    void tokenSemAssinaturaDoKeycloak_401() throws Exception {
        String admin = tokenDoUsuario("admin", ADMIN_SENHA);
        String adulterado = admin.substring(0, admin.lastIndexOf('.') + 1) + "assinaturaInvalida";

        mockMvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(adulterado)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void transacaoDesfeita_removeDoKeycloakOUsuarioRecemCriado() {
        Funcionario pessoa = new Funcionario();
        pessoa.setCpf(CPF);
        pessoa.setNome("Carlos Dias");

        transacao.executeWithoutResult(status -> {
            usuarioService.novoUsuario(pessoa, SENHA, Set.of("RECEPCIONISTA"));
            assertThat(usuarioNoKeycloak(CPF)).isPresent();
            status.setRollbackOnly();  // ex.: falha ao gravar no banco depois de criar no Keycloak
        });

        assertThat(usuarioNoKeycloak(CPF)).isEmpty();
    }

    @Test
    void outroServico_comClientCredentials_soLeOQueASuaServiceAccountPermite() throws Exception {
        String agendamento = bearer(tokenDoServico("ms-agendamento", SECRET_AGENDAMENTO));

        mockMvc.perform(get("/integracao/especialidades").header(HttpHeaders.AUTHORIZATION, agendamento))
                .andExpect(status().isOk());
        mockMvc.perform(post("/especialidades").header(HttpHeaders.AUTHORIZATION, agendamento)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Cardiologia\"}"))
                .andExpect(status().isForbidden());
    }

    /**
     * O ms-atendimento confere paciente e médico pelo /integracao e lê procedimento e insumo: só isso. O aud vem do
     * mapper do client; cadastros fora dessa lista e qualquer escrita dão 403.
     */
    @Test
    void atendimento_comClientCredentials_soLeIntegracaoProcedimentosEInsumos() throws Exception {
        String token = tokenDoServico("ms-atendimento", SECRET_ATENDIMENTO);
        assertThat(audiencia(token)).contains("ms-administrativo");
        String atendimento = bearer(token);

        for (String liberada : List.of("/integracao/especialidades", "/procedimentos", "/insumos")) {
            mockMvc.perform(get(liberada).header(HttpHeaders.AUTHORIZATION, atendimento))
                    .andExpect(status().isOk());
        }
        for (String negada : List.of("/pacientes", "/medicos", "/funcionarios", "/convenios", "/disponibilidades/agenda")) {
            mockMvc.perform(get(negada).header(HttpHeaders.AUTHORIZATION, atendimento))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(post("/insumos").header(HttpHeaders.AUTHORIZATION, atendimento)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    /**
     * Quem chama a API de verdade recebe "ms-administrativo" no aud e é aceito: usuário com roles (admin), usuário
     * SEM nenhuma role (o aud vem do mapper do clinical-web, não das roles) e o ms-agendamento (client credentials).
     */
    @Test
    void audiencia_usuariosEAgendamentoTemOAudDoServico_eSaoAceitos() throws Exception {
        String admin = tokenDoUsuario("admin", ADMIN_SENHA);
        assertThat(audiencia(admin)).contains("ms-administrativo");
        mockMvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissoes", hasItem("USUARIO_GERENCIAR")));

        identidade.criarUsuario(new ProvedorIdentidade.NovoUsuario(CPF, SENHA, "Sem Roles", null, true, Set.of()));
        String semRoles = tokenDoUsuario(CPF, SENHA);
        assertThat(audiencia(semRoles)).contains("ms-administrativo");
        mockMvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(semRoles)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value(CPF))
                .andExpect(jsonPath("$.permissoes.length()").value(0));

        String agendamento = tokenDoServico("ms-agendamento", SECRET_AGENDAMENTO);
        assertThat(audiencia(agendamento)).contains("ms-administrativo");
        mockMvc.perform(get("/integracao/especialidades").header(HttpHeaders.AUTHORIZATION, bearer(agendamento)))
                .andExpect(status().isOk());
    }

    /**
     * Token válido do mesmo realm, mas emitido para outro destino: o da service account deste serviço, que serve
     * para a Admin API do Keycloak (aud sem "ms-administrativo"), não entra na API.
     */
    @Test
    void audiencia_tokenDoRealmEmitidoParaOutroDestino_401() throws Exception {
        String paraAdminApi = tokenDoServico("ms-administrativo", SECRET_ADMINISTRATIVO);
        assertThat(audiencia(paraAdminApi)).doesNotContain("ms-administrativo");

        mockMvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(paraAdminApi)))
                .andExpect(status().isUnauthorized());
    }

    /** Sem o timeout, a requisição ficaria presa enquanto o Keycloak estivesse travado (e o @Timeout falharia). */
    @Test
    @Timeout(value = 60, unit = TimeUnit.SECONDS)
    void keycloakTravado_cadastroFalhaCom503NoTimeout_semGravarNada() throws Exception {
        String admin = bearer(tokenDoUsuario("admin", ADMIN_SENHA));
        // Primeira requisição autenticada: baixa as chaves públicas, que ficam em cache
        mockMvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, admin)).andExpect(status().isOk());

        KEYCLOAK.getDockerClient().pauseContainerCmd(KEYCLOAK.getContainerId()).exec();
        long inicio = System.nanoTime();
        try {
            mockMvc.perform(post("/funcionarios").header(HttpHeaders.AUTHORIZATION, admin)
                            .contentType(MediaType.APPLICATION_JSON).content(funcionarioJson()))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.status").value(503));
        } finally {
            KEYCLOAK.getDockerClient().unpauseContainerCmd(KEYCLOAK.getContainerId()).exec();
        }
        Duration duracao = Duration.ofNanos(System.nanoTime() - inicio);

        // Uma ou duas esperas do timeout (token da service account e Admin API), não um travamento
        assertThat(duracao).isGreaterThanOrEqualTo(READ_TIMEOUT.minusMillis(200)).isLessThan(Duration.ofSeconds(15));
        assertThat(usuarioRepository.existsByLogin(CPF)).isFalse();
        assertThat(funcionarioRepository.count()).isZero();
        assertThat(usuarioNoKeycloak(CPF)).isEmpty();
    }

    // --- Keycloak do container ---

    private static String url() {
        return "http://" + KEYCLOAK.getHost() + ":" + KEYCLOAK.getMappedPort(8080);
    }

    private static Path realm() {
        for (Path caminho : List.of(Path.of("..", "keycloak", "realm-clinical.json"),
                Path.of("keycloak", "realm-clinical.json"))) {
            if (Files.isRegularFile(caminho)) {
                return caminho.toAbsolutePath();
            }
        }
        throw new IllegalStateException("keycloak/realm-clinical.json não encontrado a partir de "
                + Path.of("").toAbsolutePath());
    }

    /** Login de usuário (direct grant do client clinical-web, habilitado para desenvolvimento). */
    private String tokenDoUsuario(String login, String senha) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "password");
        form.add("client_id", "clinical-web");
        form.add("username", login);
        form.add("password", senha);
        return pedirToken(form, null);
    }

    private String tokenDoServico(String clientId, String secret) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        return pedirToken(form, HttpHeaders.encodeBasicAuth(clientId, secret, null));
    }

    private String pedirToken(MultiValueMap<String, String> form, String basic) {
        Map<String, Object> resposta = http.post().uri(url() + "/realms/clinical/protocol/openid-connect/token")
                .headers(h -> {
                    if (basic != null) {
                        h.setBasicAuth(basic);
                    }
                })
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                .retrieve().body(new ParameterizedTypeReference<>() {
                });
        return (String) resposta.get("access_token");
    }

    private boolean loginAceito(String login, String senha) {
        try {
            tokenDoUsuario(login, senha);
            return true;
        } catch (HttpClientErrorException e) {
            return false;
        }
    }

    /** Consulta direto na Admin API (service account do ms-administrativo tem view-users). */
    private Optional<Map<String, Object>> usuarioNoKeycloak(String login) {
        List<Map<String, Object>> usuarios = http.get()
                .uri(url() + "/admin/realms/clinical/users?username={login}&exact=true", login)
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenDoServico("ms-administrativo", SECRET_ADMINISTRATIVO)))
                .retrieve().body(new ParameterizedTypeReference<>() {
                });
        return usuarios == null ? Optional.empty() : usuarios.stream().findFirst();
    }

    /** Claim "aud" do token (o Keycloak manda texto quando é um só destino e lista quando são vários). */
    private List<String> audiencia(String token) throws Exception {
        String payload = new String(Base64.getUrlDecoder().decode(token.split("[.]")[1]), StandardCharsets.UTF_8);
        JsonNode aud = objectMapper.readTree(payload).path("aud");
        if (aud.isTextual()) {
            return List.of(aud.asText());
        }
        List<String> valores = new ArrayList<>();
        aud.forEach(a -> valores.add(a.asText()));
        return valores;
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private static String funcionarioJson() {
        return """
                {"nome":"Ana Lima","cpf":"%s","email":"ana@clinica.com","telefone":"34999990000",
                 "dataNascimento":"1992-03-10","matricula":"F-001","cargo":"RECEPCIONISTA","setor":"Recepção",
                 "dataAdmissao":"2024-02-01","senha":"%s"}
                """.formatted(CPF, SENHA);
    }
}
