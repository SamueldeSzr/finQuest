package com.finquest.api.service;

import com.finquest.api.model.Jogador;
import com.finquest.api.model.Licao;
import com.finquest.api.model.Progresso;
import com.finquest.api.model.Questao;
import com.finquest.api.model.RespostaQuiz;
import com.finquest.api.repository.ProgressoRepository;
import com.finquest.api.repository.RespostaQuizRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ProgressoService {

    @Autowired
    private ProgressoRepository progressoRepository;

    @Autowired
    private OfensivaService ofensivaService;

    @Autowired
    private LicaoService licaoService;

    @Autowired
    private JogadorService jogadorService;

    @Autowired
    private CarteiraService carteiraService;

    @Autowired
    private TransacaoService transacaoService;

    @Autowired
    private TrofeuService trofeuService;

    @Autowired
    private QuestaoService questaoService;

    @Autowired
    private TrilhaService trilhaService;

    @Autowired
    private MissaoService missaoService;

    @Autowired
    private RespostaQuizRepository respostaQuizRepository;

    // Registrar ou atualizar progresso de uma lição para um jogador
    public Progresso salvar(Progresso progresso) {
        return progressoRepository.save(progresso);
    }

    // Marcar uma lição como concluída para um jogador
    public Progresso concluirLicao(Long jogadorId, Long licaoId, Integer pontuacao) {
        Optional<Progresso> existente = progressoRepository.findByJogadorIdAndLicaoId(jogadorId, licaoId);
        Progresso progresso;
        if (existente.isPresent()) {
            progresso = existente.get();
        } else {
            progresso = new Progresso();
            progresso.setJogadorId(jogadorId);
            progresso.setLicaoId(licaoId);
        }
        progresso.setConcluida(true);
        progresso.setPontuacao(pontuacao);
        progresso.setDataConclusao(java.time.LocalDateTime.now());
        Progresso salvo = progressoRepository.save(progresso);
        ofensivaService.registrarAtividade(jogadorId); // primeira lição do dia conta pra ofensiva
        return salvo;
    }

    /**
     * Conclusão completa de lição, usada por POST /progresso/concluir:
     * 1. confere que o jogador respondeu todas as questões da lição (por POST /questoes/{id}/conferir)
     *    e acertou na revisão as que tinha errado, e conta os acertos AQUI, a partir dessas respostas
     *    (vale a 1ª resposta; acertar na revisão não vira acerto): o número que o front manda é ignorado;
     * 2. registra o progresso (e a ofensiva, dentro de concluirLicao);
     * 3. na PRIMEIRA conclusão daquela lição, paga o XP e as moedas da lição.
     * Refazer uma lição já concluída não paga de novo (evita farmar moeda).
     * As respostas da lição são apagadas no fim: concluir de novo exige responder tudo de novo.
     */
    public Map<String, Object> concluirComRecompensa(Long jogadorId, Long licaoId) {
        Licao licao = licaoService.buscarPorId(licaoId)
                .orElseThrow(() -> new IllegalArgumentException("Lição não encontrada"));
        if (!trilhaService.licaoLiberada(jogadorId, licao)) {
            throw new IllegalStateException("Trilha bloqueada: conclua todas as lições da trilha anterior.");
        }
        Set<Long> questoesDaLicao = questaoService.listarPorLicao(licaoId).stream()
                .map(Questao::getId).collect(Collectors.toSet());
        List<RespostaQuiz> respostas = respostaQuizRepository.findByJogadorIdAndLicaoId(jogadorId, licaoId).stream()
                .filter(r -> questoesDaLicao.contains(r.getQuestaoId())).toList();
        if (respostas.size() < questoesDaLicao.size()) {
            throw new IllegalStateException("Responda todas as questões da lição antes de concluir.");
        }
        // As erradas voltam no fim da lição: só conclui quem acertou cada uma delas na revisão
        if (respostas.stream().anyMatch(r -> !r.isCorreta() && !r.isCorrigida())) {
            throw new IllegalStateException("Acerte as questões que você errou antes de concluir a lição.");
        }
        int totalQuestoes = questoesDaLicao.size();
        int pontuacao = (int) respostas.stream().filter(RespostaQuiz::isCorreta).count();
        boolean primeiraVez = !isLicaoConcluida(jogadorId, licaoId);

        List<String> trofeusNovos = new ArrayList<>();
        Progresso progresso = concluirLicao(jogadorId, licaoId, pontuacao);

        int xp = 0;
        double moedas = 0;
        if (primeiraVez) {
            xp = licao.getXpRecompensa() != null ? licao.getXpRecompensa() : 0;
            moedas = licao.getMoedaRecompensa() != null ? licao.getMoedaRecompensa() : 0;
            if (xp > 0) jogadorService.darXp(jogadorId, xp);
            if (moedas > 0) {
                Jogador j = jogadorService.buscarPorId(jogadorId).orElseThrow();
                carteiraService.adicionarCredito(j, moedas);
                transacaoService.registrar(j, moedas, "GANHO", "Lição concluída: " + licao.getTitulo());
            }

            long concluidas = listarProgressoPorJogador(jogadorId).stream().filter(Progresso::isConcluida).count();
            if (concluidas >= 1 && trofeuService.conceder(jogadorId, "primeira_licao")) trofeusNovos.add("primeira_licao");
            if (concluidas >= 5 && trofeuService.conceder(jogadorId, "cinco_licoes")) trofeusNovos.add("cinco_licoes");
            if (concluidas >= 10 && trofeuService.conceder(jogadorId, "dez_licoes")) trofeusNovos.add("dez_licoes");
        }

        // Sem erros: pontuação = número de acertos; vale também ao refazer a lição
        boolean semErros = totalQuestoes > 0 && pontuacao >= totalQuestoes;
        if (semErros && trofeuService.conceder(jogadorId, "sem_erros")) {
            trofeusNovos.add("sem_erros");
        }

        // Missões: refazer lição também conta (é treino), e cada missão só paga 1 vez por período
        List<String> missoesCumpridas = new ArrayList<>();
        missoesCumpridas.addAll(missaoService.registrarEvento(jogadorId, "CONCLUIR_LICAO", 1));
        if (pontuacao > 0) {
            missoesCumpridas.addAll(missaoService.registrarEvento(jogadorId, "ACERTAR_QUESTAO", pontuacao));
        }
        if (semErros) {
            missoesCumpridas.addAll(missaoService.registrarEvento(jogadorId, "LICAO_SEM_ERROS", 1));
        }

        // Tentativa encerrada: a próxima conclusão desta lição exige responder tudo de novo
        respostaQuizRepository.deleteAll(respostas);

        Jogador jogador = jogadorService.buscarPorId(jogadorId).orElseThrow();
        Map<String, Object> r = new HashMap<>();
        r.put("progresso", progresso);
        r.put("primeiraVez", primeiraVez);
        r.put("acertos", pontuacao);
        r.put("totalQuestoes", totalQuestoes);
        r.put("xpGanho", xp);
        r.put("moedasGanhas", moedas);
        r.put("xpPlayer", jogador.getXpPlayer());
        r.put("nivelAtual", jogador.getNivelAtual());
        r.put("ofensivaAtual", jogador.getOfensivaAtual());
        r.put("moedas", carteiraService.buscarPorJogador(jogador).getCreditosTotais());
        r.put("trofeusNovos", trofeusNovos);
        r.put("missoesCumpridas", missoesCumpridas); // códigos; os de nível/XP/ofensiva aparecem em /conquistas
        return r;
    }

    // Verificar se uma lição já foi concluída pelo jogador
    public boolean isLicaoConcluida(Long jogadorId, Long licaoId) {
        return progressoRepository.existsByJogadorIdAndLicaoIdAndConcluidaTrue(jogadorId, licaoId);
    }

    // Listar todas as lições concluídas por um jogador (retorna apenas os registros de progresso)
    public List<Progresso> listarProgressoPorJogador(Long jogadorId) {
        return progressoRepository.findByJogadorId(jogadorId);
    }

    // Buscar progresso específico de uma lição
    public Optional<Progresso> buscarPorJogadorELicao(Long jogadorId, Long licaoId) {
        return progressoRepository.findByJogadorIdAndLicaoId(jogadorId, licaoId);
    }

    // Deletar um registro de progresso (caso necessário)
    public void deletar(Long id) {
        progressoRepository.deleteById(id);
    }
}