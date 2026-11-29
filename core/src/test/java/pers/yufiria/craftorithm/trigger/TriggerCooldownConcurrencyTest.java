package pers.yufiria.craftorithm.trigger;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class TriggerCooldownConcurrencyTest {
    @Test
    void onlyOneRegionCanClaimGlobalCooldown() throws Exception {
        Trigger trigger = new Trigger("concurrent", "craft", List.of(), null, null, 0, true, 60000, false);
        int regions = 16;
        CyclicBarrier start = new CyclicBarrier(regions);
        try (ExecutorService pool = Executors.newFixedThreadPool(regions)) {
            List<Future<Boolean>> claims = IntStream.range(0, regions).mapToObj(i -> pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return TriggerCooldown.INSTANCE.tryAcquire(trigger, UUID.randomUUID());
            })).toList();
            int winners = 0;
            for (Future<Boolean> claim : claims) if (claim.get(10, TimeUnit.SECONDS)) winners++;
            assertEquals(1, winners);
        } finally {
            TriggerCooldown.INSTANCE.clear();
        }
    }
}
