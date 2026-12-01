package br.edu.imepac.clinicalapi.administrativo.mock;

import br.edu.imepac.clinicalapi.administrativo.config.KeycloakProperties;
import br.edu.imepac.clinicalapi.administrativo.config.SecurityConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.security.servlet.PathRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Perfil "mock": autenticação sem Keycloak. As regras de acesso continuam as do {@link SecurityConfig};
 * só muda de onde vem o "token":
 * <ul>
 *   <li>sem header Authorization, a requisição entra como o usuário padrão ({@code mock.usuario-padrao},
 *       por padrão ADMINISTRADOR, que tem todas as permissões);</li>
 *   <li>{@code Authorization: Bearer <GRUPO>} entra com as permissões do grupo (ADMINISTRADOR, RECEPCIONISTA,
 *       ESTOQUISTA, RESPONSAVEL_FINANCEIRO, MEDICO ou SERVICO = service account do ms-agendamento);</li>
 *   <li>{@code Authorization: Bearer <GRUPO>.<login>} escolhe também o login (ex.: RECEPCIONISTA.52998224725).</li>
 * </ul>
 */
@Configuration
@Profile("mock")
public class MockSegurancaConfig {

    /** Usuário de quem não manda token. Vazio = exige token (para testar o 401). */
    @Bean
    BearerTokenResolver bearerTokenResolverMock(@Value("${mock.usuario-padrao:ADMINISTRADOR}") String usuarioPadrao) {
        DefaultBearerTokenResolver padrao = new DefaultBearerTokenResolver();
        return request -> {
            String token = padrao.resolve(request);
            if (token != null || !StringUtils.hasText(usuarioPadrao)) {
                return token;
            }
            return usuarioPadrao;
        };
    }

    /** Monta o mesmo JWT que o Keycloak emitiria para um usuário do grupo informado no token. */
    @Bean
    JwtDecoder jwtDecoderMock(KeycloakProperties keycloak) {
        return token -> {
            String[] partes = token.split("\\.", 2);
            String grupo = MockAcessos.grupo(partes[0]).orElseThrow(() -> new BadJwtException(
                    "Token mock inválido: use um destes grupos " + MockAcessos.todos()
                            + " (ex.: Bearer RECEPCIONISTA ou Bearer RECEPCIONISTA.<login>)"));
            String login = partes.length > 1 && StringUtils.hasText(partes[1]) ? partes[1] : loginPadrao(grupo);
            boolean servico = MockAcessos.SERVICO.equals(grupo);
            Instant agora = Instant.now();
            Jwt.Builder jwt = Jwt.withTokenValue(token)
                    .header("alg", "none")
                    .issuer(keycloak.issuer())
                    .subject(login)
                    .claim(SecurityConfig.CLAIM_LOGIN, login)
                    .claim("name", servico ? "ms-agendamento (mock)" : "Usuário mock " + grupo)
                    .claim(SecurityConfig.CLAIM_GRUPOS, servico ? List.of() : List.of(grupo))
                    .claim("resource_access", Map.of(keycloak.clientId(), Map.of("roles", MockAcessos.roles(grupo))))
                    .issuedAt(agora)
                    .expiresAt(agora.plusSeconds(900));
            if (!servico) {
                jwt.claim("email", login + "@mock.local");
            }
            return jwt.build();
        };
    }

    /** Console do H2 (http://localhost:8081/h2-console) liberado e dentro de frames. */
    @Bean
    @Order(0)
    SecurityFilterChain h2ConsoleMock(HttpSecurity http) throws Exception {
        http.securityMatcher(PathRequest.toH2Console())
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .csrf(AbstractHttpConfigurer::disable)
                .headers(h -> h.frameOptions(f -> f.sameOrigin()));
        return http.build();
    }

    private static String loginPadrao(String grupo) {
        return switch (grupo) {
            case "ADMINISTRADOR" -> "admin";
            case MockAcessos.SERVICO -> "service-account-ms-agendamento";
            default -> "mock-" + grupo.toLowerCase(Locale.ROOT).replace('_', '-');
        };
    }
}
