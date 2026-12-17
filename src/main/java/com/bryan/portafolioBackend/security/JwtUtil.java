package com.bryan.portafolioBackend.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;

@Component
public class JwtUtil {

    private final SecretKey SECRET_KEY;
    private final long EXPIRATION_TIME;

    // El secreto NO va hardcodeado. Se inyecta desde la variable de entorno JWT_SECRET.
    // Si no está definida, la aplicación falla al arrancar (fail-fast) en lugar de
    // usar una clave débil que cualquiera podría conocer.
    public JwtUtil(@Value("${jwt.secret}") String secretKey,
                   @Value("${jwt.expiration:86400000}") long expirationTime) {
        this.SECRET_KEY = Keys.hmacShaKeyFor(secretKey.getBytes());
        this.EXPIRATION_TIME = expirationTime; // por defecto 1 día
    }

    // 1. Crear el token (lo que ya tenías)
    public String generateToken(String email) {
        return Jwts.builder()
                .subject(email)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + EXPIRATION_TIME))
                .signWith(SECRET_KEY)
                .compact();
    }

    // 2. NUEVO: Leer el email que está encriptado dentro del token
    public String extractEmail(String token) {
        return Jwts.parser()
                .verifyWith(SECRET_KEY)
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();
    }

    // 3. NUEVO: Verificar si el token es válido y no ha sido alterado
    public boolean isTokenValid(String token) {
        try {
            Jwts.parser().verifyWith(SECRET_KEY).build().parseSignedClaims(token);
            return true;
        } catch (Exception e) {
            return false; // Si la firma está mal o caducó, devuelve falso
        }
    }
}
