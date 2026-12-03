package com.example.agenda.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.agenda.config.JWTUserData;
import com.example.agenda.dto.response.LembreteReagendamentoResponse;
import com.example.agenda.dto.response.RecomendacoesResponse;
import com.example.agenda.dto.response.ServicoRecomendadoResponse;
import com.example.agenda.entity.Agendamento;
import com.example.agenda.entity.Avaliacao;
import com.example.agenda.entity.Categoria;
import com.example.agenda.entity.Servico;
import com.example.agenda.entity.enums.StatusAgendamento;
import com.example.agenda.repository.AgendamentoRepository;
import com.example.agenda.repository.AvaliacaoRepository;
import com.example.agenda.repository.AvaliacaoRepository.NotaPrestador;
import com.example.agenda.repository.ServicoRepository;

@Service
@Transactional(readOnly = true)
public class RecomendacaoService {

    private static final int LIMITE_RECOMENDACOES = 6;
    private static final int LIMITE_SIMILARES = 4;
    private static final int LIMITE_LEMBRETES = 3;
    private static final double PESO_MEDIA_GERAL = 5;
    private static final long INTERVALO_MINIMO_DIAS = 7;
    private static final double ANTECEDENCIA_LEMBRETE = 0.8;

    private final AgendamentoRepository agendamentos;
    private final AvaliacaoRepository avaliacoes;
    private final ServicoRepository servicos;
    private final PrestadorService prestadores;
    private final Clock clock;

    public RecomendacaoService(AgendamentoRepository agendamentos, AvaliacaoRepository avaliacoes,
            ServicoRepository servicos, PrestadorService prestadores, Clock clock) {
        this.agendamentos = agendamentos;
        this.avaliacoes = avaliacoes;
        this.servicos = servicos;
        this.prestadores = prestadores;
        this.clock = clock;
    }

    public RecomendacoesResponse recomendar(JWTUserData userData) {
        LocalDateTime agora = LocalDateTime.now(clock);
        List<Agendamento> historico = agendamentos.findHistoricoByClienteIdOrderByDataHoraAsc(userData.userId());
        Map<UUID, Integer> notasDoCliente = avaliacoes.findByAgendamentoClienteIdOrderByDataAvaliacaoDesc(userData.userId())
                .stream().collect(Collectors.toMap(a -> a.getAgendamento().getId(), Avaliacao::getNota));

        Map<UUID, Double> afinidade = new HashMap<>();
        Map<UUID, List<Integer>> notasPorPrestador = new HashMap<>();
        Set<UUID> jaMarcados = new HashSet<>();
        for (Agendamento agendamento : historico) {
            if (agendamento.getStatus() == StatusAgendamento.CANCELADO) continue;
            Integer nota = notasDoCliente.get(agendamento.getId());
            double peso = nota == null ? 1 : nota >= 4 ? 2 : nota <= 2 ? 0 : 1;
            agendamento.getServico().getCategorias().forEach(c -> afinidade.merge(c.getId(), peso, Double::sum));
            if (nota != null) {
                notasPorPrestador.computeIfAbsent(agendamento.getServico().getPrestador().getId(), id -> new ArrayList<>()).add(nota);
            }
            if (marcadoNoFuturo(agendamento, agora)) jaMarcados.add(agendamento.getServico().getId());
        }
        Set<UUID> prestadoresMalAvaliados = notasPorPrestador.entrySet().stream()
                .filter(e -> e.getValue().stream().mapToInt(Integer::intValue).average().orElse(5) <= 2)
                .map(Map.Entry::getKey).collect(Collectors.toSet());
        double maiorAfinidade = afinidade.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);

        Notas notas = notas();
        Map<UUID, Long> procura = procura();
        double maiorProcura = procura.values().stream().mapToLong(Long::longValue).max().orElse(0);
        List<Candidato> candidatos = new ArrayList<>();
        for (Servico servico : catalogoAtivo()) {
            UUID prestadorId = servico.getPrestador().getId();
            if (jaMarcados.contains(servico.getId()) || prestadoresMalAvaliados.contains(prestadorId)) continue;
            Categoria favorita = servico.getCategorias().stream()
                    .max(Comparator.comparingDouble(c -> afinidade.getOrDefault(c.getId(), 0.0))).orElse(null);
            double gosto = favorita == null || maiorAfinidade == 0 ? 0 : afinidade.getOrDefault(favorita.getId(), 0.0) / maiorAfinidade;
            double qualidade = notas.qualidade(prestadorId);
            double popularidade = maiorProcura == 0 ? 0
                    : Math.log1p(procura.getOrDefault(servico.getId(), 0L)) / Math.log1p(maiorProcura);
            double pontuacao = maiorAfinidade > 0
                    ? 0.6 * gosto + 0.3 * qualidade + 0.1 * popularidade
                    : 0.7 * qualidade + 0.3 * popularidade;
            candidatos.add(new Candidato(servico, pontuacao, motivo(gosto, favorita, notas.de(prestadorId), popularidade)));
        }

        return new RecomendacoesResponse(melhores(candidatos, LIMITE_RECOMENDACOES, 2, notas), lembretes(historico, agora));
    }

    public List<ServicoRecomendadoResponse> similares(UUID prestadorId) {
        prestadores.buscarEntidade(prestadorId);
        List<Servico> catalogo = catalogoAtivo();
        Set<UUID> categoriasDoPrestador = catalogo.stream().filter(s -> s.getPrestador().getId().equals(prestadorId))
                .flatMap(s -> s.getCategorias().stream()).map(Categoria::getId).collect(Collectors.toSet());
        if (categoriasDoPrestador.isEmpty()) return List.of();

        Notas notas = notas();
        Map<UUID, Long> procura = procura();
        double maiorProcura = procura.values().stream().mapToLong(Long::longValue).max().orElse(0);
        List<Candidato> candidatos = new ArrayList<>();
        for (Servico servico : catalogo) {
            if (servico.getPrestador().getId().equals(prestadorId)) continue;
            Categoria emComum = servico.getCategorias().stream().filter(c -> categoriasDoPrestador.contains(c.getId()))
                    .min(Comparator.comparing(Categoria::getNome)).orElse(null);
            if (emComum == null) continue;
            double popularidade = maiorProcura == 0 ? 0
                    : Math.log1p(procura.getOrDefault(servico.getId(), 0L)) / Math.log1p(maiorProcura);
            double pontuacao = 0.8 * notas.qualidade(servico.getPrestador().getId()) + 0.2 * popularidade;
            candidatos.add(new Candidato(servico, pontuacao, "Também em " + emComum.getNome()));
        }
        return melhores(candidatos, LIMITE_SIMILARES, 1, notas);
    }

    private List<LembreteReagendamentoResponse> lembretes(List<Agendamento> historico, LocalDateTime agora) {
        Map<UUID, List<Agendamento>> concluidos = new LinkedHashMap<>();
        Set<UUID> comHorarioMarcado = new HashSet<>();
        for (Agendamento agendamento : historico) {
            if (agendamento.getStatus() == StatusAgendamento.CONCLUIDO) {
                concluidos.computeIfAbsent(agendamento.getServico().getId(), id -> new ArrayList<>()).add(agendamento);
            } else if (marcadoNoFuturo(agendamento, agora)) {
                comHorarioMarcado.add(agendamento.getServico().getId());
            }
        }

        List<LembreteReagendamentoResponse> lembretes = new ArrayList<>();
        for (List<Agendamento> vezes : concluidos.values()) {
            Servico servico = vezes.get(0).getServico();
            if (vezes.size() < 2 || comHorarioMarcado.contains(servico.getId())
                    || !Boolean.TRUE.equals(servico.getAtivo()) || !Boolean.TRUE.equals(servico.getPrestador().getAtivo())) {
                continue;
            }
            LocalDateTime primeiro = vezes.get(0).getDataHora();
            LocalDateTime ultimo = vezes.get(vezes.size() - 1).getDataHora();
            long intervalo = Math.round((double) ChronoUnit.DAYS.between(primeiro.toLocalDate(), ultimo.toLocalDate()) / (vezes.size() - 1));
            long desdeUltimo = ChronoUnit.DAYS.between(ultimo.toLocalDate(), agora.toLocalDate());
            if (intervalo < INTERVALO_MINIMO_DIAS || desdeUltimo < intervalo * ANTECEDENCIA_LEMBRETE) continue;
            lembretes.add(new LembreteReagendamentoResponse(servico.getId(), servico.getNome(), servico.getPrestador().getId(),
                    servico.getPrestador().getNomeNegocio(), vezes.size(), intervalo, desdeUltimo, ultimo.toLocalDate()));
        }
        return lembretes.stream()
                .sorted(Comparator.comparingDouble((LembreteReagendamentoResponse l) -> (double) l.diasDesdeUltimo() / l.intervaloMedioDias()).reversed())
                .limit(LIMITE_LEMBRETES).toList();
    }

    private static String motivo(double gosto, Categoria favorita, NotaPrestador nota, double popularidade) {
        if (gosto >= 0.5) return "Você costuma agendar " + favorita.getNome();
        if (nota != null && nota.getTotal() >= 3 && nota.getMedia() >= 4.5) {
            return String.format(Locale.of("pt", "BR"), "Muito bem avaliado (%.1f ★)", nota.getMedia());
        }
        if (popularidade >= 0.7) return "Popular na plataforma";
        if (favorita != null && gosto > 0) return "Combina com o que você já agendou";
        return "Bem avaliado pelos clientes";
    }

    private static List<ServicoRecomendadoResponse> melhores(List<Candidato> candidatos, int limite, int porPrestador, Notas notas) {
        Map<UUID, Integer> usados = new HashMap<>();
        List<ServicoRecomendadoResponse> escolhidos = new ArrayList<>();
        candidatos.sort(Comparator.comparingDouble(Candidato::pontuacao).reversed()
                .thenComparing(c -> c.servico().getNome(), String.CASE_INSENSITIVE_ORDER));
        for (Candidato candidato : candidatos) {
            UUID prestadorId = candidato.servico().getPrestador().getId();
            if (usados.getOrDefault(prestadorId, 0) >= porPrestador) continue;
            usados.merge(prestadorId, 1, Integer::sum);
            NotaPrestador nota = notas.de(prestadorId);
            escolhidos.add(ServicoRecomendadoResponse.fromEntity(candidato.servico(),
                    nota == null ? null : Math.round(nota.getMedia() * 10) / 10.0, nota == null ? 0 : nota.getTotal(),
                    candidato.motivo()));
            if (escolhidos.size() == limite) break;
        }
        return escolhidos;
    }

    private static boolean marcadoNoFuturo(Agendamento agendamento, LocalDateTime agora) {
        return agendamento.getDataHora().isAfter(agora) && (agendamento.getStatus() == StatusAgendamento.PENDENTE
                || agendamento.getStatus() == StatusAgendamento.CONFIRMADO);
    }

    private List<Servico> catalogoAtivo() {
        return servicos.findAll((root, query, cb) -> cb.and(cb.isTrue(root.get("ativo")),
                cb.isTrue(root.get("prestador").get("ativo"))), Sort.by("nome"));
    }

    private Map<UUID, Long> procura() {
        return agendamentos.contarPorServico().stream().collect(Collectors.toMap(
                AgendamentoRepository.TotalPorServico::getServicoId, AgendamentoRepository.TotalPorServico::getTotal));
    }

    private Notas notas() {
        List<NotaPrestador> lista = avaliacoes.mediasPorPrestador();
        long total = lista.stream().mapToLong(NotaPrestador::getTotal).sum();
        double soma = lista.stream().mapToDouble(n -> n.getMedia() * n.getTotal()).sum();
        return new Notas(lista.stream().collect(Collectors.toMap(NotaPrestador::getPrestadorId, n -> n)),
                total == 0 ? 3.0 : soma / total);
    }

    private record Notas(Map<UUID, NotaPrestador> porPrestador, double mediaGeral) {

        NotaPrestador de(UUID prestadorId) {
            return porPrestador.get(prestadorId);
        }

        double qualidade(UUID prestadorId) {
            NotaPrestador nota = porPrestador.get(prestadorId);
            double media = nota == null ? mediaGeral
                    : (PESO_MEDIA_GERAL * mediaGeral + nota.getMedia() * nota.getTotal()) / (PESO_MEDIA_GERAL + nota.getTotal());
            return (media - 1) / 4;
        }
    }

    private record Candidato(Servico servico, double pontuacao, String motivo) {
    }
}
