package edu.sv.ues.dam235.apirestdemo.utilities;

import edu.sv.ues.dam235.apirestdemo.dtos.TokenDTO;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class JwtUtil {

    @Value("${app.jwt.secret}")
    private String secretKey;

    @Value("${app.jwt.expiration-ms}")
    private long expirationMs;

    @Value("${app.jwt.refresh-expiration-ms:604800000}")
    private long refreshExpirationMs;

    private final Set<String> invalidatedTokens = Collections.newSetFromMap(new ConcurrentHashMap<>());

    public String extractUsername(String token) {
        return extractClaims(token, Claims::getSubject);
    }

    public Date extractExpiration(String token) {
        return extractClaims(token, Claims::getExpiration);
    }

    public <T> T extractClaims(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extactAllClaims(token);
        return claimsResolver.apply(claims);
    }

    public Claims extactAllClaims(String token) {
        return Jwts.parser().setSigningKey(secretKey).parseClaimsJws(token).getBody();
    }

    public boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    public TokenDTO generateToken(String userName, UserDetails userDetails) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("authorities", authoritiesOf(userDetails));
        claims.put("tokenType", "access");
        TokenDTO newToken = createToken(claims, userName, expirationMs);
        newToken.setExpireIn(String.valueOf(expirationMs));
        return newToken;
    }

    public String generateRefreshToken(String userName, UserDetails userDetails) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("authorities", authoritiesOf(userDetails));
        claims.put("tokenType", "refresh");
        claims.put("jti", UUID.randomUUID().toString());
        return createJwt(claims, userName, refreshExpirationMs);
    }

    public long getRefreshExpirationMs() {
        return refreshExpirationMs;
    }

    private static String authoritiesOf(UserDetails userDetails) {
        return userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.joining(","));
    }

    private TokenDTO createToken(Map<String, Object> claims, String userName, long expiration) {
        TokenDTO newToken = new TokenDTO();
        newToken.setExpireIn(String.valueOf(expiration));
        newToken.setToken(createJwt(claims, userName, expiration));
        return newToken;
    }

    private String createJwt(Map<String, Object> claims, String userName, long expiration) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(userName)
                .setIssuedAt(new Date(now))
                .setExpiration(new Date(now + expiration))
                .signWith(SignatureAlgorithm.HS256, secretKey).compact();
    }

    public boolean validateToken(String token, UserDetails userDetails) {
        final String userName = extractUsername(token);
        return userName.equals(userDetails.getUsername()) && !isTokenExpired(token);
    }

    /** Los tokens de acceso no sirven como refresh: el claim tokenType debe ser exactamente refresh. */
    public boolean validateRefreshToken(String token) {
        try {
            if (token == null || token.isBlank() || invalidatedTokens.contains(token)) {
                return false;
            }
            Claims claims = extactAllClaims(token);
            if (isTokenExpired(token)) {
                return false;
            }
            return "refresh".equals(claims.get("tokenType"));
        } catch (Exception e) {
            return false;
        }
    }

    public boolean validatedTokenPermission(String token) {
        try {
            if (token == null || token.isBlank() || invalidatedTokens.contains(token)) {
                return false;
            }
            Claims claims = extactAllClaims(token);
            if (isTokenExpired(token)) {
                return false;
            }
            String email = claims.getSubject();
            Object rawAuthorities = claims.get("authorities");
            String authoritiesClaim = rawAuthorities == null ? "" : rawAuthorities.toString();

            List<GrantedAuthority> authorities = new ArrayList<>();
            for (String authority : authoritiesClaim.split(",")) {
                if (!authority.isBlank()) {
                    authorities.add(new SimpleGrantedAuthority(authority.trim()));
                }
            }

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(email, null, authorities);
            SecurityContextHolder.getContext().setAuthentication(authentication);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public void invalidateToken(String token) {
        if (token != null) {
            invalidatedTokens.add(token);
        }
        SecurityContextHolder.clearContext();
    }
}
