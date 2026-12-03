package com.example.agenda.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.agenda.dto.response.ResumoAvaliacoesResponse;
import com.example.agenda.entity.Avaliacao;
import com.example.agenda.entity.Prestador;
import com.example.agenda.entity.enums.Sentimento;
import com.example.agenda.ia.AgendaAIAssistant;
import com.example.agenda.ia.AgendaAIAssistant.AnaliseComentario;
import com.example.agenda.ia.AgendaAIAssistant.ComentarioAvaliado;
import com.example.agenda.ia.AgendaAIAssistant.ResumoComentarios;
import com.example.agenda.ia.IAIndisponivelException;
import com.example.agenda.repository.AvaliacaoRepository;
import com.example.agenda.repository.PrestadorRepository;

@Service
@Transactional(readOnly = true)
public class AnaliseAvaliacaoService {

    private static final Logger log = LoggerFactory.getLogger(AnaliseAvaliacaoService.class);
    private static final int MINIMO_COMENTARIOS = 3;
    private static final int MAXIMO_COMENTARIOS = 40;

    private final AgendaAIAssistant ia;
    private final AvaliacaoRepository avaliacoes;
    private final PrestadorRepository prestadores;
    private final Map<UUID, ResumoEmCache> cache = new ConcurrentHashMap<>();

    public AnaliseAvaliacaoService(AgendaAIAssistant ia, AvaliacaoRepository avaliacoes, PrestadorRepository prestadores) {
        this.ia = ia;
        this.avaliacoes = avaliacoes;
        this.prestadores = prestadores;
    }

    public Sentimento moderar(String comentario) {
        if (comentario == null || !ia.disponivel()) return null;
        AnaliseComentario analise;
        try {
            analise = ia.analisarComentario(comentario);
        } catch (IAIndisponivelException e) {
            log.warn("Avaliação publicada sem moderação da IA: {}", e.getReason());
            return null;
        }
        if (analise.ofensivo()) {
            log.info("Comentário recusado pela moderação da IA: {}", analise.motivo());
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "O comentário foi identificado como ofensivo e não pode ser publicado. Reescreva de forma respeitosa");
        }
        return analise.sentimento();
    }

    @Transactional
    public ResumoAvaliacoesResponse resumir(UUID prestadorId) {
        Prestador prestador = prestadores.findById(prestadorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Prestador não encontrado"));
        List<Avaliacao> comComentario = avaliacoes.findByAgendamentoServicoPrestadorIdOrderByDataAvaliacaoDesc(prestadorId)
                .stream().filter(avaliacao -> avaliacao.getComentario() != null).toList();
        List<Avaliacao> recentes = comComentario.stream().limit(MAXIMO_COMENTARIOS).toList();

        String resumo = null;
        String aviso = null;
        if (recentes.size() < MINIMO_COMENTARIOS) {
            aviso = "Ainda há poucos comentários para gerar um resumo";
        } else if (!ia.disponivel()) {
            aviso = "Resumo automático indisponível: a IA não está configurada";
        } else {
            try {
                resumo = resumoAtualizado(prestador, recentes);
            } catch (IAIndisponivelException e) {
                aviso = "Não foi possível gerar o resumo agora. Tente novamente mais tarde";
            }
        }

        Map<Sentimento, Long> totais = comComentario.stream().filter(avaliacao -> avaliacao.getSentimento() != null)
                .collect(Collectors.groupingBy(Avaliacao::getSentimento, Collectors.counting()));
        return new ResumoAvaliacoesResponse(prestadorId, resumo, aviso, totais.getOrDefault(Sentimento.POSITIVO, 0L),
                totais.getOrDefault(Sentimento.NEUTRO, 0L), totais.getOrDefault(Sentimento.NEGATIVO, 0L), comComentario.size());
    }

    private String resumoAtualizado(Prestador prestador, List<Avaliacao> recentes) {
        int assinatura = recentes.stream().map(a -> a.getId() + ":" + a.getNota() + ":" + a.getComentario())
                .sorted().toList().hashCode();
        ResumoEmCache emCache = cache.get(prestador.getId());
        if (emCache != null && emCache.assinatura() == assinatura) return emCache.resumo();

        ResumoComentarios gerado = ia.resumirComentarios(prestador.getNomeNegocio(),
                recentes.stream().map(a -> new ComentarioAvaliado(a.getNota(), a.getComentario())).toList());
        for (int i = 0; i < recentes.size(); i++) {
            Avaliacao avaliacao = recentes.get(i);
            Sentimento sentimento = gerado.sentimentos().get(i);
            if (avaliacao.getSentimento() == null && sentimento != null) avaliacao.setSentimento(sentimento);
        }
        cache.put(prestador.getId(), new ResumoEmCache(assinatura, gerado.resumo()));
        return gerado.resumo();
    }

    private record ResumoEmCache(int assinatura, String resumo) {
    }
}
