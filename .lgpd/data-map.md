# Mapa de Dados Pessoais — TCG Coleção

**Versão**: v1 | **Status**: Preliminar (base legal pendente do L3) | **Data**: 2026-11-24
**Responsável técnico / Encarregado**: ATPP provável, sem Encarregado formal; canal a definir no L4

Fontes: `.lgpd/discovery.md`, `supabase/migrations/`, `app/src/main/`, `core/src/main/`, `web/src/`, `docs/privacy.md`.
Base legal: consolidada em `.lgpd/legal-basis.md` (L3).

## 1. Atividades de tratamento

### A001 — Criar conta e autenticar

| Campo | Valor |
|---|---|
| Slug | `a001-autenticacao` |
| Finalidade (Art. 6º, I) | Criar a conta opcional, confirmar o e-mail e manter a sessão para sincronizar a coleção |
| Base legal | Art. 7º, V — execução de contrato |
| Categorias de titulares | Usuário que opta por criar conta; pode incluir adolescentes (acesso provável) |
| Dados comuns | E-mail, hash de senha (Supabase Auth), `user_id` (UUID), access/refresh token, data de criação, IP de acesso |
| Dados sensíveis (Art. 5º, II) | Não |
| Origem / Coleta | Formulário de cadastro/login; tokens gravados no Keystore Android e em `sessionStorage` web |
| Sistemas internos | Supabase Auth (`auth.users`, `auth.sessions`, `auth.refresh_tokens`); sessão cifrada Android; `sessionStorage` web |
| Terceiros e papel jurídico | Supabase — **Operador** |
| Transferência internacional | Sim — EUA (`us-east-1`); exige SCCs da Res. 19/2024 + DPA (L5) |
| Retenção | Enquanto a conta existir; exclusão self-service apaga a credencial e cascateia sessões |
| Controles de segurança | TLS; AES-256-GCM com chave no Keystore (Android); confirmação de e-mail; sessão web sem cookie `HttpOnly` |
| Alto risco (Res. 2/2022, Art. 4º)? | Não — sem critério geral; menores sinalizados, mas sem coleta dirigida |
| Owner | mantenedor do projeto |

### A002 — Sincronizar a coleção entre aparelhos

| Campo | Valor |
|---|---|
| Slug | `a002-sincronizacao` |
| Finalidade | Manter a mesma coleção no Android e no navegador quando o usuário ativa o sync |
| Base legal | Art. 7º, V — execução de contrato |
| Categorias de titulares | Usuários com conta e sync ativado; adolescentes possíveis |
| Dados comuns | `owner` (UUID), `device_id`, itens da coleção (carta, variante, condição, quantidade), preço pago e moeda, `addedAt`, revisões, tombstones, log de operações, conflitos |
| Dados sensíveis | Não |
| Origem / Coleta | Fornecidos pelo titular (coleção) e observados (dispositivo, timestamps) |
| Sistemas internos | `collections`, `collection_items`, `collection_operations`, `sync_devices`, `sync_conflicts`, `link_plans` |
| Terceiros e papel jurídico | Supabase — **Operador** |
| Transferência internacional | Sim — EUA (`us-east-1`); SCCs + DPA (L5) |
| Retenção | Enquanto a conta existir; após exclusão, cascade. **Gap**: log de operações e conflitos não têm purge |
| Controles de segurança | RLS forçado, `SELECT` apenas para o cliente, mutação via RPC `SECURITY DEFINER` com `auth.uid()` |
| Alto risco? | Não |
| Owner | mantenedor |

### A003 — Guardar a coleção no aparelho

| Campo | Valor |
|---|---|
| Slug | `a003-colecao-local` |
| Finalidade | Funcionar sem conta e sem internet; manter o acervo no dispositivo |
| Base legal | Art. 7º, V — execução de contrato (ver `legal-basis.md`) |
| Categorias de titulares | Qualquer usuário, inclusive sem conta; adolescentes possíveis |
| Dados comuns | Coleção, listas, observações, preço pago, histórico de preço, preferências de tema e fonte de preço |
| Dados sensíveis | Não |
| Origem / Coleta | Fornecidos pelo titular |
| Sistemas internos | Room/SQLite (Android), IndexedDB (web), SharedPreferences cifradas (sessão e senha de backup) |
| Terceiros | Nenhum |
| Transferência internacional | N/A |
| Retenção | Até desinstalar ou limpar os dados do site; sem cópia do controlador |
| Controles de segurança | `allowBackup=false`; sandbox do app; sem criptografia de banco local (depende de FBE/FSE) |
| Alto risco? | Não |
| Owner | mantenedor |

### A004 — Exportar e importar backup

| Campo | Valor |
|---|---|
| Slug | `a004-backup` |
| Finalidade | Portabilidade e restauração da coleção pelo próprio titular |
| Base legal | Art. 7º, V + Art. 18, V — contrato e portabilidade (ver `legal-basis.md`) |
| Categorias de titulares | Usuários que exportam/importam |
| Dados comuns | Arquivo JSON com a coleção e o preço pago; no Android pode ser cifrado com senha escolhida pelo titular |
| Dados sensíveis | Não |
| Origem / Coleta | Derivado da coleção local |
| Sistemas internos | Sistema de arquivos do aparelho / download do navegador; cópia temporária de importação apagada ao fim |
| Terceiros | Nenhum — o arquivo vai para onde o titular escolher |
| Transferência internacional | N/A |
| Retenção | Sob controle exclusivo do titular |
| Controles de segurança | PBKDF2-HMAC-SHA256 310k + AES-256-GCM quando o titular ativa a senha; limite de 50 MB; validação de schema |
| Alto risco? | Não |
| Owner | mantenedor |

### A005 — Fotografar a carta e reconhecer o texto (OCR)

| Campo | Valor |
|---|---|
| Slug | `a005-ocr` |
| Finalidade | Identificar a carta a partir da foto, sem enviar a imagem |
| Base legal | Art. 7º, V — execução de contrato |
| Categorias de titulares | Usuários que escaneiam; adolescentes possíveis |
| Dados comuns | Foto da carta (contém imagem de um objeto, não do titular), texto reconhecido, nome/número impressos |
| Dados sensíveis | Não (a foto não é dado biométrico; não há detecção de pessoa) |
| Origem / Coleta | Fornecida pelo titular via câmera ou galeria |
| Sistemas internos | ML Kit no Android; Tesseract.js + `tessdata` local na web; arquivo temporário descartado |
| Terceiros e papel jurídico | Google Play Services / ML Kit — **Operador** para download do modelo on-device, sem envio da foto; TCGdex — **Controlador Independente** ao receber o texto |
| Transferência internacional | **VALIDAR** (Google, modelo on-device) |
| Retenção | Foto não é retida; texto em memória durante a busca |
| Controles de segurança | Processamento local; nenhuma foto em rede |
| Alto risco? | Não |
| Owner | mantenedor |

### A006 — Buscar catálogo e preços de referência

| Campo | Valor |
|---|---|
| Slug | `a006-catalogo` |
| Finalidade | Encontrar a carta, obter dados do catálogo e preços de referência |
| Base legal | Art. 7º, V — execução de contrato (ver `legal-basis.md`) |
| Categorias de titulares | Usuários que buscam ou atualizam preços |
| Dados comuns | Texto lido/termo digitado, id de carta, IP e user agent do pedido |
| Dados sensíveis | Não |
| Origem / Coleta | Derivado da ação do titular |
| Sistemas internos | Cache local de cartas e cotações |
| Terceiros e papel jurídico | TCGdex — **Controlador Independente** (API pública); TCGplayer CDN — **Controlador Independente** (imagem) |
| Transferência internacional | **VALIDAR** (TCGdex) e EUA (TCGplayer) |
| Retenção | Cache local até limpeza; no fornecedor, conforme política dele |
| Controles de segurança | HTTPS; cliente envia apenas termo/id |
| Alto risco? | Não |
| Owner | mantenedor |

### A007 — Ler cotação em reais na Liga Pokémon

| Campo | Valor |
|---|---|
| Slug | `a007-liga` |
| Finalidade | Mostrar a cotação pública em BRL para a carta escolhida |
| Base legal | Art. 7º, V — execução de contrato |
| Categorias de titulares | Usuários que pedem a cotação |
| Dados comuns | Nome, id e número da carta; IP; user agent; cookies do site de terceiro no WebView |
| Dados sensíveis | Não |
| Origem / Coleta | Observado pelo site visitado |
| Sistemas internos | WebView do app; cookie jar do WebView |
| Terceiros e papel jurídico | Liga Pokémon — **Controlador Independente** (site de terceiro) |
| Transferência internacional | N/A (Brasil) |
| Retenção | Cookies persistem no WebView até limpeza; **GAP** de transparência |
| Controles de segurança | HTTPS; **GAP**: JavaScript habilitado, cookie de terceiro aceito e navegação não restrita |
| Alto risco? | Não |
| Owner | mantenedor |

### A008 — Cotação BRL pela Jornada Games

| Campo | Valor |
|---|---|
| Slug | `a008-jornada` |
| Finalidade | Obter cotação de mercado em BRL sem expor a chave da Jornada no app |
| Base legal | Art. 7º, V — execução de contrato |
| Categorias de titulares | Usuários que atualizam preços |
| Dados comuns | Id, set, número e nome da carta; IP do pedido à edge function |
| Dados sensíveis | Não |
| Origem / Coleta | Derivado da coleção local |
| Sistemas internos | Edge function `jornada-prices`; cache `jornada_*` |
| Terceiros e papel jurídico | Supabase — **Operador** (hospeda a função); Jornada Games — **Controlador Independente** (fonte de preço) |
| Transferência internacional | Brasil (Jornada, a confirmar) e EUA (`us-east-1`, Supabase); validar no L5 |
| Retenção | Cache de cotação por carta; sem dado do titular |
| Controles de segurança | JWT obrigatório; chave da Jornada só no segredo da função; CORS aberto com JWT |
| Alto risco? | Não |
| Owner | mantenedor |

### A009 — Verificar e instalar atualização

| Campo | Valor |
|---|---|
| Slug | `a009-update` |
| Finalidade | Avisar sobre versão nova e entregar o APK assinado |
| Base legal | Art. 7º, V — contrato (manutenção e segurança) |
| Categorias de titulares | Usuários do app Android |
| Dados comuns | IP, user agent `tcg-colecao-android`, ETag de resposta |
| Dados sensíveis | Não |
| Origem / Coleta | Observado pelo GitHub |
| Sistemas internos | Cache em memória do release |
| Terceiros e papel jurídico | GitHub — **Controlador Independente** |
| Transferência internacional | Sim — EUA. Mecanismo do Art. 33 a definir no L5 |
| Retenção | Cache em memória; no GitHub, conforme política dele |
| Controles de segurança | HTTPS; download validado por hash e certificado fixado |
| Alto risco? | Não |
| Owner | mantenedor |

### A010 — Operar, monitorar e proteger o serviço

| Campo | Valor |
|---|---|
| Slug | `a010-operacao` |
| Finalidade | Disponibilidade, segurança e diagnóstico de falhas |
| Base legal | Art. 7º, IX — legítimo interesse (LIA em `lia/a010-operacao.md`) |
| Categorias de titulares | Usuários, visitantes, titulares que pedem atendimento |
| Dados comuns | IP, headers HTTP, eventos de erro, logs de autenticação e de banco do Supabase; logs de workflow do GitHub |
| Dados sensíveis | Não |
| Origem / Coleta | Observado pela infraestrutura |
| Sistemas internos | Logs do Supabase e do GitHub Actions; sem APM, sem SDK de erro no app |
| Terceiros e papel jurídico | Supabase — **Operador**; GitHub — **Controlador Independente** |
| Transferência internacional | Sim — EUA (`us-east-1`); SCCs + DPA (L5) |
| Retenção | Conforme plataforma; **VALIDAR** (não versionado) |
| Controles de segurança | Sem PII em log de aplicação; acesso restrito ao painel |
| Alto risco? | Não |
| Owner | mantenedor |

### A011 — Atender pedidos de titulares (DSAR)

| Campo | Valor |
|---|---|
| Slug | `a011-dsar` |
| Finalidade | Receber e responder pedidos de acesso, correção, portabilidade e eliminação |
| Base legal | Art. 7º, II — obrigação legal (Art. 18) |
| Categorias de titulares | Qualquer titular que procure o canal |
| Dados comuns | E-mail ou identificador do solicitante, conteúdo do pedido, comprovação de identidade |
| Dados sensíveis | Não previsto; o titular não deve enviar dado sensível |
| Origem / Coleta | Fornecidos pelo titular no canal de atendimento |
| Sistemas internos | Caixa dedicada `bashln.unusable270@aleeas.com` via SimpleLogin |
| Terceiros e papel jurídico | SimpleLogin/Proton (alias de e-mail) — **Operador** |
| Transferência internacional | Sim — Suíça (SimpleLogin/Proton), sem adequação UE/EEE; SCCs Res. 19/2024 |
| Retenção | Até a conclusão do pedido + prazo de defesa; hoje não definido |
| Controles de segurança | Canal privado; verificação proporcional a definir no L9 |
| Alto risco? | Não |
| Owner | mantenedor |

### A012 — Excluir conta e dados na nuvem

| Campo | Valor |
|---|---|
| Slug | `a012-exclusao` |
| Finalidade | Atender o Art. 18, VI de forma self-service, sem intervenção manual |
| Base legal | Art. 7º, II — obrigação legal (Art. 18) |
| Categorias de titulares | Usuários com conta |
| Dados comuns | `auth.uid()` do solicitante; nenhum id enviado pelo cliente |
| Dados sensíveis | Não |
| Origem / Coleta | Derivado da sessão autenticada |
| Sistemas internos | RPC `delete_my_account()`; cascade em `collections` e em `auth.users` |
| Terceiros e papel jurídico | Supabase — **Operador** |
| Transferência internacional | Sim — EUA (`us-east-1`); SCCs + DPA (L5) |
| Retenção | Execução imediata; sem retenção pós-exclusão, salvo logs de plataforma (**VALIDAR**) |
| Controles de segurança | `SECURITY DEFINER`, `auth.uid()` como única fonte de posse, anon sem EXECUTE, confirmação digitada nos dois clientes |
| Alto risco? | Não |
| Owner | mantenedor |

## 2. Inventário de cookies, SDKs e telemetria

| Nome / Identificador | Tipo | Finalidade | Papel do terceiro | Estritamente necessário? | Observação |
|---|---|---|---|---|---|
| `tcg-colecao-auth-session` | `sessionStorage` (web) | Sessão autenticada | Próprio | Sim | Legível por JS; some ao fechar a aba |
| `tcg-colecao-device-id` | `localStorage` (web) | Identificar o dispositivo no sync | Próprio | Sim | Pseudônimo persistente |
| IndexedDB `tcg-colecao` | Armazenamento web | Coleção, binding, conflitos | Próprio | Sim | Sem criptografia |
| SharedPreferences cifradas | Android | Sessão e senha de backup | Próprio | Sim | AES-GCM no Keystore |
| Room / SQLite | Android | Coleção e histórico | Próprio | Sim | Sem criptografia |
| Cookies do WebView `ligapokemon.com.br` | Cookie de terceiro | Sessão/Cloudflare do site | Liga Pokémon (Controlador Independente) | Não | Aceitos globalmente e não limpos — GAP |
| ML Kit Text Recognition | SDK Android | OCR on-device | Google (Operador do runtime) | Sim (funcionalidade) | Sem envio de imagem; modelo pode ser baixado |
| CameraX | SDK Android | Captura | Próprio | Sim | Permissão `CAMERA` |
| Coil | SDK Android | Carregar imagens | Próprio (cliente HTTP) | Sim | Busca imagem em CDN de terceiro |
| Tesseract.js + tessdata local | Biblioteca web | OCR no navegador | Próprio | Sim | Arquivo servido pelo próprio domínio |
| Nenhum pixel, GTM, Segment, Mixpanel, Sentry, Datadog ou Crashlytics | — | — | — | — | Verificado em `package.json` e Gradle |

## 3. Checklist de qualidade

- [x] Tabelas com dados pessoais vinculadas a atividade (A001, A002, A003, A011)
- [x] Cookies, SDKs mobile/web, logs e observabilidade inventariados
- [x] Cada fornecedor com papel explícito
- [x] Menores sinalizados nas atividades de acesso provável
- [x] Teste cumulativo de alto risco aplicado, sem threshold numérico inventado

## 4. Pendências abertas após o L3

1. Publicar Termos de Uso e registrar o aceite: sem isso a base contratual (Art. 7º, V) fica frágil.
2. Confirmar região do Supabase e países de TCGdex/TCGplayer/Google para o L5.
3. Definir retenção de A002, A010 e A011 no L6.
4. Definir o canal do titular no L4.
