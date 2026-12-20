package io.github.zforgo.firqua.monitoring.sync;

import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;

import io.github.zforgo.firqua.monitoring.InfinispanTestProfile;
import io.github.zforgo.firqua.monitoring.sync.lock.LockService;
import io.github.zforgo.firqua.monitoring.sync.lock.LockUnavailableException;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@QuarkusTest
@TestProfile(InfinispanTestProfile.class)
@DisabledIfEnvironmentVariable(named = "CI", matches = "true", disabledReason = "Needs Docker for Infinispan")
class LockServiceIT {

    @Inject
    LockService lockService;

    @Test
    void concurrentLock() throws Exception {
        final var name = "concurrent";
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = lockService.withLock(
                    name, executor, () -> {
                        try {
                            Thread.sleep(Duration.ofSeconds(2L));
                        } catch (InterruptedException e) {
                            throw new RuntimeException(e);
                        }
                        return "done";
                    }
            ).toCompletableFuture();

            var ex = assertThrows(
                    LockUnavailableException.class,
                    () -> lockService.withLock(name, executor, () -> "bar")
            );
            assertThat(ex.getMessage(), containsString("[%s]".formatted(name)));

            assertEquals("done", first.get(10, TimeUnit.SECONDS));
        }
    }
}
