package pl.wolfship.operations;

import pl.wolfship.operations.api.mapper.OperationsMapper;
import pl.wolfship.operations.application.CourierService;
import pl.wolfship.operations.application.CourierServiceImpl;
import pl.wolfship.operations.domain.repository.CancelledShipmentRepository;
import pl.wolfship.operations.domain.repository.CourierRepository;
import pl.wolfship.operations.domain.repository.TaskRepository;
import pl.wolfship.routing.application.event.RouteCalculatedEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringJUnitConfig(CourierServiceRetryTest.RetryTestConfiguration.class)
@TestPropertySource(properties = "app.persistence.retry.delay=1ms")
@DisplayName("CourierService retry")
class CourierServiceRetryTest {

    private static final int MAX_ATTEMPTS = 3;
    private static final UUID HUB_ID = UUID.randomUUID();

    @Configuration
    @EnableResilientMethods
    @EnableTransactionManagement(proxyTargetClass = true)
    @Import(CourierServiceImpl.class)
    static class RetryTestConfiguration {
    }

    @MockitoBean private CourierRepository courierRepository;
    @MockitoBean private TaskRepository taskRepository;
    @MockitoBean private OperationsMapper operationsMapper;
    @MockitoBean private CancelledShipmentRepository cancelledShipmentRepository;
    @MockitoBean private PlatformTransactionManager transactionManager;

    @Autowired private CourierService courierService;

    @Test
    @DisplayName("retries task creation in a new transaction for each attempt")
    void retriesInNewTransactionPerAttempt() {
        DataAccessResourceFailureException failure = new DataAccessResourceFailureException("Database unavailable");
        when(taskRepository.saveAll(anyList())).thenThrow(failure, failure).thenReturn(List.of());

        courierService.createTasksForRoute(new RouteCalculatedEvent(UUID.randomUUID(), "WLF-20261110-ABCD1234",
                UUID.randomUUID(), UUID.randomUUID(), HUB_ID, HUB_ID, List.of(HUB_ID), "receiver@test.com"));

        verify(taskRepository, times(MAX_ATTEMPTS)).saveAll(anyList());
        verify(transactionManager, times(MAX_ATTEMPTS)).getTransaction(argThat(definition ->
                definition.getPropagationBehavior() == TransactionDefinition.PROPAGATION_REQUIRES_NEW));
    }
}
