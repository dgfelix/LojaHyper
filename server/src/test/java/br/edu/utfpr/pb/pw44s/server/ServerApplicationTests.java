package br.edu.utfpr.pb.pw44s.server;

import br.edu.utfpr.pb.pw44s.server.integration.IntegrationTestBase;
import org.junit.jupiter.api.Test;

/**
 * Smoke test: garante que o contexto Spring sobe com Postgres real
 * via Testcontainers e aplica as 10 migrations Flyway (RNF09).
 */
class ServerApplicationTests extends IntegrationTestBase {

    @Test
    void contextLoads() {
    }
}
