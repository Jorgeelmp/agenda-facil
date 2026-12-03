package com.example.agenda.dto.response;

import java.util.List;

public record RecomendacoesResponse(List<ServicoRecomendadoResponse> servicos,
        List<LembreteReagendamentoResponse> lembretes) {
}
