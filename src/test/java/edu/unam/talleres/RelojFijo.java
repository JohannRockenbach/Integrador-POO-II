package edu.unam.talleres;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Reloj fijo para las pruebas: la fecha actual no depende del día en que corren
 * (ADR-010). Las pruebas importan esta configuración y usan {@link #HOY} como
 * fecha de alta.
 */
@TestConfiguration
public class RelojFijo {

    public static final ZoneId ZONA = ZoneId.of("America/Argentina/Buenos_Aires");

    public static final LocalDate HOY = LocalDate.of(2026, 12, 6);

    @Bean
    @Primary
    public Clock relojFijo() {
        return Clock.fixed(HOY.atTime(12, 0).atZone(ZONA).toInstant(), ZONA);
    }
}
