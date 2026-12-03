package com.example.agenda.dto.response;

import java.time.LocalDate;
import java.util.UUID;

public record LembreteReagendamentoResponse(UUID servicoId, String servicoNome, UUID prestadorId, String nomeNegocio,
        int vezes, long intervaloMedioDias, long diasDesdeUltimo, LocalDate ultimoAtendimento) {
}
