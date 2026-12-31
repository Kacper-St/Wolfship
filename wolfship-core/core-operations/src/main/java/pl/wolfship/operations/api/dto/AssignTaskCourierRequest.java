package pl.wolfship.operations.api.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AssignTaskCourierRequest(@NotNull UUID courierId) {}
