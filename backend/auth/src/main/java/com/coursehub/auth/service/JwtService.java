package com.coursehub.auth.service;

import com.coursehub.auth.config.JwtConfig;
import com.coursehub.auth.dto.AccountResponse;
import com.coursehub.auth.dto.AuthResponse;
import com.coursehub.auth.model.UserAccount;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private static final Duration TOKEN_LIFETIME = Duration.ofMinutes(15);

    private final JwtEncoder jwtEncoder;
    private final Clock clock;

    public JwtService(JwtEncoder jwtEncoder, Clock clock) {
        this.jwtEncoder = jwtEncoder;
        this.clock = clock;
    }

    public AuthResponse authenticate(UserAccount account, String refreshToken, long refreshTokenExpiresIn) {
        var now = clock.instant();
        var claims = JwtClaimsSet.builder()
                .issuer(JwtConfig.ISSUER)
                .subject(account.getId().toString())
                .claim("role", account.getRole().name())
                .issuedAt(now)
                .expiresAt(now.plus(TOKEN_LIFETIME))
                .id(UUID.randomUUID().toString())
                .build();
        var header = JwsHeader.with(SignatureAlgorithm.RS256).build();
        var token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims));
        var response = new AccountResponse(
                account.getId().toString(),
                account.getEmail(),
                account.getFirstName(),
                account.getLastName(),
                account.getRole().name());
        return new AuthResponse(token.getTokenValue(), refreshToken, "Bearer", TOKEN_LIFETIME.toSeconds(),
                refreshTokenExpiresIn, response);
    }
}