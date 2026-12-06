package com.finquest.api.controller;

import com.finquest.api.service.CotacaoService;
import com.finquest.api.service.PerfilInvestidorService;
import com.finquest.api.service.SimuladorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Simulador de investimentos. Toda resposta de carteira e de perfil traz o campo "aviso"
 * (o app não recomenda investimentos); o front deve mostrar esse texto sempre.
 *
 * GET  /simulador/aviso
 * GET  /simulador/ativos?tipo=ACAO|FII|ETF|CRIPTO|RENDA_FIXA
 * POST /simulador/precos/atualizar
 * GET  /simulador/carteira/{jogadorId}
 * POST /simulador/investir   { jogadorId, codigo, moedas }
 * POST /simulador/resgatar   { jogadorId, codigo, moedas }   (sem "moedas" = resgata tudo)
 * GET  /simulador/perfil/questionario
 * POST /simulador/perfil     { jogadorId, respostas: [1..3, 1..3, 1..3, 1..3, 1..3] }
 * GET  /simulador/perfil/{jogadorId}
 * GET  /simulador/historico/{codigo}?periodo=5d|1mo|3mo   (preço dia a dia, pro gráfico do ativo)
 * GET  /simulador/evolucao/{jogadorId}?periodo=5d|1mo|3mo&codigo=   (quanto a carteira valia dia a dia)
 */
@RestController
@RequestMapping("/simulador")
public class SimuladorController {

    @Autowired private SimuladorService simuladorService;
    @Autowired private CotacaoService cotacaoService;
    @Autowired private PerfilInvestidorService perfilService;
    @Autowired private com.finquest.api.repository.AtivoRepository ativoRepository;

    private ResponseEntity<?> responder(Supplier<Object> acao) {
        try {
            return ResponseEntity.ok(acao.get());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("erro", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("erro", e.getMessage()));
        }
    }

    private static Long id(Map<String, Object> corpo) {
        Object v = corpo.get("jogadorId");
        if (v == null) throw new IllegalArgumentException("jogadorId é obrigatório");
        return Long.valueOf(v.toString());
    }

    @GetMapping("/aviso")
    public Map<String, String> aviso() {
        return Map.of("aviso", SimuladorService.AVISO);
    }

    @GetMapping("/historico/{codigo}")
    public ResponseEntity<?> historico(@PathVariable String codigo, @RequestParam(defaultValue = "1mo") String periodo) {
        return responder(() -> {
            if (!CotacaoService.PERIODOS.contains(periodo)) throw new IllegalArgumentException("Período inválido. Use 5d, 1mo ou 3mo.");
            var ativo = ativoRepository.findByCodigo(codigo.toUpperCase())
                    .orElseThrow(() -> new IllegalArgumentException("Ativo não encontrado: " + codigo));
            List<Map<String, Object>> pontos = cotacaoService.historico(ativo, periodo);
            Map<String, Object> r = new java.util.LinkedHashMap<>();
            r.put("codigo", ativo.getCodigo());
            r.put("nome", ativo.getNome());
            r.put("tipo", ativo.getTipo());
            r.put("periodo", periodo);
            r.put("pontos", pontos);
            if (pontos.size() >= 2) {
                double ini = ((Number) pontos.get(0).get("preco")).doubleValue();
                double fim = ((Number) pontos.get(pontos.size() - 1).get("preco")).doubleValue();
                r.put("variacaoPeriodo", ini == 0 ? 0 : (fim / ini - 1) * 100);
            }
            return r;
        });
    }

    @GetMapping("/evolucao/{jogadorId}")
    public ResponseEntity<?> evolucao(@PathVariable Long jogadorId, @RequestParam(defaultValue = "1mo") String periodo,
                                      @RequestParam(required = false) String codigo) {
        return responder(() -> simuladorService.evolucao(jogadorId, periodo, codigo));
    }

    @GetMapping("/ativos")
    public ResponseEntity<?> ativos(@RequestParam(required = false) String tipo) {
        return ResponseEntity.ok(simuladorService.catalogo(tipo));
    }

    @PostMapping("/precos/atualizar")
    public ResponseEntity<?> atualizarPrecos() {
        return ResponseEntity.ok(cotacaoService.atualizarTodos());
    }

    @GetMapping("/carteira/{jogadorId}")
    public ResponseEntity<?> carteira(@PathVariable Long jogadorId) {
        return responder(() -> simuladorService.carteiraDeInvestimentos(jogadorId));
    }

    @PostMapping("/investir")
    public ResponseEntity<?> investir(@RequestBody Map<String, Object> corpo) {
        return responder(() -> {
            Object m = corpo.get("moedas");
            if (m == null) throw new IllegalArgumentException("moedas é obrigatório");
            return simuladorService.investir(id(corpo), (String) corpo.get("codigo"), Double.parseDouble(m.toString()));
        });
    }

    @PostMapping("/resgatar")
    public ResponseEntity<?> resgatar(@RequestBody Map<String, Object> corpo) {
        return responder(() -> {
            Object m = corpo.get("moedas");
            Double moedas = m == null ? null : Double.parseDouble(m.toString());
            return simuladorService.resgatar(id(corpo), (String) corpo.get("codigo"), moedas);
        });
    }

    @GetMapping("/perfil/questionario")
    public Map<String, Object> questionario() {
        return perfilService.questionario();
    }

    @PostMapping("/perfil")
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> responderPerfil(@RequestBody Map<String, Object> corpo) {
        return responder(() -> {
            List<Integer> respostas = ((List<Object>) corpo.getOrDefault("respostas", List.of()))
                    .stream().map(o -> Integer.valueOf(o.toString())).toList();
            return perfilService.responder(id(corpo), respostas);
        });
    }

    @GetMapping("/perfil/{jogadorId}")
    public ResponseEntity<?> perfil(@PathVariable Long jogadorId) {
        return responder(() -> perfilService.perfilDoJogador(jogadorId));
    }
}
