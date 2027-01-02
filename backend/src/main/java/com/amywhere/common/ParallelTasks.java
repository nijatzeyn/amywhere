package com.amywhere.common;

import jakarta.annotation.PreDestroy;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Runs slow calls at the same time, each on its own virtual thread. */
@Component
public class ParallelTasks {

    private static final Logger log = LoggerFactory.getLogger(ParallelTasks.class);

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public <T> CompletableFuture<T> start(Supplier<T> task) {
        return CompletableFuture.supplyAsync(task, executor);
    }

    /**
     * Waits for all tasks and returns their results in order. Use it only for optional extras: a
     * failed task is logged and skipped.
     */
    public <T> List<T> runAll(List<Supplier<Optional<T>>> tasks) {
        List<CompletableFuture<Optional<T>>> running = tasks.stream()
                .map(task -> start(task).exceptionally(e -> {
                    log.warn("Skipped a failed task: {}", e.toString());
                    return Optional.empty();
                }))
                .toList();
        return running.stream().map(CompletableFuture::join).flatMap(Optional::stream).toList();
    }

    /** Waits for all tasks and returns their results in order. Fails like the first failed task. */
    public <T> List<T> getAll(List<Supplier<T>> tasks) {
        List<CompletableFuture<T>> running = tasks.stream().map(this::start).toList();
        try {
            return running.stream().map(CompletableFuture::join).toList();
        } catch (CompletionException e) {
            throw e.getCause() instanceof RuntimeException cause ? cause : e;
        }
    }

    @PreDestroy
    void close() {
        executor.close();
    }
}
