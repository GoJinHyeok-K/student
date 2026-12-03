package com.example.eduhub.auth.service;

import com.example.eduhub.auth.config.JwtConfig.JwtProperties;
import com.example.eduhub.auth.domain.Employee;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** 액세스 토큰 발급 (D-15). sub = 사원 id, role = EMPLOYEE | ADMIN. */
@Service
public class TokenService {

  static final String ISSUER = "eduhub";

  private final JwtEncoder encoder;
  private final JwtProperties properties;
  private final Clock clock;

  public TokenService(JwtEncoder encoder, JwtProperties properties, Clock clock) {
    this.encoder = encoder;
    this.properties = properties;
    this.clock = clock;
  }

  public String issue(Employee employee) {
    Instant now = clock.instant();
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .issuer(ISSUER)
            .subject(String.valueOf(employee.getId()))
            .claim("role", employee.getRole().name())
            .issuedAt(now)
            .expiresAt(now.plus(properties.ttl()))
            .build();
    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
    return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
  }

  public long ttlSeconds() {
    return properties.ttl().toSeconds();
  }
}
