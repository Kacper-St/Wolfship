package pl.wolfship.operations.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * One-time code the recipient gives to the courier on handover. Only its hash is stored.
 */
@Entity
@Table(name = "delivery_codes")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DeliveryCode {

    private static final int MAX_FAILED_ATTEMPTS = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID taskId;

    @Column(nullable = false)
    private String codeHash;

    @Column(nullable = false)
    private LocalDate validOn;

    @Column(nullable = false)
    private int failedAttempts;

    @Column(nullable = false)
    private Instant issuedAt;

    private Instant revokedAt;

    private Instant usedAt;

    public DeliveryCode(UUID taskId, String codeHash, LocalDate validOn, Instant issuedAt) {
        this.taskId = taskId;
        this.codeHash = codeHash;
        this.validOn = validOn;
        this.issuedAt = issuedAt;
    }

    public boolean matches(String rawCode, PasswordEncoder encoder) {
        return encoder.matches(rawCode, codeHash);
    }

    public boolean isLocked() {
        return failedAttempts >= MAX_FAILED_ATTEMPTS;
    }

    public boolean isExpired(LocalDate today) {
        return validOn.isBefore(today);
    }

    /**
     * Counts a wrong code. The code is locked once the limit of wrong attempts is reached.
     */
    public void registerFailedAttempt() {
        failedAttempts++;
    }

    /**
     * Closes the code after a successful handover, so it cannot be used again.
     *
     * @param clock source of the current time
     */
    public void markUsed(Clock clock) {
        usedAt = Instant.now(clock);
    }

    /**
     * Withdraws the code, because a new one replaces it or the delivery was confirmed without it.
     *
     * @param clock source of the current time
     */
    public void revoke(Clock clock) {
        revokedAt = Instant.now(clock);
    }
}
