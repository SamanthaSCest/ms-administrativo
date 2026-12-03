package br.edu.imepac.clinicalapi.administrativo.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;
import org.springframework.http.client.ClientHttpRequestFactory;

import java.time.Duration;

/**
 * Propriedades {@code keycloak.*} do application.yml.
 *
 * @param url            endereço do Keycloak que este serviço usa para buscar as chaves públicas e chamar a Admin
 *                       API (no docker-compose, o endereço interno {@code http://keycloak:8080})
 * @param realm          realm da clínica
 * @param issuer         valor esperado no claim "iss" dos tokens (o endereço público do Keycloak + realm)
 * @param clientId       client deste serviço: dono das roles de permissão e da service account da Admin API
 * @param clientSecret   segredo desse client (client credentials para a Admin API)
 * @param connectTimeout tempo máximo para abrir a conexão com o Keycloak (padrão 2 s)
 * @param readTimeout    tempo máximo esperando a resposta do Keycloak (padrão 5 s)
 */
@ConfigurationProperties(prefix = "keycloak")
public record KeycloakProperties(String url, String realm, String issuer, String clientId, String clientSecret,
                                 Duration connectTimeout, Duration readTimeout) {

    static final Duration CONNECT_TIMEOUT_PADRAO = Duration.ofSeconds(2);
    static final Duration READ_TIMEOUT_PADRAO = Duration.ofSeconds(5);

    @ConstructorBinding
    public KeycloakProperties {
        connectTimeout = connectTimeout == null ? CONNECT_TIMEOUT_PADRAO : connectTimeout;
        readTimeout = readTimeout == null ? READ_TIMEOUT_PADRAO : readTimeout;
    }

    /** Sem timeouts informados: usa os padrões. */
    public KeycloakProperties(String url, String realm, String issuer, String clientId, String clientSecret) {
        this(url, realm, issuer, clientId, clientSecret, null, null);
    }

    public String jwkSetUri() {
        return realmUri() + "/protocol/openid-connect/certs";
    }

    public String tokenUri() {
        return realmUri() + "/protocol/openid-connect/token";
    }

    /** Base da Admin API do realm: {@code <url>/admin/realms/<realm>}. */
    public String adminUri() {
        return semBarraFinal(url) + "/admin/realms/" + realm;
    }

    /**
     * Cliente HTTP com os timeouts: as chamadas ao Keycloak são síncronas (dentro da requisição e, no cadastro,
     * da transação do banco), então um Keycloak travado não pode segurar a requisição sem limite.
     * Usa a mesma implementação que o Spring Boot escolheria (ex.: HttpClient do JDK).
     */
    public ClientHttpRequestFactory requestFactory() {
        return ClientHttpRequestFactoryBuilder.detect().build(ClientHttpRequestFactorySettings.defaults()
                .withConnectTimeout(connectTimeout)
                .withReadTimeout(readTimeout));
    }

    private String realmUri() {
        return semBarraFinal(url) + "/realms/" + realm;
    }

    private static String semBarraFinal(String valor) {
        return valor.endsWith("/") ? valor.substring(0, valor.length() - 1) : valor;
    }
}
