package com.example.agenda.dto.response;

import java.util.List;

public record SugestaoServicoResponse(List<CategoriaResponse> categorias, String descricao,
        ReferenciaServicosResponse referencia, String aviso) {
}
