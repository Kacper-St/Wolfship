package pl.wolfship.shipping.domain.model.valueobject;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record Weight(

        @Column(name = "weight_grams", nullable = false)
        int grams
) {
    public Weight {
        if (grams <= 0) {
            throw new IllegalArgumentException("Weight must be positive, was: " + grams);
        }
    }

    public boolean isHeavierThan(Weight other) {
        return grams > other.grams;
    }
}
