package pl.wolfship.shipping.domain.model;

import pl.wolfship.shipping.domain.model.valueobject.Weight;
import lombok.Getter;

@Getter
public enum ShipmentSize {
    S(new Weight(5_000)),
    M(new Weight(10_000)),
    L(new Weight(20_000)),
    XL(new Weight(30_000));

    private final Weight maxWeight;

    ShipmentSize(Weight maxWeight) {
        this.maxWeight = maxWeight;
    }

    public boolean accepts(Weight weight) {
        return !weight.isHeavierThan(maxWeight);
    }
}
