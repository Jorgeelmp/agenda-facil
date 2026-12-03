package com.example.agenda.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.example.agenda.entity.Categoria;
import com.example.agenda.entity.Servico;

public record ServicoRecomendadoResponse(UUID servicoId, String servicoNome, UUID prestadorId, String nomeNegocio,
        BigDecimal preco, Integer duracaoMinutos, List<String> categorias, Double notaMedia, long totalAvaliacoes,
        String motivo) {

    public static ServicoRecomendadoResponse fromEntity(Servico servico, Double notaMedia, long totalAvaliacoes, String motivo) {
        return new ServicoRecomendadoResponse(servico.getId(), servico.getNome(), servico.getPrestador().getId(),
                servico.getPrestador().getNomeNegocio(), servico.getPreco(), servico.getDuracaoMinutos(),
                servico.getCategorias().stream().map(Categoria::getNome).sorted(String.CASE_INSENSITIVE_ORDER).toList(),
                notaMedia, totalAvaliacoes, motivo);
    }
}
