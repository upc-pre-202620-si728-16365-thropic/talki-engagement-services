package com.thropic.talki.gamification.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.thropic.talki.gamification.infrastructure.i18n.ApiMessages;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.time.Instant;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Valida el JWT emitido por identity-service (HS256 con el mismo JWT_SECRET) en
 * /v1/gamification, igual que session-service desde SB1-02-B.
 *
 * <p>SB2-04: el usuario sale del claim {@code userId} del token. Un {@code userId}
 * enviado por el cliente ya no decide de quién son los datos que se devuelven.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Atributo de request con el id del usuario autenticado. */
    public static final String USER_ID_ATTRIBUTE = "talki.authenticatedUserId";

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final ObjectMapper objectMapper;
    private final Key signingKey;

    public JwtAuthenticationFilter(ObjectMapper objectMapper, @Value("${jwt.secret}") String secret) {
        this.objectMapper = objectMapper;
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Rutas públicas: monitoreo y documentación. Todo lo demás exige token.
     *
     * <p>Se exceptúa por lista de rutas públicas y no por el prefijo de las protegidas: la URI
     * cruda conserva la codificación (por ejemplo {@code /v1/%67amification}) mientras Spring MVC
     * enruta con la ruta decodificada, así que un prefijo protegido podía saltarse. Una ruta
     * pública codificada, en cambio, solo termina pidiendo token.
     */
    private static final List<String> PUBLIC_PREFIXES = List.of("/actuator", "/swagger-ui", "/v3/api-docs");

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return PUBLIC_PREFIXES.stream().anyMatch(path::startsWith);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            reject(request, response);
            return;
        }
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(signingKey)
                    .build()
                    .parseClaimsJws(header.substring("Bearer ".length()))
                    .getBody();
            Object userId = claims.get("userId");
            if (userId == null || userId.toString().isBlank()) {
                reject(request, response);
                return;
            }
            request.setAttribute(USER_ID_ATTRIBUTE, userId.toString());
            filterChain.doFilter(request, response);
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("JWT rechazado para {} {}: {}", request.getMethod(), request.getRequestURI(), e.getMessage());
            reject(request, response);
        }
    }

    private void reject(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", "UNAUTHENTICATED");
        body.put("message", ApiMessages.tokenRequired(request));
        body.put("timestamp", Instant.now().toString());
        objectMapper.writeValue(response.getWriter(), body);
    }
}
