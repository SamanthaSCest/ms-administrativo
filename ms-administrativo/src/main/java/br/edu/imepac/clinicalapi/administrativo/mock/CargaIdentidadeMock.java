package br.edu.imepac.clinicalapi.administrativo.mock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Perfil "mock": ao subir, cadastra no Keycloak em memória ({@link IdentidadeMock}) os usuários dos médicos e
 * funcionários que vieram nos dados de exemplo (db/mock), com o grupo do cargo (ou MEDICO).
 */
@Component
@Profile("mock")
public class CargaIdentidadeMock implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CargaIdentidadeMock.class);

    private final JdbcTemplate jdbc;
    private final IdentidadeMock identidade;

    public CargaIdentidadeMock(JdbcTemplate jdbc, IdentidadeMock identidade) {
        this.jdbc = jdbc;
        this.identidade = identidade;
    }

    @Override
    public void run(ApplicationArguments args) {
        int funcionarios = carregar("""
                SELECT u.keycloak_id, u.login, u.ativo, f.nome, f.email, f.cargo AS grupo
                FROM funcionarios f JOIN usuarios u ON u.id = f.usuario_id
                WHERE u.keycloak_id IS NOT NULL""");
        int medicos = carregar("""
                SELECT u.keycloak_id, u.login, u.ativo, m.nome, m.email, 'MEDICO' AS grupo
                FROM medicos m JOIN usuarios u ON u.id = m.usuario_id
                WHERE u.keycloak_id IS NOT NULL""");
        log.info("[mock-keycloak] {} funcionário(s) e {} médico(s) carregados no Keycloak em memória",
                funcionarios, medicos);
    }

    private int carregar(String sql) {
        return jdbc.query(sql, (rs, i) -> {
            identidade.registrar(rs.getString("keycloak_id"), rs.getString("login"), rs.getString("nome"),
                    rs.getString("email"), rs.getBoolean("ativo"), Set.of(rs.getString("grupo")));
            return 1;
        }).size();
    }
}
