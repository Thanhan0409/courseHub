package com.coursehub.auth.service;

import com.coursehub.auth.dto.AccountResponse;
import com.coursehub.auth.dto.AuthResponse;
import com.coursehub.auth.dto.CheckEmailRequest;
import com.coursehub.auth.dto.CheckEmailResponse;
import com.coursehub.auth.dto.CheckEmailResponse.NextStep;
import com.coursehub.auth.dto.LoginRequest;
import com.coursehub.auth.dto.RegisterRequest;
import com.coursehub.auth.exception.DuplicateEmailException;
import com.coursehub.auth.exception.InvalidCredentialsException;
import com.coursehub.auth.model.Account;
import com.coursehub.auth.repository.AccountRepository;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(AccountRepository accountRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public CheckEmailResponse checkEmail(CheckEmailRequest request) {
        boolean exists = accountRepository.findByEmail(request.email()).isPresent();
        return new CheckEmailResponse(request.email(), exists ? NextStep.LOGIN : NextStep.REGISTER);
    }

    public AuthResponse register(RegisterRequest request) {
        Account account = new Account(UUID.randomUUID(), request.email(), request.firstName(), request.lastName(),
                passwordEncoder.encode(request.password()));
        if (!accountRepository.saveIfAbsent(account)) {
            throw new DuplicateEmailException();
        }
        return jwtService.authenticate(account);
    }

    public AuthResponse login(LoginRequest request) {
        Account account = accountRepository.findByEmail(request.email())
                .orElseThrow(InvalidCredentialsException::new);
        if (!passwordEncoder.matches(request.password(), account.passwordHash())) {
            throw new InvalidCredentialsException();
        }
        return jwtService.authenticate(account);
    }

    public AccountResponse currentAccount(String subject) {
        if (subject == null) {
            throw new InvalidCredentialsException();
        }
        final UUID id;
        try {
            id = UUID.fromString(subject);
        } catch (IllegalArgumentException exception) {
            throw new InvalidCredentialsException();
        }
        Account account = accountRepository.findById(id).orElseThrow(InvalidCredentialsException::new);
        return new AccountResponse(account.id(), account.email(), account.firstName(), account.lastName());
    }
}
