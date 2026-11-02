package com.coursehub.auth.repository;

import com.coursehub.auth.model.Account;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryAccountRepository implements AccountRepository {

    private final ConcurrentMap<String, Account> accountsByEmail = new ConcurrentHashMap<>();

    @Override
    public Optional<Account> findByEmail(String email) {
        return Optional.ofNullable(accountsByEmail.get(email));
    }

    @Override
    public Optional<Account> findById(UUID id) {
        return accountsByEmail.values().stream().filter(account -> account.id().equals(id)).findFirst();
    }

    @Override
    public boolean saveIfAbsent(Account account) {
        return accountsByEmail.putIfAbsent(account.email(), account) == null;
    }
}
