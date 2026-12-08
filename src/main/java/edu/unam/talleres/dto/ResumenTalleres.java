package edu.unam.talleres.dto;

import java.util.List;

public record ResumenTalleres(long talleresAbiertos, long inscriptosVigentes, long proximosCierres,
        List<TallerResumen> talleres) {
}
