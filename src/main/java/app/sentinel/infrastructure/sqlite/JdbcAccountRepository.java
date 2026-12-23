package app.sentinel.infrastructure.sqlite;

import app.sentinel.application.port.AccountRepository;
import app.sentinel.domain.Account;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JdbcAccountRepository implements AccountRepository {
    private final Database database;

    public JdbcAccountRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(Account account) {
        JdbcSupport.execute(database,
                "INSERT INTO account(id, provider, email_address, created_at) VALUES (?, ?, ?, ?)",
                ps -> {
                    ps.setString(1, account.id());
                    ps.setString(2, account.provider());
                    ps.setString(3, account.emailAddress());
                    ps.setString(4, JdbcSupport.text(account.createdAt()));
                });
    }

    @Override
    public Optional<Account> findById(String id) {
        return JdbcSupport.query(database, "SELECT * FROM account WHERE id = ?",
                ps -> ps.setString(1, id),
                rs -> rs.next() ? Optional.of(map(rs)) : Optional.empty());
    }

    @Override
    public Optional<Account> findByEmail(String emailAddress) {
        return JdbcSupport.query(database, "SELECT * FROM account WHERE email_address = ?",
                ps -> ps.setString(1, emailAddress),
                rs -> rs.next() ? Optional.of(map(rs)) : Optional.empty());
    }

    @Override
    public List<Account> findAll() {
        return JdbcSupport.query(database, "SELECT * FROM account ORDER BY created_at",
                ps -> {
                },
                rs -> {
                    List<Account> accounts = new ArrayList<>();
                    while (rs.next()) {
                        accounts.add(map(rs));
                    }
                    return accounts;
                });
    }

    private Account map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Account(rs.getString("id"), rs.getString("provider"), rs.getString("email_address"),
                JdbcSupport.instant(rs, "created_at"));
    }
}
