package com.finquest.api.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finquest.api.dados.ConteudoTrilhas;
import com.finquest.api.model.Jogador;
import com.finquest.api.model.Questao;
import com.finquest.api.repository.QuestaoRepository;
import com.finquest.api.repository.RespostaQuizRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ClassPathResource;

import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Tipos "golpe ou não?", "ordenar" e "calcular": conferência no back e o conteúdo do trilhas.json. */
@ExtendWith(MockitoExtension.class)
class NovosTiposQuestaoTest {

    @Mock QuestaoRepository questaoRepository;
    @Mock RespostaQuizRepository respostaQuizRepository;
    @Mock VidaService vidaService;
    @Mock JogadorService jogadorService;
    @InjectMocks QuestaoService service;

    private Questao questao(String tipo, String gabarito, String... itens) {
        Questao q = new Questao();
        q.setId(9L);
        q.setLicaoId(3L);
        q.setTipo(tipo);
        q.setRespostaCorreta(gabarito);
        if (itens.length > 0) q.setAlternativaA(itens[0]);
        if (itens.length > 1) q.setAlternativaB(itens[1]);
        if (itens.length > 2) q.setAlternativaC(itens[2]);
        if (itens.length > 3) q.setAlternativaD(itens[3]);
        q.setExplicacaoA("expA");
        q.setExplicacaoB("expB");
        when(questaoRepository.findById(9L)).thenReturn(Optional.of(q));
        lenient().when(respostaQuizRepository.findByJogadorIdAndQuestaoId(1L, 9L)).thenReturn(Optional.empty());
        lenient().when(vidaService.perderVida(1L)).thenReturn(new Jogador());
        lenient().when(vidaService.estado(any())).thenReturn(Map.of("vidas", 4));
        return q;
    }

    @Test
    @SuppressWarnings("unchecked")
    void golpeAcertaTudo() {
        questao(Questao.GOLPE, "GSGS", "m1", "m2", "m3", "m4");
        Map<String, Object> r = service.conferir(9L, 1L, "gsgs", false);
        assertEquals(true, r.get("correta"));
        List<Map<String, Object>> itens = (List<Map<String, Object>>) r.get("itens");
        assertEquals(4, itens.size());
        assertEquals("expA", itens.get(0).get("explicacao"));
        verify(vidaService, never()).perderVida(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void golpeErrarUmaMensagemTiraVidaEMostraQual() {
        questao(Questao.GOLPE, "GSGS", "m1", "m2", "m3", "m4");
        Map<String, Object> r = service.conferir(9L, 1L, "GGGS", false);
        assertEquals(false, r.get("correta"));
        assertTrue(r.containsKey("vidas"));
        List<Map<String, Object>> itens = (List<Map<String, Object>>) r.get("itens");
        assertEquals(true, itens.get(0).get("acertou"));
        assertEquals(false, itens.get(1).get("acertou"));
        assertEquals("S", itens.get(1).get("certa"));
    }

    @Test
    void golpeRespostaIncompletaEhRecusadaSemTirarVida() {
        questao(Questao.GOLPE, "GSGS", "m1", "m2", "m3", "m4");
        assertThrows(IllegalArgumentException.class, () -> service.conferir(9L, 1L, "GS", false));
        verify(vidaService, never()).perderVida(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void ordenar() {
        questao(Questao.ORDENAR, "BDCA", "a", "b", "c", "d");
        assertEquals(true, service.conferir(9L, 1L, "BDCA", false).get("correta"));
        Map<String, Object> r = service.conferir(9L, 1L, "BCDA", false);
        assertEquals(false, r.get("correta"));
        List<Map<String, Object>> itens = (List<Map<String, Object>>) r.get("itens");
        assertEquals("B", itens.get(0).get("letra"));      // vem na ordem certa
        assertEquals(true, itens.get(0).get("acertou"));
        assertEquals(false, itens.get(1).get("acertou"));
        assertEquals(true, itens.get(3).get("acertou"));
        assertThrows(IllegalArgumentException.class, () -> service.conferir(9L, 1L, "BBCA", false));
    }

    @Test
    void calcularAceitaJeitosDeDigitar() {
        Questao q = questao(Questao.CALCULAR, "1210");
        q.setDados("{\"prefixo\":\"R$\",\"tolerancia\":1}");
        for (String r : List.of("1210", "1.210", "1.210,00", "R$ 1210", "1210,5", "1209.5")) {
            assertEquals(true, service.conferir(9L, 1L, r, false).get("correta"), r);
        }
        assertEquals(false, service.conferir(9L, 1L, "1100", false).get("correta"));
        assertEquals("expA", service.conferir(9L, 1L, "1100", false).get("explicacaoCorreta"));
        assertThrows(IllegalArgumentException.class, () -> service.conferir(9L, 1L, "mil", false));
    }

    @Test
    void numero() {
        assertEquals(1210.0, QuestaoService.numero("1.210"));
        assertEquals(12.5, QuestaoService.numero("12.5"));
        assertEquals(1210.5, QuestaoService.numero("1.210,50"));
        assertEquals(30.0, QuestaoService.numero(" r$ 30 "));
        assertNull(QuestaoService.numero("trinta"));
    }

    /** Todas as questões do trilhas.json são válidas (gabarito bate com os itens, itens cabem no banco). */
    @Test
    void conteudoDoArquivoEhValido() throws Exception {
        JsonNode raiz;
        try (InputStream in = new ClassPathResource("conteudo/trilhas.json").getInputStream()) {
            raiz = new ObjectMapper().readTree(in);
        }
        int novos = 0;
        for (JsonNode n : raiz.get("niveis"))
            for (JsonNode l : n.get("licoes"))
                for (JsonNode q : l.get("questoes")) {
                    Questao lida = ConteudoTrilhas.lerQuestao(q); // lança se estiver errada
                    if (!Questao.ESCOLHA.equals(lida.getTipo())) novos++;
                }
        assertTrue(novos > 0);
    }
}
