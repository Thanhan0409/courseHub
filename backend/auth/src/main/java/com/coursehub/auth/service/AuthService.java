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
import com.coursehub.auth.exception.InvalidRefreshTokenException;
import com.coursehub.auth.model.UserAccount;
import com.coursehub.auth.repository.AccountRepository;
import java.time.Clock;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final Clock clock;

    public AuthService(
            AccountRepository accountRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            RefreshTokenService refreshTokenService,
            Clock clock) {
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.clock = clock;
    }

    public CheckEmailResponse checkEmail(CheckEmailRequest request) {
        boolean exists = accountRepository.findByEmail(request.email()).isPresent();
        return new CheckEmailResponse(request.email(), exists ? NextStep.LOGIN : NextStep.REGISTER);
    }

    public AuthResponse register(RegisterRequest request) {
        if (accountRepository.findByEmail(request.email()).isPresent()) {
            throw new DuplicateEmailException();
        }
        var account = new UserAccount(
                request.email(),
                request.firstName(),
                request.lastName(),
                passwordEncoder.encode(request.password()),
                UserAccount.Role.STUDENT,
                UserAccount.Status.ACTIVE,
                clock.instant());
        UserAccount saved;
        try {
            saved = accountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException exception) {
            if (accountRepository.findByEmail(request.email()).isPresent()) {
                throw new DuplicateEmailException();
            }
            throw exception;
        }
        return authenticate(saved);
    }

    public AuthResponse login(LoginRequest request) {
        UserAccount account = accountRepository.findByEmail(request.email())
                .orElseThrow(InvalidCredentialsException::new);
        if (!account.isActive() || !passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        return authenticate(account);
    }

    @Transactional
    public AuthResponse refresh(String refreshToken) {
        Long accountId = refreshTokenService.consume(refreshToken)
                .orElseThrow(InvalidRefreshTokenException::new);
        UserAccount account = accountRepository.findById(accountId)
                .filter(UserAccount::isActive)
                .orElseThrow(InvalidRefreshTokenException::new);
        return authenticate(account);
    }

    public void logout(String refreshToken) {
        refreshTokenService.revoke(refreshToken);
    }

    public AccountResponse currentAccount(String subject) {
        if (subject == null) {
            throw new InvalidCredentialsException();
        }
        final Long id;
        try {
            id = Long.parseLong(subject);
        } catch (NumberFormatException exception) {
            throw new InvalidCredentialsException();
        }
        UserAccount account = accountRepository.findById(id)
                .filter(UserAccount::isActive)
                .orElseThrow(InvalidCredentialsException::new);
        return new AccountResponse(
                account.getId().toString(),
                account.getEmail(),
                account.getFirstName(),
                account.getLastName(),
                account.getRole().name());
    }

    private AuthResponse authenticate(UserAccount account) {
        RefreshTokenService.IssuedToken refreshToken = refreshTokenService.issue(account.getId());
        return jwtService.authenticate(account, refreshToken.value(), refreshToken.expiresIn());
    }
}