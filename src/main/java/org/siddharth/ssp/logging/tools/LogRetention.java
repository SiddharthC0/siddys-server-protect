package org.siddharth.ssp.logging.tools;
import org.siddharth.ssp.logging.repository.LogRepository;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public final class LogRetention {

    private final LogRepository repository;

    public LogRetention(LogRepository repository) {
        this.repository = repository;
    }

    public CompletableFuture<Integer> cleanup(int retentionDays) {
        if (retentionDays <= 0) {
            return CompletableFuture.completedFuture(0);
        }

        long cutoff = System.currentTimeMillis()
                - TimeUnit.DAYS.toMillis(retentionDays);

        return repository.deleteOlderThan(cutoff);
    }
}
