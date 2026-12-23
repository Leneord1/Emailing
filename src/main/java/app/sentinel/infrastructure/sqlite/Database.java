package app.sentinel.infrastructure.sqlite;

import app.sentinel.application.port.TransactionRunner;
import app.sentinel.domain.DomainException;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

public final class Database implements TransactionRunner, AutoCloseable {
    private final String url;
    private final ThreadLocal<Connection> transactionConnection = new ThreadLocal<>();
    private final ReentrantLock lock = new ReentrantLock();

    public Database(Path file) {
        this.url = "jdbc:sqlite:" + file.toAbsolutePath();
    }

    public Connection connection() {
        Connection current = transactionConnection.get();
        if (current != null) {
            return current;
        }
        lock.lock();
        try {
            return open();
        } catch (RuntimeException ex) {
            lock.unlock();
            throw ex;
        }
    }

    public boolean inTransaction() {
        return transactionConnection.get() != null;
    }

    public void release(Connection connection) {
        if (connection == null || connection == transactionConnection.get()) {
            return;
        }
        try {
            connection.close();
        } catch (SQLException ex) {
            throw new DomainException("Failed to close database connection", ex);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void inTransaction(Runnable work) {
        inTransaction(() -> {
            work.run();
            return null;
        });
    }

    @Override
    public <T> T inTransaction(Supplier<T> work) {
        if (transactionConnection.get() != null) {
            return work.get();
        }
        lock.lock();
        Connection connection = open();
        transactionConnection.set(connection);
        try {
            connection.setAutoCommit(false);
            T result = work.get();
            connection.commit();
            return result;
        } catch (RuntimeException ex) {
            rollback(connection);
            throw ex;
        } catch (SQLException ex) {
            rollback(connection);
            throw new DomainException("Transaction failed", ex);
        } finally {
            transactionConnection.remove();
            try {
                connection.setAutoCommit(true);
                connection.close();
            } catch (SQLException ignored) {
            }
            lock.unlock();
        }
    }

    private Connection open() {
        try {
            Connection connection = DriverManager.getConnection(url);
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
                statement.execute("PRAGMA journal_mode = WAL");
                statement.execute("PRAGMA busy_timeout = 5000");
            }
            return connection;
        } catch (SQLException ex) {
            throw new DomainException("Unable to open SQLite database", ex);
        }
    }

    private void rollback(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
        }
    }

    @Override
    public void close() {
        Connection current = transactionConnection.get();
        if (current != null) {
            transactionConnection.remove();
            try {
                current.close();
            } catch (SQLException ignored) {
            }
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
