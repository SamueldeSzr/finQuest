# 🎮 FinQuest — Educação Financeira Gamificada

> App multiplataforma que usa **gamificação** para tornar o aprendizado financeiro acessível e eficiente — de conceitos básicos a avançados.

Projeto acadêmico desenvolvido na **FATEC Cotia** (Tecnologia em DSM) em equipe de 4 pessoas, com artigo científico. Combate o endividamento financeiro brasileiro (+70% das famílias endividadas) por meio de um app que ensina finanças pessoais de forma progressiva e envolvente.

---

## ✨ Funcionalidades

- **Lições interativas** com questões e validação automática de respostas
- **Gamificação completa:** XP, níveis/ligas, vidas, streak diário (ofensiva), conquistas e carteira virtual
- **Trilhas de aprendizado** com progressão desbloqueada por XP
- **Simulador financeiro** por lição
- **Autenticação segura** com Spring Security + JWT
- **Frontend responsivo** em Angular 21 (standalone, signals) — mobile + desktop

---

## 🛠️ Stack

| Camada | Tecnologia |
|--------|------------|
| Backend | Java · Spring Boot · Spring Security (JWT) |
| Banco de dados | PostgreSQL |
| Frontend | Angular 21 (standalone, signals) · Tailwind CSS |
| Testes | Postman |
| Versionamento | Git · GitHub |

---

## 🏗️ Arquitetura

```
Angular 21 → Spring Boot REST API → PostgreSQL
```

**Backend — 3 camadas:** `Controller → Service → Repository → Model`

**Entidades:** `Jogador · Nivel · Licao · Questao · Progresso · Conquista · Carteira · Transacao · Objetivo`

**Segurança:** Spring Security com JWT (filtro na cadeia de autenticação, rotas públicas: `/auth/**` e `/jogadores/cadastrar`)

---

## 🎮 Mecânicas de Gamificação

| Mecânica | Descrição |
|----------|-----------|
| **XP** | Ganho ao acertar questões; acumula e sobe nível |
| **Níveis / Ligas** | Progressão conforme desempenho |
| **Vidas** | Limite de erros por lição |
| **Streak diário** | Sequência de dias ativos |
| **Conquistas** | Medalhas ao atingir marcos |
| **Carteira virtual** | Créditos trocados por dicas e avatares |
| **Objetivos** | Metas pessoais (acumular XP, economizar créditos) |

---

## 📁 Repositórios

| Repo | Descrição |
|------|-----------|
| [`finQuest`](https://github.com/SamueldeSzr/finQuest) | Backend Spring Boot |
| [`FinQuest-Frontend`](https://github.com/SamueldeSzr/FinQuest-Frontend) | Frontend Angular 21 |

---

## 👥 Equipe

Felipe dos Santos Vieira · **Samuel de Souza Ribeiro** · Kaio Melugo Vieira · Felipe Grubisich Cordeiro

**Metodologia:** Kanban · **Testes de backend:** Postman

---

*Projeto acadêmico — FATEC Cotia, Tecnologia em Desenvolvimento de Software Multiplataforma, 2026*
