package com.coursehub.auth;

import com.coursehub.auth.model.Account;
import com.coursehub.auth.repository.InMemoryAccountRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryAccountRepositoryTests {

    @Test
    void concurrentRegistrationsCannotOverwriteTheSameEmail() throws Exception {
        var repository = new InMemoryAccountRepository();
        var start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 20; i++) {
                results.add(executor.submit(() -> {
                    if (!start.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Timed out waiting for concurrent writers");
                    }
                    return repository.saveIfAbsent(new Account(UUID.randomUUID(), "student@example.com",
                            "An", "Nguyen", "hash"));
                }));
            }
            start.countDown();
            int saved = 0;
            for (var result : results) {
                if (result.get(5, TimeUnit.SECONDS)) {
                    saved++;
                }
            }
            assertEquals(1, saved);
            assertTrue(repository.findByEmail("student@example.com").isPresent());
        }
    }
}
