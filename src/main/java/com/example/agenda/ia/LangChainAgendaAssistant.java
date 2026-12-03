package com.example.agenda.ia;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.example.agenda.entity.enums.Sentimento;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.input.PromptTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class LangChainAgendaAssistant implements AgendaAIAssistant {

    private static final Logger log = LoggerFactory.getLogger(LangChainAgendaAssistant.class);

    private final ChatModel model;
    private final JsonMapper jsonMapper;
    private final boolean configurada;
    private final Map<String, PromptTemplate> templates = new ConcurrentHashMap<>();

    public LangChainAgendaAssistant(ChatModel model, JsonMapper jsonMapper, @Value("${app.ia.api-key:}") String apiKey) {
        this.model = model;
        this.jsonMapper = jsonMapper;
        this.configurada = !apiKey.isBlank();
    }

    @Override
    public boolean disponivel() {
        return configurada;
    }

    @Override
    public List<String> sugerirCategorias(String nomeServico, String descricao, List<String> categoriasDisponiveis) {
        JsonNode resposta = executarJson("sugerir-categorias.st", Map.of(
                "nome", nomeServico,
                "descricao", descricao == null ? "(não informada)" : descricao,
                "categorias", String.join(", ", categoriasDisponiveis)));
        if (!resposta.isArray()) throw respostaInvalida();
        List<String> nomes = new ArrayList<>();
        for (int i = 0; i < resposta.size(); i++) nomes.add(resposta.get(i).asString());
        return nomes;
    }

    @Override
    public String gerarDescricaoServico(String nomeServico, List<String> categorias) {
        String texto = executarTemplate("gerar-descricao.st", Map.of(
                "nome", nomeServico,
                "categorias", categorias.isEmpty() ? "(sem categoria)" : String.join(", ", categorias)));
        return limparTexto(texto, 500);
    }

    @Override
    public AnaliseComentario analisarComentario(String comentario) {
        JsonNode resposta = executarJson("analisar-comentario.st", Map.of("comentario", comentario));
        return new AnaliseComentario(sentimento(resposta.path("sentimento")),
                resposta.path("ofensivo").asBoolean(false), resposta.path("motivo").asString(""));
    }

    @Override
    public ResumoComentarios resumirComentarios(String nomeNegocio, List<ComentarioAvaliado> comentarios) {
        StringBuilder lista = new StringBuilder();
        for (int i = 0; i < comentarios.size(); i++) {
            ComentarioAvaliado c = comentarios.get(i);
            lista.append(i + 1).append(". [").append(c.nota()).append("] ").append(c.texto().replace('\n', ' ')).append('\n');
        }
        JsonNode resposta = executarJson("resumir-avaliacoes.st", Map.of("negocio", nomeNegocio, "comentarios", lista.toString()));
        JsonNode sentimentos = resposta.path("sentimentos");
        List<Sentimento> classificados = new ArrayList<>();
        for (int i = 0; i < comentarios.size(); i++) {
            classificados.add(sentimentos.isArray() && i < sentimentos.size() ? sentimento(sentimentos.get(i)) : null);
        }
        String resumo = resposta.path("resumo").asString("");
        if (resumo.isBlank()) throw respostaInvalida();
        return new ResumoComentarios(limparTexto(resumo, 400), classificados);
    }

    private String executarTemplate(String arquivo, Map<String, Object> variaveis) {
        if (!configurada) {
            throw new IAIndisponivelException("IA não configurada. Defina a variável OPENAI_API_KEY e reinicie o backend");
        }
        PromptTemplate template = templates.computeIfAbsent(arquivo, this::carregarTemplate);
        try {
            return model.chat(template.apply(variaveis).text());
        } catch (RuntimeException e) {
            log.warn("Falha ao consultar a IA com o template {}: {}", arquivo, e.getMessage());
            throw new IAIndisponivelException("Não foi possível consultar a IA agora. Tente novamente em instantes", e);
        }
    }

    private JsonNode executarJson(String arquivo, Map<String, Object> variaveis) {
        String resposta = executarTemplate(arquivo, variaveis);
        int inicio = indiceInicioJson(resposta);
        int fim = Math.max(resposta.lastIndexOf('}'), resposta.lastIndexOf(']'));
        if (inicio < 0 || fim < inicio) throw respostaInvalida();
        try {
            return jsonMapper.readTree(resposta.substring(inicio, fim + 1));
        } catch (JacksonException e) {
            log.warn("Resposta da IA não é JSON válido ({}): {}", arquivo, resposta);
            throw respostaInvalida();
        }
    }

    private PromptTemplate carregarTemplate(String arquivo) {
        try {
            return PromptTemplate.from(new ClassPathResource("prompts/" + arquivo).getContentAsString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("Template de prompt não encontrado: " + arquivo, e);
        }
    }

    private static int indiceInicioJson(String texto) {
        int objeto = texto.indexOf('{');
        int lista = texto.indexOf('[');
        if (objeto < 0) return lista;
        if (lista < 0) return objeto;
        return Math.min(objeto, lista);
    }

    private static Sentimento sentimento(JsonNode valor) {
        try {
            return Sentimento.valueOf(valor.asString("").strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String limparTexto(String texto, int limite) {
        String limpo = texto.strip().replaceAll("^[\"'“]+|[\"'”]+$", "").strip();
        return limpo.length() <= limite ? limpo : limpo.substring(0, limite).strip();
    }

    private static IAIndisponivelException respostaInvalida() {
        return new IAIndisponivelException("A IA retornou uma resposta em formato inesperado. Tente novamente");
    }
}
