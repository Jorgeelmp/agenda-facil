package com.example.agenda.dto.response;

import java.math.BigDecimal;

public record ReferenciaServicosResponse(int quantidade, String criterio, Integer duracaoMediaMinutos,
        BigDecimal precoMedio, BigDecimal precoMinimo, BigDecimal precoMaximo) {
}
