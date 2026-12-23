package app.sentinel.application.port;

import java.util.function.Supplier;

public interface TransactionRunner {
    void inTransaction(Runnable work);

    <T> T inTransaction(Supplier<T> work);
}
