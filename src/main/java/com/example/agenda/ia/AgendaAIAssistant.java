package com.example.agenda.ia;

import java.util.List;

import com.example.agenda.entity.enums.Sentimento;

public interface AgendaAIAssistant {

    boolean disponivel();

    List<String> sugerirCategorias(String nomeServico, String descricao, List<String> categoriasDisponiveis);

    String gerarDescricaoServico(String nomeServico, List<String> categorias);

    AnaliseComentario analisarComentario(String comentario);

    ResumoComentarios resumirComentarios(String nomeNegocio, List<ComentarioAvaliado> comentarios);

    record AnaliseComentario(Sentimento sentimento, boolean ofensivo, String motivo) {
    }

    record ComentarioAvaliado(int nota, String texto) {
    }

    record ResumoComentarios(String resumo, List<Sentimento> sentimentos) {
    }
}
