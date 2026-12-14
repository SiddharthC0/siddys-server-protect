
package org.siddharth.ssp.mechanics.behaviour;

import java.time.Instant;
import java.util.UUID;

public record BehaviourViolation(
        UUID playerId,
        String playerName,
        String check,
        String detail,
        double score,
        double confidence,
        Instant timestamp
) {
}
