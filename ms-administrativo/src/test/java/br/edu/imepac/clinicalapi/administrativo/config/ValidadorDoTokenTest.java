package br.edu.imepac.clinicalapi.administrativo.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Validação do token além da assinatura: emissor, expiração e audiência (aud com o client deste serviço). */
class ValidadorDoTokenTest {

    private static final String ISSUER = "http://kc/realms/clinical";
    private final OAuth2TokenValidator<Jwt> validador = SecurityConfig.validadorDoToken(
            new KeycloakProperties("http://kc", "clinical", ISSUER, "ms-administrativo", "segredo"));

    private static Jwt.Builder token() {
        return Jwt.withTokenValue("t").header("alg", "RS256")
                .issuer(ISSUER)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300));
    }

    @Test
    void audComEsteServico_valido() {
        Jwt jwt = token().audience(List.of("ms-administrativo", "account")).build();

        assertThat(validador.validate(jwt).hasErrors()).isFalse();
    }

    @Test
    void audDeOutroDestino_invalido() {
        Jwt jwt = token().audience(List.of("realm-management", "account")).build();

        assertThat(validador.validate(jwt).hasErrors()).isTrue();
    }

    @Test
    void semAud_invalido() {
        assertThat(validador.validate(token().build()).hasErrors()).isTrue();
    }

    @Test
    void outroEmissor_invalido_mesmoComAud() {
        Jwt jwt = token().issuer("http://outro/realms/clinical").audience(List.of("ms-administrativo")).build();

        assertThat(validador.validate(jwt).hasErrors()).isTrue();
    }

    @Test
    void expirado_invalido_mesmoComAud() {
        Jwt jwt = token().audience(List.of("ms-administrativo"))
                .issuedAt(Instant.now().minusSeconds(3600)).expiresAt(Instant.now().minusSeconds(600)).build();

        assertThat(validador.validate(jwt).hasErrors()).isTrue();
    }
}
