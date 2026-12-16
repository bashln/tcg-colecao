# LIA — A010 Operar, monitorar e proteger o serviço

**Atividade (ref. `data-map.md`)**: A010 — operação, segurança e diagnóstico
**Controlador**: desenvolvedor individual mantenedor do TCG Coleção (ATPP provável)
**Data**: 2026-11-24 | **Versão**: v1 | **Próxima revisão**: quando houver mudança de infraestrutura ou incidente relevante

## 1. Teste de finalidade

- **Interesse concreto**: manter o serviço disponível e seguro, detectar abuso (ex.: tentativa de varredura, uso automatizado), diagnosticar falhas e cumprir dever de segurança do Art. 46.
- **Concreto e atual?** Sim. O serviço está em produção, com autenticação e banco expostos à internet.
- **Lícito e compatível?** Sim. Segurança e continuidade são interesses reconhecidos; não há finalidade publicitária, comercial ou de perfilamento.

## 2. Teste de necessidade

- **Dados estritamente necessários**: IP, headers HTTP, eventos de erro, logs de autenticação e de banco gerados pela plataforma. O app não envia telemetria própria.
- **Alternativa menos intrusiva?** Não há como investigar abuso ou indisponibilidade sem metadados de conexão. Logs de aplicação com PII já estão ausentes por desenho; a edge function só registra a mensagem de erro.
- **Campos descartados**: corpo de requisição, senha, token, conteúdo da coleção e e-mail não são escritos em log de aplicação. `console.log`/`Log` de PII: nenhum.

## 3. Balanceamento e legítima expectativa

| Dimensão | Análise |
|---|---|
| Relação prévia | Usuário do app, com ou sem conta |
| Legítima expectativa | Alta para segurança e disponibilidade; baixa para uso comercial dos dados |
| Impacto potencial | Baixo: metadados de conexão, sem conteúdo da coleção nem credencial |
| Vulnerabilidade | Adolescentes possíveis; sem tratamento dirigido e sem perfilamento |
| Origem | Observado pela infraestrutura |
| Salvaguardas | Minimização, retenção curta a definir no L6, acesso restrito, ausência de SDK de terceiro |

**Conclusão**: os direitos e liberdades do titular não prevalecem sobre o interesse de manter o serviço seguro e disponível, dado o impacto baixo e a ausência de uso secundário. O interesse é legítimo e proporcional.

## 4. Salvaguardas obrigatórias (Art. 10, § 2º)

- [x] Transparência na política (a política atual cita segurança; será reescrita em L13 para detalhar logs)
- [ ] Canal de oposição publicado (depende do L4)
- [x] Minimização: sem PII em log de aplicação
- [ ] Retenção definida e curta (L6)
- [x] Sem perfilamento publicitário de menores
- [ ] Acesso administrativo restrito documentado (depende da configuração do Supabase, validação externa)

## 5. Alto risco e RIPD (Art. 10, § 3º + Res. 2/2022, Art. 4º)

- Critério geral: não há larga escala comprovada nem impacto significativo.
- Critério específico: não há tecnologia emergente, vigilância, decisão automatizada ou dado sensível.
- **Resultado**: não configura alto risco cumulativo. Sem RIPD obrigatório; RIPD preventivo não se justifica hoje.

## 6. Parecer

- [x] **Aprovado** o uso do Art. 7º, IX com as salvaguardas acima, condicionado a: publicar o canal do titular (L4), definir retenção (L6) e documentar o acesso administrativo.

**Revisado por**: pendente de revisão humana/jurídica — este LIA foi elaborado por engenharia e não substitui parecer jurídico.
