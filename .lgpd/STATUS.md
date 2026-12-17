# LGPD Privacy Engineering Status

**Projeto**: TCG Coleção (Android + web + Supabase)
**Cenário**: C (Híbrido) — base em produção com features novas entrando
**Enquadramento declarativo**: ATPP provável (Res. CD/ANPD nº 2/2022) — sujeito ao teste de alto risco do Art. 4º, registrado em `discovery.md`
**Início**: 2026-11-24
**Última atualização**: 2026-11-24
**Encarregado / Canal**: ATPP de baixo risco — dispensa documentada em `.lgpd/encarregado.md`; canal publicado em `docs/privacy.md` é **bashln.unusable270@aleeas.com** (alias SimpleLogin). Falta exibir o canal na tela de Privacidade do app.

## Escopo verificado vs. fora do repositório

- **Verificado no código**: schema Postgres (`supabase/migrations`), RPCs `SECURITY DEFINER`, clientes Android (`app/`, `core/`) e web (`web/`), manifesto Android, dependências Gradle/npm, edge function `jornada-prices`, workflow de release, `docs/privacy.md`, ausência de SDKs de analytics/ads/crash.
- **Requer validação externa (jurídico/operações/cloud)**: região e configuração do projeto Supabase (backups, retenção, logs de plataforma), contratos/DPA com fornecedores, base do Art. 33 para transferência internacional, volume real de titulares, texto final da política (revisão jurídica).

## Pipeline atual

- [x] C0/L0 — Setup e enquadramento
- [x] L1 — Legacy retrofit (discovery + gaps) ⏸ checkpoint aberto
- [x] L2 — Data mapping (`.lgpd/data-map.md`)
- [x] L3 — Legal basis + LIA / melhor interesse (`.lgpd/legal-basis.md`, `.lgpd/lia/a010-operacao.md`)
- [x] L4 — Encarregado ou canal ATPP (`.lgpd/encarregado.md`; canal concreto pendente de decisão)
- [x] L5 — Vendor audit + DPA + transferência internacional (`.lgpd/vendors/`, `.lgpd/transfers/`)
- [ ] L6 — Retenção/eliminação + anonimização
- [ ] L7 — ECA Digital + consent ledger (se aplicável)
- [ ] L8 — Criptografia + audit logging
- [ ] L9 — DSAR
- [ ] L10 — Incident response (runbook + log 5 anos)
- [ ] L11 — ROPA ⏸ checkpoint
- [ ] L12 — RIPD (se alto risco ou preventivo) ⏸ checkpoint
- [ ] L13 — Política de privacidade ⏸ checkpoint
- [ ] L14 — STATUS final + remediação residual

## Artefatos gerados

- `.lgpd/STATUS.md` — este arquivo, 2026-11-24
- `.lgpd/discovery.md` — fatos técnicos verificados, 2026-11-24
- `.lgpd/gaps.md` — matriz de gaps e priorização P0/P1/P2, 2026-11-24
- `.lgpd/data-map.md` — 12 atividades e inventário de cookies/SDKs, 2026-11-24
- `.lgpd/legal-basis.md` — base legal por atividade e melhor interesse, 2026-11-24
- `.lgpd/lia/a010-operacao.md` — LIA do legítimo interesse de operação, 2026-11-24
- `.lgpd/encarregado.md` — dispensa ATPP e requisitos do canal obrigatório, 2026-11-24
- `.lgpd/vendors/audit-2026-11-24.md` — papéis, tiers e instrumentos dos 8 fornecedores, 2026-11-24
- `.lgpd/vendors/dpa-template.md` — checklist de DPA para operadores, 2026-11-24
- `.lgpd/transfers/international-summary.md` — 6 fluxos internacionais e mecanismos, 2026-11-24

## Gaps abertos

Ver `.lgpd/gaps.md`. Resumo: 2 P0 abertos (canal privado do titular; runbook de incidente), 7 P1, 4 P2.

## Próximo passo

L6 — `lgpd-retention-erasure` (e `lgpd-anonymization`, provavelmente N/A). Foco: purge de `collection_operations`, `sync_conflicts` resolvidos e `link_plans` expirados, com teste no harness. Ações contratuais do L5 seguem em paralelo: SCCs da Supabase e DPA da SimpleLogin.
