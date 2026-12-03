# Contrato de confiança

Pirâmide invertida, do mais barato ao mais caro:

1. **Codebase** — API e estrutura que impedem o erro. Mudança de API antes de prompt.
2. **Static** — `checks.tsv` abaixo. Lint, tipos, testes, CI. Rodam sempre.
3. **Verify** — `bin/trust-check` compara resultado com `baseline.json`. Regressão falha.
4. **Prose** — este arquivo e AGENTS.md. Só para juízo que não vira check.
5. **Humano** — entra em gate falho, ação destrutiva ou segredo. Nunca no diff comum.

Correção repetida vira linha em `checks.tsv`, não texto novo. Se o erro não pode virar check, este arquivo ganha um exemplo do failure mode.

## Uso

```sh
bin/trust-check                 # compara com baseline
bin/trust-check --baseline      # captura estado limpo; recusa falha
bin/trust-check . --baseline --accept-failing   # registra dívida explicitamente
bin/trust-check --json          # saída para o bot
```

`baseline.json` guarda status e hash da saída de cada check. Só transição pass -> fail fecha o gate. Falha que já existia no baseline é dívida registrada, não regressão.
