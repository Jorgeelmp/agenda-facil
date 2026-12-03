package com.example.agenda.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.agenda.dto.request.SugestaoServicoRequest;
import com.example.agenda.dto.response.CategoriaResponse;
import com.example.agenda.dto.response.ReferenciaServicosResponse;
import com.example.agenda.dto.response.SugestaoServicoResponse;
import com.example.agenda.entity.Categoria;
import com.example.agenda.entity.Servico;
import com.example.agenda.ia.AgendaAIAssistant;
import com.example.agenda.ia.IAIndisponivelException;
import com.example.agenda.repository.CategoriaRepository;
import com.example.agenda.repository.ServicoRepository;

@Service
@Transactional(readOnly = true)
public class SugestaoServicoService {

    private static final int MAXIMO_CATEGORIAS = 3;
    private static final Set<String> PALAVRAS_IGNORADAS = Set.of("com", "sem", "para", "das", "dos", "por", "the");

    private final AgendaAIAssistant ia;
    private final CategoriaRepository categorias;
    private final ServicoRepository servicos;

    public SugestaoServicoService(AgendaAIAssistant ia, CategoriaRepository categorias, ServicoRepository servicos) {
        this.ia = ia;
        this.categorias = categorias;
        this.servicos = servicos;
    }

    public SugestaoServicoResponse sugerir(SugestaoServicoRequest request) {
        List<Categoria> todas = categorias.findAllByOrderByNomeAsc();
        List<Categoria> sugeridas = List.of();
        String descricao = null;
        String aviso = null;
        try {
            sugeridas = categoriasExistentes(ia.sugerirCategorias(request.nome(), request.descricao(),
                    todas.stream().map(Categoria::getNome).toList()), todas);
            descricao = ia.gerarDescricaoServico(request.nome(), sugeridas.stream().map(Categoria::getNome).toList());
        } catch (IAIndisponivelException e) {
            aviso = e.getReason();
        }
        return new SugestaoServicoResponse(sugeridas.stream().map(CategoriaResponse::fromEntity).toList(), descricao,
                referencia(request.nome(), sugeridas), aviso);
    }

    private static List<Categoria> categoriasExistentes(List<String> nomes, List<Categoria> todas) {
        Map<String, Categoria> porNome = todas.stream()
                .collect(Collectors.toMap(c -> normalizar(c.getNome()), Function.identity(), (a, b) -> a));
        return nomes.stream().map(nome -> porNome.get(normalizar(nome))).filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new)).stream().limit(MAXIMO_CATEGORIAS).toList();
    }

    private ReferenciaServicosResponse referencia(String nome, List<Categoria> sugeridas) {
        Set<String> palavrasDoNome = palavras(nome);
        List<Servico> ativos = servicos.findAll((root, query, cb) -> cb.isTrue(root.get("ativo")), Sort.unsorted());

        List<Servico> parecidos = new ArrayList<>();
        long maisPalavras = 0;
        for (Servico servico : ativos) {
            long comuns = palavras(servico.getNome()).stream().filter(palavrasDoNome::contains).count();
            if (comuns == 0 || comuns < maisPalavras) continue;
            if (comuns > maisPalavras) {
                parecidos.clear();
                maisPalavras = comuns;
            }
            parecidos.add(servico);
        }
        String criterio = "Serviços com nome parecido";
        if (parecidos.isEmpty() && !sugeridas.isEmpty()) {
            Categoria principal = sugeridas.get(0);
            parecidos = ativos.stream()
                    .filter(s -> s.getCategorias().stream().anyMatch(c -> c.getId().equals(principal.getId()))).toList();
            criterio = "Serviços da categoria " + principal.getNome();
        }
        if (parecidos.isEmpty()) return null;

        double duracaoMedia = parecidos.stream().mapToInt(Servico::getDuracaoMinutos).average().orElse(0);
        BigDecimal soma = parecidos.stream().map(Servico::getPreco).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new ReferenciaServicosResponse(parecidos.size(), criterio,
                Math.max(5, (int) Math.round(duracaoMedia / 5) * 5),
                soma.divide(BigDecimal.valueOf(parecidos.size()), 2, RoundingMode.HALF_UP),
                parecidos.stream().map(Servico::getPreco).min(BigDecimal::compareTo).orElseThrow(),
                parecidos.stream().map(Servico::getPreco).max(BigDecimal::compareTo).orElseThrow());
    }

    private static Set<String> palavras(String texto) {
        return Arrays.stream(normalizar(texto).split("[^a-z0-9]+"))
                .filter(p -> p.length() >= 3 && !PALAVRAS_IGNORADAS.contains(p))
                .map(p -> p.length() > 3 && p.endsWith("s") ? p.substring(0, p.length() - 1) : p)
                .collect(Collectors.toSet());
    }

    private static String normalizar(String texto) {
        return Normalizer.normalize(texto.strip(), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
