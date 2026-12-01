package br.edu.imepac.clinicalapi.administrativo.mock;

import br.edu.imepac.clinicalapi.administrativo.config.RabbitMqEventosConfiguration;
import br.edu.imepac.clinicalapi.administrativo.entities.OutboxEvento;
import br.edu.imepac.clinicalapi.administrativo.repositories.OutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * Perfil "mock": no lugar do RabbitMQ, a cada 5 s escreve no log os eventos pendentes da outbox
 * (o que seria publicado na exchange adm.events) e os marca como publicados.
 */
@Component
@Profile("mock")
public class PublicadorOutboxMock {

    private static final Logger log = LoggerFactory.getLogger(PublicadorOutboxMock.class);

    private final OutboxRepository outboxRepository;

    public PublicadorOutboxMock(OutboxRepository outboxRepository) {
        this.outboxRepository = outboxRepository;
    }

    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void publicarPendentes() {
        for (OutboxEvento evento : outboxRepository.findTop100ByPublicadoEmIsNullOrderByCriadoEmAsc()) {
            log.info("[mock-rabbitmq] {} <- {} (agregado {}): {}", RabbitMqEventosConfiguration.EXCHANGE_EVENTOS,
                    evento.getTipo(), evento.getAgregadoId(), evento.getPayload());
            evento.marcarPublicado(LocalDateTime.now(ZoneOffset.UTC));
            outboxRepository.save(evento);
        }
    }
}
