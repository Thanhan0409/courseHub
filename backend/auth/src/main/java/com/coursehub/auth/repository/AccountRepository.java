package com.coursehub.auth.repository;

import com.coursehub.auth.model.Account;

import java.util.Optional;
import java.util.UUID;

public interface AccountRepository {

    Optional<Account> findByEmail(String email);

    Optional<Account> findById(UUID id);

    // Returns false if this email already belongs to an account.
    boolean saveIfAbsent(Account account);
}
