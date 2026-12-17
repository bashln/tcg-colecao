# Governança de Encarregado / Canal de Privacidade

**Regime adotado**: Rota B — ATPP de baixo risco dispensado de Encarregado formal, com canal de comunicação obrigatório (Res. CD/ANPD nº 2/2022, Art. 11, § 1º)
**Data de formalização**: 2026-11-24
**Revisão**: sempre que o enquadramento ATPP ou o teste de alto risco mudar

## 1. Fundamento da dispensa

- O controlador é desenvolvedor individual, sem empresa, e o app não é monetizado no código (GPL-3.0).
- O teste cumulativo de alto risco da Res. 2/2022, Art. 4º, não fecha: ausente critério geral (sem larga escala comprovada nem impacto significativo) e ausente critério específico (sem dado sensível, decisão automatizada, vigilância ou tecnologia emergente). Ver `.lgpd/discovery.md` §8.
- Consequência: dispensa do Encarregado formal (Art. 41) é admissível, **mas o canal do Art. 11, § 1º é obrigatório e não é dispensável**.
- Se o app ganhar escala, perfilamento, publicidade, dados de menores em volume ou qualquer critério específico, a dispensa cai e o Encarregado formal passa a ser exigido (Res. 18/2024).

## 2. Canal público — obrigatório e ainda não publicado

O canal atual (issues públicas do GitHub, citado em `docs/privacy.md`) **não atende**: é público, não permite pedido com identificação, não tem prazo e mistura suporte com exercício de direito.

Requisitos do canal a publicar:

| Requisito | Situação |
|---|---|
| Endereço dedicado e privado para assuntos de privacidade | **CRIADO**: `bashln.unusable270@aleeas.com` (alias SimpleLogin, encaminha para caixa privada) |
| Divulgação em local de destaque e fácil acesso, em português | Parcial: publicado em `docs/privacy.md`; falta a tela no app/web (L13) |
| Registro de recebimento, verificação proporcional de identidade e resposta | Pendente: fluxo no L9 |
| Prazo ATPP: 15 dias para declaração simplificada e 30 dias para completa (Res. 2/2022, Art. 14) | Publicado em `docs/privacy.md` |

O endereço é um alias do SimpleLogin (Proton, Suíça). A mensagem passa pelo provedor antes de chegar à caixa privada, então o SimpleLogin atua como **operador** e a Suíça não está coberta pela decisão de adequação UE/EEE (Res. 32/2026): exige mecanismo do Art. 33, tipicamente SCCs da Res. 19/2024, no L5. O alias precisa permanecer estável e capaz de responder; não troque por endereço descartável de curta duração.

Opções viáveis, em ordem de simplicidade:

1. **Caixa de e-mail dedicada, sem domínio próprio** (recomendado): criar um endereço novo, separado do e-mail pessoal, com nome de exibição "Privacidade TCG Coleção". Não exige domínio nem site. Preferir provedor no Brasil ou na União Europeia para não criar mais uma transferência internacional; evite provedor nos EUA.
2. **E-mail dedicado em domínio próprio** (ex.: `privacidade@<domínio>`), se um domínio for adquirido no futuro. Mais trabalho e custo recorrente, sem ganho para ATPP.
3. **Formulário público** com backend próprio: mais trabalho e mais um fluxo de dados a mapear; só vale se houver volume.

Não é necessária uma URL. O "endereço do canal" pode ser apenas o e-mail, exibido no app e na política com um link `mailto:`. A URL `https://{dominio}/privacidade` do template só se aplica se existir um site; hoje não existe.

O endereço concreto não foi inventado neste artefato. Ele precisa ser criado pelo controlador e então registrado aqui e em `docs/privacy.md`.

## 3. Atribuições do ponto focal (mesmo sem Encarregado formal)

1. Receber e responder pedidos de titulares (acesso, correção, portabilidade, eliminação, oposição).
2. Receber comunicações da ANPD e adotar providências.
3. Manter o ROPA simplificado e o registro de incidentes.
4. Acionar o runbook de incidente quando houver suspeita.

## 4. Divulgação

- Na política de privacidade (L13), seção "Quem responde pelos dados", com o canal e o prazo.
- No app Android: tela de Privacidade/Perfil.
- Na versão web: rodapé do Perfil.
- No repositório: `docs/privacy.md` como fonte versionada.

## 5. Pendências

- [x] Criar o endereço do canal (`bashln.unusable270@aleeas.com`).
- [x] Publicar o prazo de 15/30 dias em `docs/privacy.md`.
- [x] Remover a orientação de abrir issue pública com pedido de titular.
- [ ] Exibir o canal na tela de Privacidade do app e no Perfil web (L13).
- [ ] Registrar o fluxo de recebimento e verificação no L9 (`lgpd-dsar`).
- [ ] Verificar contrato/mecanismo do SimpleLogin (Suíça) no L5.
