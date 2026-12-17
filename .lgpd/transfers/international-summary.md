# Transferências internacionais — avaliação por fluxo

Data: 2026-11-24. Base: Arts. 33–36 da LGPD, Res. CD/ANPD nº 19/2024 e Res. CD/ANPD nº 32/2026 (adequação UE/EEE).
Conceito aplicado: hospedar no Brasil não elimina transferência se houver acesso, replicação, CDN ou suporte no exterior.

## Resumo

| Fluxo | Destino | Papel | Mecanismo | Situação |
|---|---|---|---|---|
| Supabase (Auth/Postgres/Edge) | EUA (`us-east-1`) | Operador | SCCs Res. 19/2024 Anexo II + DPA | **Pendente de adendo brasileiro** |
| SimpleLogin / Proton | Suíça | Operador | SCCs Res. 19/2024 + DPA | **Pendente de confirmar DPA** |
| TCGdex | UE | Controlador Independente | Art. 33, I — adequação (Res. 32/2026) | OK |
| TCGplayer CDN | EUA | Controlador Independente | Mecanismo próprio do fornecedor | Informar na política |
| GitHub | EUA | Controlador Independente | Mecanismo próprio do fornecedor | Informar na política |
| Google Play services / ML Kit | EUA | Controlador Independente | Mecanismo próprio do fornecedor | Informar na política |
| Jornada Games | Brasil | Controlador Independente | N/A | OK |
| Liga Pokémon | Brasil | Controlador Independente | N/A | OK |
| Hospedagem da versão web | A definir | A definir | A definir | **Pendente**: hoje só artifact de build |

Contagem: 6 fluxos internacionais, 2 domésticos, 1 pendente de definição.

## Supabase

- **Destinatário**: Supabase Inc. (EUA), projeto `tcg_collection`, região `us-east-1`.
- **Papel**: operador. Trata e-mail, tokens, coleção, `device_id` e log de operações.
- **Art. 33**: fora de adequação. Rota: Art. 33, II, "b" — cláusulas-padrão da Res. 19/2024, Anexo II, adotadas integralmente.
- **Instrumento**: DPA público da Supabase. Verificar cobertura LGPD; se o DPA só trouxer SCCs europeias, firmar adendo com o texto brasileiro.
- **Sub-operadores**: a infraestrutura roda em AWS (EUA). O DPA deve cobrir a transferência posterior e a lista de sub-operadores.
- **Medidas suplementares**: TLS, RLS forçado, criptografia de credencial no cliente, minimização (sem PII em log de aplicação).
- **Transparência**: a política precisa dizer que a sincronização é processada nos EUA.
- **Próxima revisão**: ao renovar o DPA ou mudar de região.

## SimpleLogin / Proton AG

- **Destinatário**: Proton AG, Suíça (CHE-354.686.492).
- **Papel**: operador do alias que recebe os pedidos de titular.
- **Art. 33**: a Suíça não está coberta pela Res. 32/2026 (que alcança UE, instituições da UE e Islândia/Liechtenstein/Noruega). Rota: SCCs da Res. 19/2024.
- **Instrumento**: confirmar o DPA da Proton e se ele alcança a conta gratuita do SimpleLogin. Se não alcançar, o fluxo fica sem instrumento e deve migrar para provedor com DPA público.
- **Dados**: remetente, corpo do pedido e metadados; volume baixo.
- **Alternativa de mitigação**: provedor na UE (adequação) ou no Brasil, eliminando a necessidade de SCCs para esse fluxo.

## TCGdex

- **Destinatário**: Florian Bouillon (pessoa natural), contato `privacy@tcgdex.net`.
- **Papel**: controlador independente; a política declara processamento na UE.
- **Art. 33**: Art. 33, I — adequação da Res. 32/2026. Sem SCCs.
- **Dados**: termo de busca, texto reconhecido, id de carta, IP.
- **Transparência**: citar o fornecedor e a finalidade na política.
- **Risco**: fornecedor pessoa natural, sem DPA possível; o volume e a natureza dos dados são baixos.

## TCGplayer CDN

- **Destinatário**: TCGplayer, Inc. (EUA, grupo eBay).
- **Papel**: controlador independente.
- **Art. 33**: o app apenas solicita imagens públicas; a transferência é inerente ao pedido HTTP. Documentar na política e não tratar como operador.
- **Dados**: IP e URL da imagem; nenhum dado da coleção.
- **Ação**: nenhuma contratual; incluir na lista de destinatários.

## GitHub

- **Destinatário**: GitHub, Inc. (EUA, Microsoft).
- **Papel**: controlador independente na checagem de release e no repositório público.
- **Art. 33**: mecanismo próprio do fornecedor; o controlador informa o destino.
- **Dados**: IP e user agent `tcg-colecao-android`.
- **Ação**: nenhuma contratual; citar na política.

## Google (Play services / ML Kit)

- **Destinatário**: Google LLC (EUA).
- **Papel**: controlador independente da telemetria do Play services; o ML Kit roda on-device e o app não envia a foto a API do Google.
- **Art. 33**: mecanismo próprio do fornecedor; informar o destino na política se houver dependência do Play services.
- **Ação**: manter o OCR local. Trocar para OCR em nuvem exigiria nova avaliação e, provavelmente, DPA de operador.

## Jornada Games

- **Destinatário**: Jornada Marketplace Ltda., CNPJ 68.517.067/0001-31 (Brasil).
- **Papel**: controlador independente da fonte de preço.
- **Art. 33**: N/A.
- **Dados**: id/set/número/nome da carta; IP do pedido à edge function é do Supabase, não da Jornada.

## Liga Pokémon

- **Destinatário**: site brasileiro; CNPJ não verificável (403 para acesso automatizado).
- **Papel**: controlador independente do site aberto no WebView.
- **Art. 33**: N/A.
- **Dados**: IP, user agent, cookies do site.
- **Ação**: hardening do WebView (P1) e transparência na política.

## Hospedagem da versão web

Hoje o workflow produz um artifact estático e não define hospedagem. Se a versão for publicada em GitHub Pages, Netlify, Vercel ou similar, o fornecedor entra no mapa como operador ou controlador, com a região correspondente. **Pendente de decisão.**

## O que falta para fechar o L5c

1. Adendo com as cláusulas-padrão brasileiras no DPA da Supabase.
2. Confirmar (ou substituir) o DPA da SimpleLogin.
3. Publicar a lista de destinatários e países na política (L13).
4. Definir a hospedagem da web, se houver.
