# Discovery técnico — TCG Coleção

Data: 2026-11-24. Escopo: repositório local, branch `feat/lgpd-delete-account`. Tudo abaixo foi lido no código; o que depende de produção está marcado como **VALIDAÇÃO EXTERNA**.

## 1. Arquitetura e onde vivem dados pessoais

- Android (`app/`, `core/`): coleção local em Room; sessão opcional; OCR local com ML Kit; câmera apenas por permissão `CAMERA` (`app/src/main/AndroidManifest.xml:6`).
- Web (`web/`): coleção em IndexedDB; OCR local com Tesseract e `tessdata` servido do próprio domínio (`web/public/tessdata`, `web/src/scan/recognition.ts:71`).
- Backend opcional: Supabase (Auth + Postgres + edge function `jornada-prices`). Sync só existe com conta.
- Não há servidor próprio, painel administrativo, e-mail marketing, analytics, ads ou crash reporting. Dependências conferidas em `app/build.gradle.kts`, `gradle/libs.versions.toml` e `web/package.json`.

## 2. Inventário de dados pessoais observado

| Dado | Onde | Finalidade | Observação |
|---|---|---|---|
| E-mail | Supabase `auth.users`; sessão cifrada no Android (`app/src/main/kotlin/app/tcg/app/auth/EncryptedSessionStore.kt:36`); `sessionStorage` na web (`web/src/account/auth.ts:278`) | Criar conta, confirmar cadastro, entrar | Único identificador direto do titular |
| Senha | Supabase Auth (hash gerenciado) | Autenticação | App nunca armazena a senha |
| Tokens de sessão (access/refresh) | Sessão cifrada AES-256-GCM no Keystore Android (`SessionCipher.kt:28`); `sessionStorage` web | Manter login | Na web, legível por JS (sem CSP) |
| UUID do titular (`auth.uid()`) | Supabase: `collections.owner`, `sync_conflicts.owner`, `link_plans.owner` | Isolamento e posse | Pseudônimo estável |
| `device_id` (UUID) | Postgres `sync_devices.device_id`; Room `SyncBindingEntity`; `localStorage` web (`web/src/sync/device.ts:1`) | Identificar aparelho no sync | Identificador pseudônimo persistente |
| Coleção: carta, variante, condição, quantidade, preço pago, listas, observações | Room / IndexedDB / tabelas de sync | Funcionalidade principal | Preço pago é dado financeiro do titular |
| Preço pago (valor + moeda) | `collection_items.price_paid_amount/currency` | Histórico de compra | Presente também no log de operações |
| Texto lido da carta | enviado a `api.tcgdex.net` | Buscar carta | Pode conter nome impresso; não é dado do titular |
| Foto da carta | nunca sai do aparelho | OCR local | Confirmado em código |
| IP e metadados HTTP | todos os fornecedores | Conexão | Inerente ao acesso |

Não há dados sensíveis (Art. 11), biometria, geolocalização, contatos, publicidade, perfilamento comportamental nem conteúdo de terceiros.

## 3. Fluxos de saída (terceiros)

Projeto Supabase `tcg_collection` verificado via CLI em `us-east-1` (EUA), sem decisão de adequação aplicável: exige mecanismo do Art. 33, tipicamente SCCs da Res. 19/2024, além de DPA.

| Destino | Dado | Papel provável | Onde |
|---|---|---|---|
| Supabase (Auth/Postgres/Edge) | e-mail, tokens, coleção, `device_id` | Operador | Região verificada: `us-east-1` (EUA) | `supabase/`, `core/src/main/kotlin/app/tcg/core/data/jornada/JornadaPriceSource.kt:28` |
| TCGdex (`api.tcgdex.net`) | texto lido, termo de busca, id de carta | Controlador independente (API pública) | `core/src/main/kotlin/app/tcg/core/data/tcgdex/TcgdexCardSource.kt:155` |
| TCGplayer CDN | pedido de imagem | Controlador independente | `core/src/main/kotlin/app/tcg/core/data/tcgdex/Mappers.kt:46` |
| Liga Pokémon (`ligapokemon.com.br`) | navegação em WebView com JS e cookie | Controlador independente | `app/src/main/kotlin/app/tcg/app/ui/card/LigaPriceFetcher.kt:81` |
| Jornada Games (via edge function Supabase) | ids/nome de carta | Operador/fornecedor de preço | `supabase/functions/jornada-prices/index.ts` |
| GitHub (`api.github.com`, `github.com`) | pedido HTTPS do update in-app | Controlador independente | `app/src/main/kotlin/app/tcg/app/update/GitHubReleaseSource.kt:25` |

`jsDelivr` deixou de ser usado: o idioma do OCR web é local (`web/public/tessdata`). A política ainda afirma o contrário — gap de transparência.

## 4. Autenticação, consentimento e exclusão

- Cadastro: e-mail + senha, confirmação por e-mail. Sem aceite de termos e sem registro de consentimento.
- Base legal não declarada no produto. Para conta/sync a base natural é contrato (Art. 7º, V), não consentimento.
- Exclusão de conta e dados na nuvem: implementada em 2026-11-24 por `public.delete_my_account()` (`supabase/migrations/20261123233000_delete_my_account.sql`), aplicada no projeto hospedado e verificada (`security_definer=true`, anon sem EXECUTE, authenticated com EXECUTE). Clientes Android e web exigem digitar `EXCLUIR` e preservam a coleção local.
- Exportação: JSON no Android e na web; no Android há criptografia opcional por senha (`BackupEncryption.kt:87`), na web o arquivo sai em texto claro.
- Correção de e-mail e redefinição de senha: **não existem** no app.
- Saída da conta não apaga dados locais nem binding, por desenho.

## 5. Segurança verificada

Positivo:
- RLS forçado em todas as tabelas de sync, clientes com apenas `SELECT`, mutação só por RPC `SECURITY DEFINER` com dono derivado de `auth.uid()` (`supabase/migrations/20261011180000_collection_sync_schema.sql:94`).
- Sessão Android com AES-256-GCM em chave não exportável do Keystore; backup com PBKDF2-HMAC-SHA256 310k + AES-GCM.
- `android:allowBackup="false"`; HTTPS em todas as chamadas; credenciais só por env/secret.
- Nenhum log de PII: sem `Log`/`console.log` no código de app; a edge function só registra a mensagem de erro.

Lacunas:
- WebView da Liga Pokémon com JavaScript, cookie de terceiro aceito globalmente e sem limpeza (`LigaPriceFetcher.kt:82`).
- Web sem CSP e com token em `sessionStorage`.
- Room/IndexedDB sem criptografia em repouso (depende de FBE do SO).
- Sem MFA e sem política de senha própria no cliente.

## 6. Retenção e eliminação

- Local: até desinstalar/limpar dados do site. Sem cópia do lado do controlador.
- Nuvem: enquanto a conta existir. Após exclusão, cascade cobre coleção, operações, devices, conflitos e link plans.
- **Gap**: `collection_operations` (payload completo, inclusive preço pago) é append-only, `sync_conflicts` resolvidos e `link_plans` expirados nunca são purgados. Não há job de retenção.
- Backups do Supabase: **VALIDAÇÃO EXTERNA** (retenção e região não são versionadas no repo).

## 7. Governança e canal

- Controlador: desenvolvedor individual, sem empresa. Licença GPL-3.0, sem monetização no código.
- Encarregado: não há. Para ATPP de baixo risco, a dispensa do Art. 41 é admissível desde que exista canal (Res. 2/2022, Art. 11, § 1º).
- Canal atual: issues públicas do GitHub (`docs/privacy.md`). Inadequado para pedido que exija identificação, e sem prazo declarado.
- Política de privacidade: existe em `docs/privacy.md`, não é exibida no app nem na web, e diverge do código em Jornada, tessdata local e cookies do WebView.

## 8. Teste de alto risco (Res. 2/2022, Art. 4º)

Critério geral: não há tratamento em larga escala comprovado (app pequeno, sem métricas de titulares) nem indício de impacto significativo a direitos fundamentais.
Critério específico: não há dado sensível, decisão automatizada, vigilância de zona pública ou tecnologia emergente. Dados de menores podem existir por acesso provável, mas não há coleta dirigida, perfilamento nem publicidade.
Resultado: **não configura alto risco no teste cumulativo** hoje. Reavaliar se houver escala, monetização com perfilamento ou dados de menores em volume. **VALIDAÇÃO EXTERNA** para o volume real.

## 9. ECA Digital — triagem

- Produto não está nas 8 categorias presumidas (não é rede social, jogo, loja, SO, conteúdo adulto, IA generativa nem e-commerce de item proibido). É utilitário de colecionismo com marca infantil.
- Acesso provável pelo teste cumulativo: atratividade (marca Pokémon) e facilidade (gratuito, sem barreira) presentes; risco relevante à privacidade/desenvolvimento é baixo (sem interação entre usuários, chat, anúncios, loot box, ranking ou conteúdo gerado por usuário).
- Conclusão provisória: aplicar o ECA de forma modulada (Art. 39), sem verificação de idade para funcionalidade que não é imprópria a menores. Controles concretos serão definidos em `lgpd-eca-digital-minors` (L7).

## 10. Itens não verificáveis no repositório

- Política de backup/retenção da plataforma Supabase (a região já foi verificada: `us-east-1`, EUA).
- Configuração de confirmação de e-mail, tamanho mínimo de senha e rate limiting do GoTrue.
- Cabeçalhos HTTP da hospedagem da versão web.
- Contratos/DPA e cláusulas de transferência internacional dos fornecedores.
- Volume de titulares e de dados.
