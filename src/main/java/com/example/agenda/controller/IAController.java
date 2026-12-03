package com.example.agenda.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.agenda.config.JWTUserData;
import com.example.agenda.dto.request.SugestaoServicoRequest;
import com.example.agenda.dto.response.RecomendacoesResponse;
import com.example.agenda.dto.response.ResumoAvaliacoesResponse;
import com.example.agenda.dto.response.ServicoRecomendadoResponse;
import com.example.agenda.dto.response.SugestaoServicoResponse;
import com.example.agenda.service.AnaliseAvaliacaoService;
import com.example.agenda.service.RecomendacaoService;
import com.example.agenda.service.SugestaoServicoService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/ia")
public class IAController {

    private final SugestaoServicoService sugestaoServicoService;
    private final AnaliseAvaliacaoService analiseAvaliacaoService;
    private final RecomendacaoService recomendacaoService;

    public IAController(SugestaoServicoService sugestaoServicoService, AnaliseAvaliacaoService analiseAvaliacaoService,
            RecomendacaoService recomendacaoService) {
        this.sugestaoServicoService = sugestaoServicoService;
        this.analiseAvaliacaoService = analiseAvaliacaoService;
        this.recomendacaoService = recomendacaoService;
    }

    @PostMapping("/servicos/sugestao")
    @PreAuthorize("hasAnyRole('PRESTADOR', 'ADMIN')")
    public SugestaoServicoResponse sugerirServico(@Valid @RequestBody SugestaoServicoRequest request) {
        return sugestaoServicoService.sugerir(request);
    }

    @GetMapping("/prestadores/{prestadorId}/resumo-avaliacoes")
    public ResumoAvaliacoesResponse resumoAvaliacoes(@PathVariable UUID prestadorId) {
        return analiseAvaliacaoService.resumir(prestadorId);
    }

    @GetMapping("/recomendacoes")
    @PreAuthorize("hasRole('CLIENTE')")
    public RecomendacoesResponse recomendacoes(@AuthenticationPrincipal JWTUserData userData) {
        return recomendacaoService.recomendar(userData);
    }

    @GetMapping("/prestadores/{prestadorId}/similares")
    public List<ServicoRecomendadoResponse> similares(@PathVariable UUID prestadorId) {
        return recomendacaoService.similares(prestadorId);
    }
}
