# 🧭 FinQuest — Brainstorm de melhorias

Ideias para deixar as lições mais divertidas, dar recompensa ao acerto e consequência ao erro, e preparar o app para uso público (site e Play Store).

---

## 0. Diagnóstico (dez/2026)

- **21 lições, 210 questões**, todas de múltipla escolha (A–D).
- Cada lição tem um texto de **~1.900 caracteres** lido inteiro antes das perguntas.
- **Acertar** paga 100 XP + 25 moedas só na primeira conclusão. **Errar** tira 1 vida (máx. 5, recarga de 1 a cada 30 min, ou 50 moedas).
- ⚠️ **Em 140 das 210 questões (67%) a resposta certa é a alternativa mais longa** — dá pra passar chutando "a maior".

---

## 1. Lições mais divertidas

### Formato
- Quebrar o texto em **cards curtos** (2–3 frases) intercalados com perguntas, em vez de "texto grande → 10 perguntas".

### Novos tipos de questão
`Questao` ganharia um campo `tipo` e um campo `dados` (JSON).

| Tipo | Exemplo |
|---|---|
| **Golpe ou não?** (arrastar) | Mensagens de WhatsApp/SMS/boleto → arrastar para "golpe" ou "seguro" |
| **Ordenar** | Dívidas da mais cara para a mais barata (rotativo, cheque especial, consignado) |
| **Distribuir o salário** | R$ 2.000 → necessidades / desejos / reserva |
| **Calcular** | "Deve R$ 1.000 a 10% a.m. Quanto deve em 2 meses?" (digita o valor) |
| **Ligar termo ↔ definição** | Juros, Selic, CDI, inflação |
| **Verdadeiro/falso rápido** | 10 frases com cronômetro |
| **Completar a frase** | "Reserva de emergência = ___ meses de gastos" |

### Minigames (fechamento de trilha)
- **O Mês do Zé:** história com escolhas (salário, promoção, parente pedindo PIX, carro quebra). Cada escolha muda o saldo; resultado no fim do mês.
- **Sobrevivência:** perguntas sem parar até errar 3, com ranking semanal.
- **Leilão de juros:** duas ofertas de crédito lado a lado, escolher a mais barata antes do tempo acabar.
- **Máquina do tempo:** mexer em quanto guarda e por quanto tempo e ver os juros compostos no gráfico (aproveita o simulador).

---

## 2. Recompensa e consequência

### Ao acertar
- **Combo:** 3 seguidos = 2× XP, 5 seguidos = 3×, com efeito visual e som.
- **Lição perfeita** (sem erros) → bônus de moedas + estrela; 3 estrelas na trilha → medalha.
- **Baú surpresa** no fim da lição (moedas, vida, item de avatar).
- **Refazer lição também paga** (menos que a 1ª vez) — hoje só paga na primeira, o que desestimula revisar.

### Ao errar (o castigo precisa ensinar)
- **Explicação por alternativa errada** — a mudança que mais melhora o aprendizado.
- **A questão errada volta no fim da lição**; só termina quem acertar todas.
- **Consequência na história:** errar questão de golpe → personagem "perde" R$ 500 da carteira virtual.
- **Zerou as vidas:** além de esperar, poder fazer **revisão dos próprios erros** para recuperar vidas.
- **Caderno de erros:** questões erradas voltam dias depois (repetição espaçada).

---

## 3. Conteúdo

- Corrigir o viés da resposta mais longa (script que confere todas as questões).
- Revisão por alguém da área (professor de finanças da FATEC) e fontes (Banco Central, Serasa, Procon).
- Trilhas novas: primeiro emprego e CLT, MEI, Imposto de Renda básico, aposentadoria e INSS, finanças a dois.
- Aviso fixo: **"conteúdo educativo, não é recomendação de investimento"**.

---

## 4. Engajamento e retenção

- **Ligas semanais** com subida e descida (o ranking já existe).
- **Amigos e desafios 1x1** (quem acerta mais em 5 perguntas).
- **Notificações:** "sua ofensiva de 12 dias vai acabar!"
- **Eventos temáticos:** Black Friday (compras por impulso), época do IR, 13º salário.
- **Mentor IA** explicando o erro da última questão com outras palavras.

---

## 5. Publicação (site público e Play Store)

### Caminho
- Transformar o Angular em **PWA** e empacotar com **TWA (Bubblewrap)** ou **Capacitor** — mesmo código para site e app.

### Exigências da Play Store
- Conta de desenvolvedor (taxa única de US$ 25).
- Política de privacidade e LGPD (exclusão de conta já existe).
- Classificação etária.
- Conta pessoal nova: **teste fechado com ~12 testadores por 14 dias** antes de publicar.
- Deixar claro que o app é **educativo** e não oferece serviço financeiro.

### Infraestrutura e segurança
- Render free "dorme" (primeira requisição pode levar ~1 min) e o Postgres free expira → plano pago barato ou outro serviço para usuários reais.
- Limitar uso do Mentor (Gemini) por jogador para não estourar a cota.
- **Conferir:** se a API devolve `respostaCorreta` para o front, a resposta aparece no DevTools. A correção deve ficar só no servidor.
- **Testes:** hoje só existe `ApiApplicationTests`. Cobrir ao menos XP, vidas, moedas e simulador antes de abrir ao público.

### Monetização (opcional)
- Premium: vidas infinitas e trilhas extras.
- Venda para **escolas e empresas** como programa de educação financeira.

---

## 6. Prioridades sugeridas

1. [x] Explicação por alternativa + questão errada volta no fim (dez/2026)
2. [x] Corrigir o viés da resposta mais longa (dez/2026: a certa é a mais longa em 42 de 210, antes 137)
3. [x] Tipos "golpe ou não?", "ordenar" e "calcular" (dez/2026: 3 golpe, 2 ordenar, 6 calcular nas trilhas 1 a 4)
4. [ ] Combo, lição perfeita e baú
5. [ ] PWA → teste fechado na Play Store
