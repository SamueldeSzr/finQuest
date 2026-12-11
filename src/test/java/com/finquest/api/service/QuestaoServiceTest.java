package com.finquest.api.service;

import com.finquest.api.model.Jogador;
import com.finquest.api.model.Questao;
import com.finquest.api.model.RespostaQuiz;
import com.finquest.api.repository.QuestaoRepository;
import com.finquest.api.repository.RespostaQuizRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Conferência da resposta: explicações e a rodada de revisão das questões erradas. */
@ExtendWith(MockitoExtension.class)
class QuestaoServiceTest {

    @Mock QuestaoRepository questaoRepository;
    @Mock RespostaQuizRepository respostaQuizRepository;
    @Mock VidaService vidaService;
    @Mock JogadorService jogadorService;
    @InjectMocks QuestaoService service;

    Questao questao;

    @BeforeEach
    void setUp() {
        questao = new Questao();
        questao.setId(7L);
        questao.setLicaoId(3L);
        questao.setRespostaCorreta("B");
        questao.setExplicacaoA("A está errada porque...");
        questao.setExplicacaoB("Isso: B está certa.");
        when(questaoRepository.findById(7L)).thenReturn(Optional.of(questao));
    }

    @Test
    void acertoDevolveExplicacaoENaoTiraVida() {
        when(respostaQuizRepository.findByJogadorIdAndQuestaoId(1L, 7L)).thenReturn(Optional.empty());
        Map<String, Object> r = service.conferir(7L, 1L, "b", false);
        assertEquals(true, r.get("correta"));
        assertEquals("B", r.get("respostaCorreta"));
        assertEquals("Isso: B está certa.", r.get("explicacao"));
        assertFalse(r.containsKey("vidas"));
        verify(vidaService, never()).perderVida(any());
    }

    @Test
    void erroDevolveExplicacaoDaEscolhidaEDaCerta() {
        when(respostaQuizRepository.findByJogadorIdAndQuestaoId(1L, 7L)).thenReturn(Optional.empty());
        when(vidaService.perderVida(1L)).thenReturn(new Jogador());
        when(vidaService.estado(any())).thenReturn(Map.of("vidas", 4));
        Map<String, Object> r = service.conferir(7L, 1L, "A", false);
        assertEquals(false, r.get("correta"));
        assertEquals("A está errada porque...", r.get("explicacao"));
        assertEquals("Isso: B está certa.", r.get("explicacaoCorreta"));
        RespostaQuiz salva = salva();
        assertFalse(salva.isCorreta());
        assertFalse(salva.isCorrigida());
    }

    @Test
    void acertarNaRevisaoMarcaCorrigidaMasNaoViraAcerto() {
        RespostaQuiz errada = new RespostaQuiz();
        errada.setCorreta(false);
        when(respostaQuizRepository.findByJogadorIdAndQuestaoId(1L, 7L)).thenReturn(Optional.of(errada));
        service.conferir(7L, 1L, "B", true);
        RespostaQuiz salva = salva();
        assertFalse(salva.isCorreta());
        assertTrue(salva.isCorrigida());
    }

    @Test
    void responderDeNovoForaDaRevisaoTrocaAResposta() {
        RespostaQuiz errada = new RespostaQuiz();
        errada.setCorreta(false);
        when(respostaQuizRepository.findByJogadorIdAndQuestaoId(1L, 7L)).thenReturn(Optional.of(errada));
        service.conferir(7L, 1L, "B", false);
        RespostaQuiz salva = salva();
        assertTrue(salva.isCorreta());
        assertFalse(salva.isCorrigida());
    }

    private RespostaQuiz salva() {
        ArgumentCaptor<RespostaQuiz> c = ArgumentCaptor.forClass(RespostaQuiz.class);
        verify(respostaQuizRepository).save(c.capture());
        return c.getValue();
    }
}
