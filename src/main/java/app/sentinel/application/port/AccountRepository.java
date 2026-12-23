package app.sentinel.application.port;

import app.sentinel.domain.Account;

import java.util.List;
import java.util.Optional;

public interface AccountRepository {
    void save(Account account);

    Optional<Account> findById(String id);

    Optional<Account> findByEmail(String emailAddress);

    List<Account> findAll();
}
