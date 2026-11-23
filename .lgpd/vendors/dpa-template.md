# DPA — checklist de boas práticas (modelo)

> Não é peça jurídica pronta. Serve para revisar o DPA de cada operador e instruir o fornecedor. Revisão jurídica obrigatória antes de assinatura.

Base: Arts. 39, 42, 46 e 48 da LGPD + Res. CD/ANPD nº 15/2024. A LGPD não traz lista legal taxativa de cláusulas; os 12 itens abaixo são checklist consolidado.

1. **Partes e papéis** — controlador identificado (mantenedor do TCG Coleção, ATPP) e operador (razão social completa), com a operação descrita.
2. **Objeto e finalidade** — finalidade específica, categorias de dados e de titulares, duração.
3. **Instruções lícitas** — o operador só trata conforme instruções documentadas; qualquer finalidade nova exige autorização.
4. **Confidencialidade** — equipe e prestadores autorizados vinculados a sigilo.
5. **Segurança (Art. 46)** — criptografia em trânsito e repouso, controle de acesso, registro de acesso, gestão de vulnerabilidade, plano de resposta.
6. **Sub-operadores** — lista, autorização prévia, equivalência contratual e responsabilidade do operador.
7. **DSAR (Art. 18, § 6º)** — cooperação técnica para acesso, correção, portabilidade e eliminação, com prazo compatível com o do controlador (15/30 dias na ATPP).
8. **Incidentes (Art. 48 + Res. 15/2024)** — notificação ao controlador sem demora injustificada, com informação suficiente para os 3 dias úteis (6 na ATPP).
9. **Término** — devolução ou eliminação dos dados, com certificação, ressalvadas obrigações legais de guarda.
10. **Conformidade e auditoria** — relatórios SOC 2/ISO 27001/27701 vigentes ou inspeção acordada.
11. **Responsabilidade e regresso** — alocação compatível com os Arts. 42 a 45, sem excluir a solidariedade legal.
12. **Transferência internacional** — país de destino, sub-operadores, e mecanismo do Art. 33: adequação (Res. 32/2026) ou cláusulas-padrão da Res. 19/2024 Anexo II, adotadas integralmente.

## Notas para o caso TCG Coleção

- **Supabase**: DPA público. Pedir confirmação de cobertura LGPD e, se necessário, adendo com o Anexo II da Res. 19/2024. Região `us-east-1`.
- **SimpleLogin/Proton**: verificar se o DPA da Proton alcança a conta gratuita. Se não, avaliar troca de provedor ou aceitar a ressalva documentada.
- **Controladores independentes** (TCGdex, TCGplayer, GitHub, Google, Jornada, Liga): não assinam DPA de operador; a obrigação é de transparência na política e de base legal para o compartilhamento.
