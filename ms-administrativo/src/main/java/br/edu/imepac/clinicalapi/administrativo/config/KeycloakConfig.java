package br.edu.imepac.clinicalapi.administrativo.config;

import br.edu.imepac.clinicalapi.administrativo.identidade.KeycloakProvedorIdentidade;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.client.RestClient;

/**
 * Cliente da Admin API do Keycloak, com os timeouts de {@link KeycloakProperties}.
 * No perfil "mock" quem atende é o {@code mock.IdentidadeMock} (sem Keycloak).
 */
@Configuration
@Profile("!mock")
public class KeycloakConfig {

    /** O {@link RestClient.Builder} do Spring é um por injeção: trocar a request factory aqui não afeta outros. */
    @Bean
    public KeycloakProvedorIdentidade keycloakProvedorIdentidade(RestClient.Builder builder,
                                                                 KeycloakProperties keycloak) {
        return new KeycloakProvedorIdentidade(builder.requestFactory(keycloak.requestFactory()), keycloak);
    }
}
