package edu.unam.talleres.dto;

import java.util.List;

public record FormularioEdicion(List<TallerEdicionOpcion> talleres, String tallerId, String version,
        String nombre, String fecha, String fechaLimiteInscripcion, String cupo, boolean editando,
        String error, String mensaje) {

    public static FormularioEdicion seleccion(List<TallerEdicionOpcion> talleres, String error, String mensaje) {
        return new FormularioEdicion(talleres, "", "", "", "", "", "", false, error, mensaje);
    }

    public static FormularioEdicion edicion(List<TallerEdicionOpcion> talleres, String tallerId, String version,
            String nombre, String fecha, String fechaLimiteInscripcion, String cupo, String error, String mensaje) {
        return new FormularioEdicion(talleres, tallerId, version, nombre, fecha, fechaLimiteInscripcion, cupo,
                true, error, mensaje);
    }
}
