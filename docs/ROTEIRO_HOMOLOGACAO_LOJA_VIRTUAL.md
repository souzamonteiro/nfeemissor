# Roteiro de homologação da loja virtual

Valide entrega e retirada no ambiente de testes. O checkout oferece Pix direto e, quando configurado, cartão de crédito no Mercado Pago. A equipe confere o Pix manualmente ou vincula um crédito importado por OFX. Nos dois meios, a equipe emite a NF-e após confirmar o pagamento.

## Preparação

- [ ] Confirmar que a vitrine e o painel estão disponíveis no Tomcat local, na porta `8181`, e que o emissor está disponível na porta `3435`.
- [ ] Em **Configurações → Sistema**, alternar **Página inicial da aplicação** entre **Emissor de NF-e** e **Loja virtual**. Em uma sessão sem login, abrir a raiz e conferir o destino selecionado. Na loja, conferir que a equipe entra no dashboard e o cliente volta à vitrine ou ao carrinho em andamento.
- [ ] Confirmar ambiente de homologação (`tpAmb=2`) no módulo web e no emissor. Conferir série, numeração disponível e diretório dos XMLs autorizados.
- [ ] Publicar um produto ativo na vitrine. Para reproduzir os valores deste roteiro, usar um produto de teste de R$ 10,00 e um frete de R$ 8,50.
- [ ] Cadastrar em **Transportadoras** uma transportadora com dados fiscais válidos para o cenário. Criar um serviço ativo com tarifa, prazo e faixa de CEP.
- [ ] Criar duas contas de cliente. Usar um CEP atendido na primeira e um CEP fora de todas as faixas na segunda. Para a primeira homologação, escolher endereços na UF do emitente e conferir o CFOP do produto.
- [ ] Se o roteiro usar um recebimento Pix real para teste, combinar previamente a conta recebedora e o valor. O ambiente de homologação da NF-e é independente do ambiente bancário.

## Cenário A — Entrega por transportadora

1. [ ] Entrar na vitrine com a conta de CEP atendido. Comprar duas unidades do produto, usando o carrinho.
2. [ ] Selecionar o serviço de entrega. Conferir transportadora, serviço, prazo e total antes de criar o pedido. Com os valores de exemplo, os produtos somam R$ 20,00 e o total com frete é R$ 28,50.
3. [ ] Criar o pedido. Conferir o estado **Aguardando Pix**, o QR Code, o Copia e Cola e o valor de R$ 28,50. Para homologar o fluxo atual, a equipe confere o recebimento e seleciona **Confirmar Pix**. Para homologar a conciliação por OFX, seguir o cenário C.
4. [ ] Em **Pedidos da loja**, selecionar **Emitir NF-e**. Confirmar chave, protocolo e autorização da nota (`cStat=100` no protocolo da NF-e).
5. [ ] Em **Minhas compras**, baixar o XML e conferir `transp/modFrete=0`, os dados da transportadora em `transp/transporta`, o produto em `ICMSTot/vProd=20.00` e o frete em `ICMSTot/vFrete=8.50`. Conferir o frete do item e o total da nota (`vNF`) e do pagamento (`vPag`) de R$ 28,50 para a massa de teste proposta. Conferir os totais tributários com os dados fiscais escolhidos.
6. [ ] Acionar **Gerar PDF (DANFE)** e **Baixar DANFE**. Conferir chave, protocolo quando exibido, transportadora e valores. Na segunda conta, confirmar que o pedido fica fora do histórico e que a URL direta do documento não concede acesso.
7. [ ] Registrar o envio com um código de rastreio de teste. Conferir o estado **Enviado** e o código em **Minhas compras**. Registrar a entrega e conferir o estado **Entregue**.

## Cenário B — Retirada por falta de cobertura

1. [ ] Entrar com a conta cujo CEP está fora das faixas. Usar **Comprar agora** e conferir que o checkout oferece somente retirada, sem frete.
2. [ ] Criar o pedido, confirmar o Pix pelo método em teste e emitir a NF-e. Conferir `transp/modFrete=9`, ausência de `transp/transporta`, `ICMSTot/vFrete=0.00` e valor do Pix igual ao total do pedido.
3. [ ] Conferir DANFE e XML. Registrar a retirada e verificar o estado **Retirado** em **Minhas compras**.

## Cenário C — Pix direto conciliado pelo OFX Santander

1. [ ] Criar um pedido Pix de teste e anotar ID e valor. Pagar o QR Code pela conta pagadora combinada para a homologação. Conferir a entrada do crédito na conta Santander recebedora e exportar o OFX pelo aplicativo.
2. [ ] Entrar como membro da equipe e abrir **Conciliação Pix**. Selecionar o OFX e clicar em **Pré-visualizar**. Conferir o final da conta recebedora, a data, o histórico e o valor do crédito. Confirmar que débitos e lançamentos sem o histórico **Pix Recebido** ficam fora da prévia.
3. [ ] Clicar em **Ver pedidos**. Conferir que a lista mostra pedidos Pix pendentes de valor exato criados até a data do crédito. Com dois pedidos do mesmo valor, conferir o ID e os dados do pagamento no banco antes de escolher. O operador é responsável pela correspondência quando o extrato não informa a referência do pedido.
4. [ ] Clicar em **Confirmar vínculo** e conferir o status de pago em **Pedidos da loja** e **Minhas compras**. Reimportar o mesmo arquivo, ou um extrato de período sobreposto, e confirmar que o lançamento não pode quitar outro pedido. Importar um crédito com valor divergente e verificar que o pedido fica pendente.
5. [ ] Selecionar **Emitir NF-e**. Conferir `tPag=17`, o valor em `vPag`, a autorização, o XML e o DANFE. A importação não dispara a emissão.
6. [ ] Repetir com o fluxo manual para um pedido independente. Selecionar **Confirmar Pix** depois de conferir o recebimento e verificar que esse pedido não aparece como candidato no OFX.

## Cenário D — Cartão de crédito no Mercado Pago

### Configuração para homologação

- [ ] Configurar no ambiente do processo do Tomcat `NFE_MP_ACCESS_TOKEN` com o token da aplicação de teste do lojista e `NFE_MP_RETURN_URL` com a URL HTTPS de **Minhas compras**. Reiniciar o Tomcat para carregar as variáveis. A URL de retorno é usada pelo navegador do cliente.
- [ ] Manter `NFE_MP_AMBIENTE` como `TESTE` ou ausente. Nesse modo a aplicação exige IDs de ordens de teste. Reservar `PRODUCAO` para uma instalação já homologada. Manter o emissor fiscal em homologação também.
- [ ] Cadastrar o **CNPJ da credenciadora do cartão** em **Sistema**, como administrador.
- [ ] Usar comprador e cartão de teste do Mercado Pago. Nesta versão, a confirmação é feita por consulta à API. O operador ou o cliente aciona a consulta na aplicação.

Em uma instalação padrão do Tomcat, as variáveis podem ser exportadas em `$CATALINA_BASE/bin/setenv.sh`. O token é o **Access Token** do backend do Checkout Pro, selecionado no ambiente **Teste** do painel do Mercado Pago. O arquivo fica na instalação local do Tomcat.

### Compra e emissão

1. [ ] No checkout, selecionar **Cartão de crédito · Mercado Pago** e criar um pedido com frete. Em **Minhas compras**, clicar em **Pagar no Mercado Pago**. Conferir que o checkout abre no domínio do provedor e mostra o total correto. Reabrir o pagamento do mesmo pedido e verificar que a ordem é reaproveitada.
2. [ ] Testar uma ordem pendente e uma tentativa recusada separada. Voltar à loja e usar **Consultar pagamento**. Verificar que esses pedidos não habilitam emissão. Em outro pedido, aprovar o pagamento com o cartão de teste.
3. [ ] Consultar o pagamento após a volta à loja. A equipe também pode clicar em **Consultar Mercado Pago**. Conferir o ID da ordem, o vínculo com o pedido, o status de captura, a moeda BRL e o valor integral com frete. Repetir a consulta e verificar que o pagamento continua vinculado uma única vez.
4. [ ] Em **Pedidos da loja**, conferir se a consulta registrou automaticamente o código de autorização. Se o provedor não disponibilizar um código associado com segurança ao pedido, registrar o código da transação manualmente. A NF-e usa o CNPJ cadastrado em **Sistema**.
5. [ ] Clicar em **Emitir NF-e**. A aplicação reconfirma a captura antes de reservar a numeração. Conferir a resposta da SEFAZ, chave e protocolo. No XML, validar `tPag=03`, `vPag`, `card/tpIntegra=1`, `card/CNPJ` e `card/cAut`, além da transportadora e do frete. Conferir o DANFE e testar que uma segunda consulta ao pagamento não gera outra NF-e.

## Cenário E — Pix pelo Mercado Pago

- [ ] Selecionar **Pix · Mercado Pago** no checkout e conferir que o pagamento é apresentado no provedor. Consultar a transação na loja e confirmar que somente uma captura integral em BRL pelo Pix libera a emissão.
- [ ] Emitir a nota e verificar `tPag=17`, o total com frete e o DANFE. Este pedido é conferido pela API do Mercado Pago.

## Cenário F — Frete na venda avulsa

- [ ] Em **Vendas → Nova Venda**, adicionar cliente e produto. Em **Entrega e frete**, testar retirada e conferir `modFrete=9` com frete zero.
- [ ] Testar transporte próprio e frete contratado separadamente. Para frete contratado, selecionar uma transportadora ativa e informar o frete cobrado nesta nota. Conferir o total na tela, o `modFrete`, os dados da transportadora quando informados e o valor de frete no XML autorizado.

## Evidências e aceite

| Execução | Pedido | NF-e / protocolo | Confirmação | Evidência | Resultado |
| --- | --- | --- | --- | --- | --- |
| Entrega |  |  | Pix ou cartão | XML, DANFE e rastreio |  |
| Retirada |  |  | Pix ou cartão | XML, DANFE e retirada |  |
| Pix direto manual |  |  | Operador | Recebimento confirmado e nota |  |
| Pix direto conciliado |  |  | OFX Santander | Prévia, vínculo e reimportação |  |
| Cartão de crédito |  |  | Consulta Mercado Pago | Ordem, captura e XML com cartão |  |

Anotar data, responsável, versões dos módulos e divergências. A homologação completa exige autorização fiscal e evidências dos dois meios de pagamento. Usar extratos sintéticos ou anonimizados em artefatos versionados.

[Referência do Checkout Pro com Orders](https://www.mercadopago.com.br/developers/pt/reference/online-payments/checkout-pro-orders/overview) · [Especificação OFX Banking](https://financialdataexchange.org/wp-content/uploads/2025/12/OFX-Banking-Specification-v2.3.pdf) · [Leiaute oficial da NF-e](https://www.nfe.fazenda.gov.br/portal/exibirArquivo.aspx?conteudo=J+I+v4eN00E%3D)
