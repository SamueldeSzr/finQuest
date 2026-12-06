package com.finquest.api.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finquest.api.model.Ativo;
import com.finquest.api.repository.AtivoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Busca os preços reais que movem o simulador.
 *  - Ações, FIIs, ETFs e cripto: brapi.dev (precisa de chave grátis na variável de ambiente BRAPI_TOKEN;
 *    sem chave a brapi só libera PETR4, MGLU3, VALE3 e ITUB4).
 *  - Renda fixa: API pública do Banco Central (série 12 = CDI diário, série 11 = Selic diária), sem chave.
 *
 * Quando roda: todo dia às 19h (depois do fechamento da bolsa), ao subir a API se os preços estiverem
 * velhos, e quando alguém chama POST /simulador/precos/atualizar.
 */
@Service
public class CotacaoService {

    private static final Logger log = LoggerFactory.getLogger(CotacaoService.class);
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Value("${brapi.token:}")
    private String brapiToken;

    @Autowired
    private AtivoRepository ativoRepository;

    private final RestClient http = RestClient.create();
    private final ObjectMapper json = new ObjectMapper();

    @Scheduled(cron = "0 0 19 * * *", zone = "America/Sao_Paulo")
    public void atualizacaoDiaria() {
        atualizarTodos();
    }

    @Async
    @EventListener(ApplicationReadyEvent.class)
    public void aoSubir() {
        boolean velho = ativoRepository.findAll().stream().anyMatch(a ->
                a.getAtualizadoEm() == null || a.getAtualizadoEm().isBefore(LocalDateTime.now().minusHours(20)));
        if (velho) atualizarTodos();
    }

    /** Atualiza o catálogo inteiro e devolve um resumo { ok, falhas, erros }. */
    public synchronized Map<String, Object> atualizarTodos() {
        int ok = 0, falhas = 0;
        Map<String, String> erros = new LinkedHashMap<>();
        for (Ativo a : ativoRepository.findAll()) {
            try {
                switch (a.getFonte()) {
                    case "BRAPI" -> atualizarBrapi(a);
                    case "BRAPI_CRIPTO" -> atualizarCripto(a);
                    case "BCB" -> atualizarRendaFixa(a);
                    default -> throw new IllegalStateException("fonte desconhecida " + a.getFonte());
                }
                a.setDisponivel(true);
                a.setUltimoErro(null);
                a.setAtualizadoEm(LocalDateTime.now());
                ok++;
            } catch (Exception e) {
                // Mantém o último preço bom; só fica indisponível se nunca teve preço
                a.setDisponivel(a.getPrecoAtual() != null && a.getPrecoAtual() > 0);
                a.setUltimoErro(e.getMessage());
                erros.put(a.getCodigo(), e.getMessage());
                falhas++;
            }
            ativoRepository.save(a);
        }
        log.info("Cotações atualizadas: {} ok, {} falhas", ok, falhas);
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("ok", ok);
        r.put("falhas", falhas);
        r.put("erros", erros);
        return r;
    }

    private JsonNode getJson(String url) throws Exception {
        String corpo = http.get().uri(url).retrieve().body(String.class);
        return json.readTree(corpo);
    }

    private String token() {
        return brapiToken == null || brapiToken.isBlank() ? "" : "?token=" + brapiToken;
    }

    private void atualizarBrapi(Ativo a) throws Exception {
        JsonNode r;
        try {
            r = getJson("https://brapi.dev/api/quote/" + a.getCodigo() + token());
        } catch (org.springframework.web.client.RestClientResponseException e) {
            throw new IllegalStateException("brapi " + e.getStatusCode().value() + ": " + mensagemBrapi(e.getResponseBodyAsString()));
        }
        JsonNode q = r.path("results").path(0);
        if (!q.has("regularMarketPrice")) throw new IllegalStateException("sem preço na resposta da brapi");
        a.setPrecoAtual(q.get("regularMarketPrice").asDouble());
        a.setVariacaoDia(q.path("regularMarketChangePercent").asDouble(0));
    }

    private void atualizarCripto(Ativo a) throws Exception {
        String url = "https://brapi.dev/api/v2/crypto?coin=" + a.getCodigo() + "&currency=BRL"
                + (token().isEmpty() ? "" : "&token=" + brapiToken);
        JsonNode r;
        try {
            r = getJson(url);
        } catch (org.springframework.web.client.RestClientResponseException e) {
            throw new IllegalStateException("brapi " + e.getStatusCode().value() + ": " + mensagemBrapi(e.getResponseBodyAsString()));
        }
        JsonNode c = r.path("coins").path(0);
        if (!c.has("regularMarketPrice")) throw new IllegalStateException("sem preço na resposta da brapi");
        a.setPrecoAtual(c.get("regularMarketPrice").asDouble());
        a.setVariacaoDia(c.path("regularMarketChangePercent").asDouble(0));
        if (c.hasNonNull("coinImageUrl")) a.setLogoUrl(c.get("coinImageUrl").asText());
    }

    // ── Histórico de preço (gráfico do ativo) ─────────────────────────────
    public static final Set<String> PERIODOS = Set.of("5d", "1mo", "3mo");
    private static final long CACHE_MS = 30 * 60 * 1000;       // 30 min: poupa a cota grátis da brapi
    private final Map<String, Object[]> cacheHistorico = new ConcurrentHashMap<>();

    /**
     * Preço de fechamento dia a dia no período (5d, 1mo ou 3mo).
     * Renda fixa não tem cotação de mercado: o histórico é o índice rendendo pelo CDI/Selic de cada dia útil,
     * ajustado pra terminar no preço atual.
     * Cada ponto: { data: "2026-12-05", preco: 24.0 }.
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> historico(Ativo a, String periodo) {
        String chave = a.getCodigo() + ":" + periodo;
        Object[] guardado = cacheHistorico.get(chave);
        if (guardado != null && (long) guardado[0] > System.currentTimeMillis()) return (List<Map<String, Object>>) guardado[1];
        List<Map<String, Object>> pontos;
        try {
            pontos = switch (a.getFonte()) {
                case "BRAPI" -> historicoBrapi(getJson("https://brapi.dev/api/quote/" + a.getCodigo()
                        + "?range=" + periodo + "&interval=1d" + (token().isEmpty() ? "" : "&token=" + brapiToken))
                        .path("results").path(0));
                case "BRAPI_CRIPTO" -> historicoBrapi(getJson("https://brapi.dev/api/v2/crypto?coin=" + a.getCodigo()
                        + "&currency=BRL&range=" + periodo + "&interval=1d" + (token().isEmpty() ? "" : "&token=" + brapiToken))
                        .path("coins").path(0));
                case "BCB" -> historicoRendaFixa(a, periodo);
                default -> List.of();
            };
        } catch (org.springframework.web.client.RestClientResponseException e) {
            throw new IllegalStateException("Não deu pra buscar o histórico agora (fonte respondeu " + e.getStatusCode().value() + ").");
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Não deu pra buscar o histórico agora.");
        }
        cacheHistorico.put(chave, new Object[]{System.currentTimeMillis() + CACHE_MS, pontos});
        return pontos;
    }

    private List<Map<String, Object>> historicoBrapi(JsonNode r) {
        List<Map<String, Object>> pontos = new ArrayList<>();
        for (JsonNode d : r.path("historicalDataPrice")) {
            if (!d.hasNonNull("close")) continue;
            LocalDate dia = Instant.ofEpochSecond(d.get("date").asLong()).atZone(FUSO).toLocalDate();
            pontos.add(ponto(dia, d.get("close").asDouble()));
        }
        return pontos;
    }

    private List<Map<String, Object>> historicoRendaFixa(Ativo a, String periodo) throws Exception {
        // O BCB só aceita "últimos N" até 20; pra 1 e 3 meses pede por intervalo de datas.
        int diasCorridos = switch (periodo) { case "5d" -> 10; case "3mo" -> 92; default -> 31; };
        LocalDate hoje = LocalDate.now(FUSO);
        JsonNode todas = getJson("https://api.bcb.gov.br/dados/serie/bcdata.sgs." + a.getSerieBcb()
                + "/dados?formato=json&dataInicial=" + hoje.minusDays(diasCorridos).format(BR) + "&dataFinal=" + hoje.format(BR));
        List<JsonNode> taxas = new ArrayList<>();
        todas.forEach(taxas::add);
        if ("5d".equals(periodo) && taxas.size() > 5) taxas = taxas.subList(taxas.size() - 5, taxas.size());
        double pct = a.getPercentualIndice() == null ? 100.0 : a.getPercentualIndice();
        List<LocalDate> datas = new ArrayList<>();
        List<Double> valores = new ArrayList<>();
        double v = 1.0;
        for (JsonNode t : taxas) {
            v *= 1 + Double.parseDouble(t.get("valor").asText()) / 100.0 * pct / 100.0;
            datas.add(LocalDate.parse(t.get("data").asText(), BR));
            valores.add(v);
        }
        double fim = a.getPrecoAtual() == null ? 1.0 : a.getPrecoAtual();
        double escala = valores.isEmpty() ? 1.0 : fim / valores.get(valores.size() - 1);
        List<Map<String, Object>> pontos = new ArrayList<>();
        for (int i = 0; i < datas.size(); i++) pontos.add(ponto(datas.get(i), valores.get(i) * escala));
        return pontos;
    }

    private static Map<String, Object> ponto(LocalDate dia, double preco) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("data", dia.toString());
        p.put("preco", preco);
        return p;
    }

    private String mensagemBrapi(String corpo) {
        try {
            return json.readTree(corpo).path("message").asText(corpo);
        } catch (Exception e) {
            return corpo;
        }
    }

    /** Aplica, dia a dia, as taxas que saíram desde a última atualização. */
    private void atualizarRendaFixa(Ativo a) throws Exception {
        LocalDate hoje = LocalDate.now(FUSO);
        LocalDate desde = a.getDataReferencia() == null ? hoje : a.getDataReferencia().plusDays(1);
        if (a.getPrecoAtual() == null) a.setPrecoAtual(1.0);
        if (a.getDataReferencia() == null) {
            a.setDataReferencia(hoje); // primeiro dia: o índice começa em 1,00 hoje
            return;
        }
        if (desde.isAfter(hoje)) return;

        String url = "https://api.bcb.gov.br/dados/serie/bcdata.sgs." + a.getSerieBcb()
                + "/dados?formato=json&dataInicial=" + desde.format(BR) + "&dataFinal=" + hoje.format(BR);
        JsonNode taxas;
        try {
            taxas = getJson(url);
        } catch (org.springframework.web.client.RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) return; // ainda não saiu taxa nova (fim de semana/feriado)
            throw new IllegalStateException("Banco Central " + e.getStatusCode().value());
        }
        double indice = a.getPrecoAtual();
        double pct = a.getPercentualIndice() == null ? 100.0 : a.getPercentualIndice();
        LocalDate ultima = a.getDataReferencia();
        for (JsonNode t : taxas) {
            LocalDate dia = LocalDate.parse(t.get("data").asText(), BR);
            if (!dia.isAfter(a.getDataReferencia())) continue;
            double taxaDia = Double.parseDouble(t.get("valor").asText()) / 100.0; // 0,050788% -> 0,00050788
            indice *= 1 + taxaDia * pct / 100.0;
            ultima = dia;
        }
        a.setPrecoAtual(indice);
        a.setDataReferencia(ultima);
        a.setVariacaoDia(null);
    }
}
