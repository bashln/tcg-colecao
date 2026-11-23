# Bases Legais por Atividade de Tratamento

**Última atualização**: 2026-11-24
**Referência**: `.lgpd/data-map.md` v1. Todas as atividades tratam dados comuns; não há dado sensível (Art. 5º, II) nem tratamento com base em consentimento.

## Premissa transversal: contrato de uso

As atividades de produto usam o Art. 7º, V (execução de contrato). Para isso existir, o app precisa de **Termos de Uso** aceitos no primeiro uso — hoje não existem. Sem termo, a base contratual fica frágil e a alternativa seria Art. 7º, IX com LIA para cada atividade. **GAP registrado em `gaps.md`**: publicar Termos de Uso e registrar o aceite. A conta continua opcional; quem não cria conta usa o app inteiro sem tratamento em servidor.

---

## A001 — Criar conta e autenticar

- **Finalidade específica (Art. 6º, I)**: criar a conta opcional, confirmar o e-mail e manter a sessão para sincronizar.
- **Dados**: e-mail, hash de senha, `user_id`, tokens, IP.
- **Sensível?** Não.
- **Menores?** Adolescentes possíveis (acesso provável). Crianças (< 12) sem cadastro dirigido.
- **Base legal**: **Art. 7º, V — execução de contrato** (condicionada aos Termos de Uso).
- **Justificativa**: o e-mail e a credencial são indispensáveis para criar e autenticar a conta que o próprio titular pediu. Não há como entregar o sync sem eles. Consentimento seria impróprio porque a revogação derrubaria o serviço contratado (Art. 8º, § 5º).
- **Melhor interesse (Art. 14 + Enunciado 1/2023)**: a conta não é exigida para usar o app; nenhum dado de menor é coletado por ser menor, não há perfilamento, publicidade ou interação social. A minimização (só e-mail e credencial) e a ausência de features atrativas de risco mantêm o tratamento compatível com o melhor interesse. Se a base fosse consentimento para criança, exigiria responsável (Art. 14, § 1º); não é o caso.
- **Oposição/revogação**: o titular encerra o tratamento saindo da conta ou excluindo-a; o Art. 18, § 2º permite oposição por desconformidade.
- **Revisão**: 2026-11-24.

## A002 — Sincronizar a coleção

- **Finalidade**: manter a mesma coleção entre Android e navegador com a conta ativa.
- **Dados**: `owner`, `device_id`, itens, preço pago, revisões, log de operações, conflitos.
- **Sensível?** Não.
- **Menores?** Adolescentes possíveis.
- **Base legal**: **Art. 7º, V — execução de contrato**.
- **Justificativa**: o sync é o serviço pedido; o identificador do dispositivo é necessário para resolver conflitos e revogar aparelho. Não se usa para perfilamento.
- **Melhor interesse**: mesma análise de A001; o `device_id` é pseudônimo e não identifica o menor fora da conta.
- **Oposição/revogação**: desativar o sync ou excluir a conta; dados locais permanecem.
- **Revisão**: 2026-11-24.

## A003 — Guardar a coleção no aparelho

- **Finalidade**: funcionar offline e sem conta.
- **Dados**: coleção, listas, observações, preço pago, preferências.
- **Sensível?** Não.
- **Menores?** Adolescentes possíveis.
- **Base legal**: **Art. 7º, V — execução de contrato** (procedimentos preliminares e execução do serviço gratuito).
- **Justificativa**: o tratamento ocorre no dispositivo do titular, sob seu controle, sem transmissão ao controlador. A base sustenta a própria prestação do serviço.
- **Melhor interesse**: não há coleta em servidor nem perfilamento; o menor mantém controle total e pode apagar tudo localmente.
- **Oposição/revogação**: desinstalar ou limpar os dados do site.
- **Revisão**: 2026-11-24.

## A004 — Exportar e importar backup

- **Finalidade**: portabilidade e restauração pelo titular.
- **Dados**: coleção e preço pago em arquivo; cifra opcional no Android.
- **Sensível?** Não.
- **Menores?** Não específico.
- **Base legal**: **Art. 7º, V + Art. 18, V — execução de contrato e portabilidade**.
- **Justificativa**: a exportação atende direito do titular e é iniciada por ele; o controlador não recebe o arquivo.
- **Melhor interesse**: N/A (não há tratamento de dados de menor pelo controlador).
- **Oposição/revogação**: o titular decide o destino e a exclusão do arquivo.
- **Revisão**: 2026-11-24.

## A005 — Fotografar a carta e reconhecer o texto

- **Finalidade**: identificar a carta sem enviar a imagem.
- **Dados**: foto (objeto), texto reconhecido.
- **Sensível?** Não. A foto não é dado biométrico.
- **Menores?** Adolescentes possíveis.
- **Base legal**: **Art. 7º, V — execução de contrato**.
- **Justificativa**: o OCR é parte da funcionalidade pedida. A imagem é processada no aparelho e descartada; só o texto segue para o catálogo.
- **Melhor interesse**: processamento local, sem retenção de imagem e sem análise de pessoa, reduz o risco ao mínimo.
- **Oposição/revogação**: o titular pode digitar a busca manualmente.
- **Revisão**: 2026-11-24.

## A006 — Buscar catálogo e preços de referência

- **Finalidade**: localizar a carta e exibir dados públicos de catálogo e preço.
- **Dados**: termo/texto, id de carta, IP, user agent.
- **Sensível?** Não.
- **Menores?** Adolescentes possíveis.
- **Base legal**: **Art. 7º, V — execução de contrato** para o controlador. TCGdex e TCGplayer tratam o pedido como **controladores independentes**, sob as políticas deles.
- **Justificativa**: sem a consulta não há identificação de carta nem preço. O app envia o mínimo (termo/id).
- **Melhor interesse**: nenhum dado de menor além do termo de busca, sem perfilamento.
- **Oposição/revogação**: busca manual é opcional; o app funciona com a coleção local.
- **Revisão**: 2026-11-24.

## A007 — Ler cotação na Liga Pokémon

- **Finalidade**: mostrar a cotação pública em BRL.
- **Dados**: nome/id/número da carta, IP, cookies do site no WebView.
- **Sensível?** Não.
- **Menores?** Adolescentes possíveis.
- **Base legal**: **Art. 7º, V — execução de contrato**; a Liga atua como **controladora independente** no próprio site.
- **Justificativa**: a cotação é funcionalidade pedida e a fonte é pública. O cookie é do site visitado, não do controlador.
- **Melhor interesse**: não há coleta dirigida a menores. O GAP de cookies deve ser fechado por transparência e segurança, não por mudança de base.
- **Oposição/revogação**: o titular pode não abrir a cotação e digitar o preço manualmente.
- **Revisão**: 2026-11-24.

## A008 — Cotação BRL pela Jornada Games

- **Finalidade**: obter cotação em BRL sem expor a chave do fornecedor.
- **Dados**: id/set/número/nome da carta, IP do pedido.
- **Sensível?** Não.
- **Menores?** Não específico.
- **Base legal**: **Art. 7º, V — execução de contrato**; Supabase é **operador** e Jornada é **controladora independente** da fonte.
- **Justificativa**: a função intermediária existe para proteger o segredo do fornecedor; nenhum dado do titular além do IP é repassado.
- **Melhor interesse**: N/A.
- **Oposição/revogação**: a atualização de preços é opcional.
- **Revisão**: 2026-11-24.

## A009 — Verificar e instalar atualização

- **Finalidade**: manter o app atualizado e seguro.
- **Dados**: IP, user agent, ETag.
- **Sensível?** Não.
- **Menores?** Não específico.
- **Base legal**: **Art. 7º, V — execução de contrato** (manutenção e segurança do serviço).
- **Justificativa**: a checagem é anônima e não usa token; o GitHub é **controlador independente**.
- **Melhor interesse**: N/A.
- **Oposição/revogação**: a checagem pode ser ignorada; a instalação é decisão do titular.
- **Revisão**: 2026-11-24.

## A010 — Operar, monitorar e proteger o serviço

- **Finalidade**: disponibilidade, segurança, prevenção a abuso e diagnóstico de falha.
- **Dados**: IP, headers, eventos de erro, logs de autenticação e de banco; logs de CI.
- **Sensível?** Não.
- **Menores?** Adolescentes possíveis em caso de abuso.
- **Base legal**: **Art. 7º, IX — legítimo interesse**, com LIA em [`lia/a010-operacao.md`](lia/a010-operacao.md).
- **Justificativa**: segurança e continuidade do serviço são interesses legítimos concretos; não há alternativa menos intrusiva viável para detectar abuso e indisponibilidade. O app não instrumenta PII.
- **Melhor interesse**: os logs não são usados para perfilamento nem publicidade; retenção deve ser curta.
- **Oposição/revogação**: oposição pelo canal do titular (Art. 18, § 2º), sem interromper o serviço.
- **Revisão**: 2026-11-24.

## A011 — Atender pedidos de titulares (DSAR)

- **Finalidade**: receber, verificar e responder pedidos do Art. 18.
- **Dados**: e-mail/identificador do solicitante, conteúdo do pedido, comprovação.
- **Sensível?** Não previsto.
- **Menores?** Representante legal pode pedir em nome de criança/adolescente.
- **Base legal**: **Art. 7º, II — cumprimento de obrigação legal** (Art. 18 e prazos do Art. 19).
- **Justificativa**: o controlador tem obrigação legal de atender; consentimento seria incoerente.
- **Melhor interesse**: o pedido de responsável por menor é tratado com prioridade e verificação proporcional, sem exigir documentos além do necessário.
- **Oposição/revogação**: N/A (a própria atividade é o exercício de direito).
- **Revisão**: 2026-11-24.

## A012 — Excluir conta e dados na nuvem

- **Finalidade**: atender o Art. 18, VI de forma self-service.
- **Dados**: `auth.uid()` da sessão.
- **Sensível?** Não.
- **Menores?** Qualquer titular com conta.
- **Base legal**: **Art. 7º, II — cumprimento de obrigação legal** (Art. 18, VI e § 3º).
- **Justificativa**: eliminação é obrigação legal; o fluxo não depende de análise discricionária.
- **Melhor interesse**: o responsável pode excluir a conta do menor; a coleção local permanece recuperável.
- **Oposição/revogação**: N/A.
- **Revisão**: 2026-11-24.

---

## Resumo

| Base | Atividades |
|---|---|
| Art. 7º, V — contrato | A001, A002, A003, A004, A005, A006, A007, A008, A009 |
| Art. 7º, IX — legítimo interesse (LIA) | A010 |
| Art. 7º, II — obrigação legal | A011, A012 |
| Consentimento | Nenhuma atividade |
| Dado sensível (Art. 11) | Nenhuma atividade |

## Avaliação de melhor interesse (Art. 14 + Enunciado 1/2023)

O produto não é dirigido a menores, mas tem acesso provável. Não há coleta de idade, perfilamento, publicidade, ranking, chat, loot box ou conteúdo de usuário. A conta é opcional e o app funciona inteiro sem ela. O tratamento de dados de menores se limita ao que qualquer usuário fornece (e-mail e coleção) e é regido por contrato, não por consentimento, o que dispensa o fluxo do Art. 14, § 1º. A avaliação do ECA Digital em L7 deve confirmar que nenhuma funcionalidade nova mude esse quadro.

## Direito de oposição e revogação

Nenhuma atividade depende de consentimento, então não há revogação a registrar. O titular pode se opor a tratamento desconforme (Art. 18, § 2º) pelo canal do L4, e a eliminação está disponível no app para conta e nuvem.
