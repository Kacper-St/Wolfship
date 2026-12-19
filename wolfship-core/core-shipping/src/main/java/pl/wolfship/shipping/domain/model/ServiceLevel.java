package pl.wolfship.shipping.domain.model;

import lombok.Getter;

@Getter
public enum ServiceLevel {
    STANDARD(2),
    EXPRESS(1);

    private final int workingDays;

    ServiceLevel(int workingDays) {
        this.workingDays = workingDays;
    }
}
