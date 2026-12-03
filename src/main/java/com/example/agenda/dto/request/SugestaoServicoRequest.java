package com.example.agenda.dto.request;

import com.example.agenda.validation.RequestDeserializers.StrictString;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

public record SugestaoServicoRequest(
        @NotBlank(message = "Informe o nome do serviço para receber sugestões")
        @Size(max = 150, message = "Nome do serviço deve ter até 150 caracteres")
        @JsonDeserialize(using = StrictString.class) String nome,
        @Size(max = 500, message = "Descrição do serviço deve ter até 500 caracteres")
        @JsonDeserialize(using = StrictString.class) String descricao) {
    public SugestaoServicoRequest {
        nome = nome == null ? null : nome.strip();
        descricao = descricao == null || descricao.isBlank() ? null : descricao.strip();
    }
}
