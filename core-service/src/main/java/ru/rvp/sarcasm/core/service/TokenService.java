package ru.rvp.sarcasm.core.service;

import java.time.Duration;
import java.time.Instant;

import org.springframework.stereotype.Service;

import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;

import ru.rvp.sarcasm.core.config.JwtProperties;
import ru.rvp.sarcasm.core.domain.User;

@Service
public class TokenService {

    private final JwtEncoder encoder;
    private final JwtProperties props;

    public TokenService(JwtEncoder encoder, JwtProperties props) {
        this.encoder = encoder;
        this.props = props;
    }

    public String issue(User user) {
        Duration ttl = user.getRole() == ru.rvp.sarcasm.core.domain.Role.ADMIN
                ? props.adminTtl()
                : props.assessorTtl();

        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(props.issuer())
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                // sub = user_id: контроллеры берут id только отсюда, никогда из тела запроса
                .subject(String.valueOf(user.getId()))
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
