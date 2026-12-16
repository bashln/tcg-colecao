# Gap analysis e plano de remediação — TCG Coleção

Data: 2026-11-24. Base: `.lgpd/discovery.md`. Status possíveis: `OK (no código)`, `PARCIAL`, `GAP`, `VALIDAÇÃO EXTERNA NECESSÁRIA`.
Onde a exigência é **lei expressa**, está marcado como (lei). Onde é **boa prática de engenharia**, está marcado como (prática).

## Matriz

| Dimensão | Status | Evidência | Pendência |
|---|---|---|---|
| Inventário de dados e cookies/SDKs | OK (no código) | `.lgpd/data-map.md` v1: 12 atividades e inventário de cookies/SDKs | Manter atualizado a cada feature |
| Base legal por atividade (Arts. 7º/11 + Enunciado 1/2023) | PARCIAL (lei) | `.lgpd/legal-basis.md`: 9 atividades em contrato, 1 em legítimo interesse (LIA), 2 em obrigação legal | Publicar Termos de Uso e registrar aceite |
| Encarregado (Res. 18/2024) ou canal ATPP (Res. 2/2022, Art. 11) | OK (lei) | Dispensa documentada; canal privado publicado em `docs/privacy.md` com prazos | Exibir na tela de Privacidade (L13) |
| Canais e endpoints DSAR (SLA ATPP 15/30 dias) | PARCIAL (lei) | Exclusão de conta/cloud implementada; exportação JSON; falta correção de e-mail/senha e prazo público | Completar correção (Art. 18, III) e publicar SLA (L9) |
| Ledger de consentimento | N/A (lei) | Nenhum tratamento com base em consentimento hoje | Reavaliar se surgir consentimento (L7) |
| Criptografia em trânsito, storage e campos críticos | PARCIAL (lei/prática) | TLS em tudo; AES-GCM no Keystore; backup cifrado opcional; web sem criptografia e Room/IndexedDB em claro | Web storage; avaliar SQLCipher/CryptoKit local (L8) |
| Trilha de auditoria íntegra e sem PII | GAP (prática) | Sem audit log de operações administrativas; operações de sync são log funcional, não trilha de accountability | `security/audit-logging.md` (L8) |
| Retenção, bloqueio, backups e propagação | GAP (lei) | `collection_operations` append-only; `sync_conflicts` e `link_plans` nunca purgados | `retention.md` + purge job (L6) |
| Terceiros por papel + DPAs (Art. 39) | PARCIAL (lei) | `.lgpd/vendors/audit-2026-11-24.md`: 2 operadores e 6 controladores independentes; DPA da Supabase existe, o da SimpleLogin precisa confirmação | Firmar SCCs/adendo com Supabase; confirmar DPA da SimpleLogin |
| Transferência internacional (Res. 32/2026 UE ou Res. 19/2024 SCCs) | PARCIAL (lei) | `.lgpd/transfers/international-summary.md`: 6 fluxos internacionais; TCGdex coberto por adequação; Supabase/SimpleLogin pendentes de SCCs | Regularizar contratos e informar na política |
| Runbook e registro de incidentes de 5 anos (Res. 15/2024) | GAP (lei) | Nenhum runbook, contato ou log de incidentes | `incidents/runbook.md` + `log.md` (L10) |
| Política de privacidade (Art. 9º) | PARCIAL (lei) | `docs/privacy.md` existe, não é exibida no produto e diverge em Jornada, tessdata e cookies | `policies/privacy-policy-v2.md` + tela no app (L13) |
| Controles do ECA Digital | PARCIAL (lei) | Triagem feita; app sem interação social, ads ou loot box | Avaliação modulada em `eca-digital.md` (L7) |
| Segurança de sessão web e WebView | GAP (prática) | Token em `sessionStorage` sem CSP; WebView aceita cookie de terceiro sem limpeza | CSP/headers + hardening do WebView (P1/P2) |

## P0 — exposição imediata ou regulatória alta

1. **Canal privado do titular com prazo** (lei — Art. 11, § 1º Res. 2/2022 + Art. 19).
   **Criado e publicado em `docs/privacy.md`**: `bashln.unusable270@aleeas.com` (alias SimpleLogin, Suíça), com prazos de 15/30 dias. Falta exibir o canal na tela de Privacidade do app e web (L13) e documentar o fluxo de recebimento (L9).
   Efeito colateral para o L5: o SimpleLogin passa a ser operador com transferência para a Suíça, que não é coberta pela adequação UE/EEE; exige SCCs.
2. **Runbook de incidente e log de 5 anos** (lei — Art. 48 + Res. 15/2024).
   Ação: `incidents/runbook.md` com contenção, triagem cumulativa do Art. 5º, minutas e prazos de 3 dias úteis (6 para ATPP), e `incidents/log.md`.
3. **Exclusão de conta e dados na nuvem — RESOLVIDO** em 2026-11-24.
   `public.delete_my_account()` aplicada em produção, `SECURITY DEFINER`, anon sem EXECUTE; clientes com confirmação digitada e coleção local preservada. Falta apenas o smoke test manual com conta descartável.

## P1 — fundamentos e contratos

4. `lgpd-data-mapping` (L2) e `lgpd-legal-basis` (L3): **concluídos**; resta publicar Termos de Uso e registrar aceite para sustentar o Art. 7º, V.
5. `lgpd-dpo-encarregado` (L4): documentar a dispensa ATPP e publicar o canal escolhido no P0.
6. `lgpd-retention-erasure` (L6): prazo para `collection_operations`, `sync_conflicts` resolvidos e `link_plans`; rotina de purge e política de backup.
7. Corrigir a política e exibi-la no produto: link no cadastro, no Perfil Android e no rodapé web; atualizar Jornada, tessdata local, cookies do WebView, `device_id`, região, controlador e prazo.
8. Redefinição de senha e troca de e-mail (Art. 18, III) — hoje a correção depende de atendimento manual.
9. Endurecer o WebView da Liga: negar cookie de terceiro, limpar cookie do domínio ao fechar, bloquear navegação fora de `ligapokemon.com.br`, desabilitar acesso a arquivo.
10. `lgpd-vendor-audit` + `lgpd-dpa` + `lgpd-international-transfer` (L5): **concluídos**. Restam ações contratuais: adendo de SCCs brasileiras com a Supabase e confirmação do DPA da SimpleLogin.

## P2 — maturidade e defesa em profundidade

11. `lgpd-audit-logging` (L8): trilha encadeada para operações sensíveis (exclusão, resolução de conflito), com proteção append-only.
12. CSP, `Referrer-Policy`, `X-Content-Type-Options` na hospedagem web; MFA opcional.
13. Criptografia em repouso no local (SQLCipher no Room, ou decisão documentada de aceitar FBE/FSE).
14. `lgpd-eca-digital-minors` (L7): registrar a avaliação modulada, incluindo ausência de loot box, chat, ranking e publicidade; RIPD preventivo apenas se houver escala ou perfilamento.

## Ações fora do repositório (jurídico/organizacional)

- Revisão jurídica da política e dos textos de exclusão (o parágrafo novo já está marcado em `docs/privacy.md`).
- Assinatura de DPA com Supabase e definição da base do Art. 33 para os demais fornecedores.
- Definição do Encarregado (se o enquadramento ATPP mudar) e do prazo operacional de atendimento.
- Verificação da região, dos backups e dos logs de plataforma do Supabase.
- Definição do volume real de titulares para reavaliar o teste de alto risco.

## Observações de calibração

- Não há vazamento de PII em log, rota pública ou SDK de terceiro: o item mais grave da lista de P0 típica não se aplica.
- A ausência de analytics, ads e perfilamento reduz materialmente o risco e deve ser preservada como decisão de produto.
- Nenhum item acima autoriza declarar conformidade plena; a auditoria cobre o repositório, não a operação.
