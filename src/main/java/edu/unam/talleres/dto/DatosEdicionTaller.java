package edu.unam.talleres.dto;

import java.time.LocalDate;

public record DatosEdicionTaller(String nombre, LocalDate fecha, LocalDate fechaLimiteInscripcion,
        int cupo, long version) {
}
