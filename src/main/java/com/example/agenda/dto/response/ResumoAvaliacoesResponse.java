package com.example.agenda.dto.response;

import java.util.UUID;

public record ResumoAvaliacoesResponse(UUID prestadorId, String resumo, String aviso, long positivos,
        long neutros, long negativos, long totalComentarios) {
}
