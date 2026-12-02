package com.mood.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class JwtProviderTest {

    private static final String SECRET = Base64.getEncoder()
            .encodeToString("test-secret-key-for-junit-only-0123456789abcdef".getBytes());
    private static final String OTHER_SECRET = Base64.getEncoder()
            .encodeToString("another-secret-key-totally-different-987654321".getBytes());

    @Test
    void 토큰을_만들고_읽으면_같은_회원번호가_나온다() {
        JwtProvider provider = new JwtProvider(SECRET, 3600000);

        String token = provider.createToken(1L);

        assertThat(provider.getUserId(token)).isEqualTo(1L);
    }

    @Test
    void 다른_키로_만든_토큰은_거부된다() {
        JwtProvider fake = new JwtProvider(OTHER_SECRET, 3600000);
        JwtProvider real = new JwtProvider(SECRET, 3600000);

        String fakeToken = fake.createToken(1L);

        assertThrows(JwtException.class, () -> real.getUserId(fakeToken));
    }

    @Test
    void 만료된_토큰은_거부된다() {
        JwtProvider provider = new JwtProvider(SECRET, -1000);

        String token = provider.createToken(1L);

        assertThrows(ExpiredJwtException.class, () -> provider.getUserId(token));
    }
}