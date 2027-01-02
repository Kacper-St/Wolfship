package pl.wolfship.support;

import pl.wolfship.operations.domain.model.Task;
import pl.wolfship.operations.domain.model.TaskStatus;
import pl.wolfship.operations.domain.model.TaskType;
import pl.wolfship.operations.domain.repository.TaskRepository;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

public class ShipmentScanner {

    private final TaskRepository taskRepository;
    private final UserSeeder userSeeder;

    ShipmentScanner(TaskRepository taskRepository, UserSeeder userSeeder) {
        this.taskRepository = taskRepository;
        this.userSeeder = userSeeder;
    }

    public Task nextTask(String trackingNumber) {
        return taskRepository
                .findFirstByTrackingNumberAndTaskStatusOrderBySequenceOrder(trackingNumber, TaskStatus.PENDING)
                .orElseThrow();
    }

    public String nextCourierToken(ApiClient api, String trackingNumber) {
        return api.login(userSeeder.courierEmailForNextTask(trackingNumber), UserSeeder.PASSWORD);
    }

    public void scanUntil(ApiClient api, TaskType type, String trackingNumber) {
        while (nextTask(trackingNumber).getTaskType() != type) {
            assertThat(api.scan(nextCourierToken(api, trackingNumber), trackingNumber).getStatusCode())
                    .isEqualTo(HttpStatus.OK);
        }
    }
}
