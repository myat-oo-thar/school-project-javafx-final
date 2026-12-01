package group;

import javafx.concurrent.Task;
import javafx.scene.Node;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public final class AsyncExecutor {

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4, r -> {
        Thread thread = new Thread(r, "lms-db-worker");
        thread.setDaemon(true);
        return thread;
    });

    private AsyncExecutor() {
    }

    public static <T> void run(
            Callable<T> work,
            Node loadingIndicator,
            Consumer<T> onSuccess,
            Consumer<Throwable> onError
    ) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };

        if (loadingIndicator != null) {
            loadingIndicator.setVisible(true);
            loadingIndicator.setManaged(true);
        }

        task.setOnSucceeded(e -> {
            hideIndicator(loadingIndicator);
            if (onSuccess != null) {
                onSuccess.accept(task.getValue());
            }
        });

        task.setOnFailed(e -> {
            hideIndicator(loadingIndicator);
            Throwable ex = task.getException();
            if (onError != null) {
                onError.accept(ex);
            } else if (ex != null) {
                ex.printStackTrace();
            }
        });

        POOL.submit(task);
    }

    private static void hideIndicator(Node loadingIndicator) {
        if (loadingIndicator != null) {
            loadingIndicator.setVisible(false);
            loadingIndicator.setManaged(false);
        }
    }

    public static void shutdown() {
        POOL.shutdownNow();
    }
}
