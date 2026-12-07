package com.souzamonteiro.nfe.service;

import com.souzamonteiro.nfe.model.Cliente;
import com.souzamonteiro.nfe.model.Configuracao;
import com.souzamonteiro.nfe.model.Empresa;
import com.souzamonteiro.nfe.model.ItemVenda;
import com.souzamonteiro.nfe.model.Produto;
import com.souzamonteiro.nfe.model.Usuario;
import com.souzamonteiro.nfe.model.ServicoEntrega;
import com.souzamonteiro.nfe.model.Venda;
import com.souzamonteiro.nfe.util.HibernateUtil;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Date;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import javax.persistence.EntityManager;
import javax.persistence.EntityTransaction;
import javax.persistence.LockModeType;
import javax.persistence.TypedQuery;
import org.json.JSONObject;

public class LojaService {
    public static final String CLIENTE = "CLIENTE";

    public static boolean cliente(Usuario usuario) {
        return usuario != null && CLIENTE.equals(usuario.getPerfil());
    }

    public static boolean equipe(Usuario usuario) {
        return usuario != null && ("ADMIN".equals(usuario.getPerfil()) || "USER".equals(usuario.getPerfil()));
    }

    public List<Produto> catalogo(String busca, String categoria) {
        return consultar(em -> em.createQuery(
            "SELECT p FROM Produto p WHERE p.ativo = true AND p.publicadoLoja = true "
                + "AND COALESCE(p.precoLoja, p.vuncom) > 0 AND "
                + "(:busca = '' OR LOCATE(:busca, LOWER(p.xprod)) > 0 OR LOCATE(:busca, LOWER(p.cprod)) > 0) "
                + "AND (:categoria = '' OR p.categoriaLoja = :categoria) ORDER BY p.xprod", Produto.class)
            .setParameter("busca", busca == null ? "" : busca.trim().toLowerCase(Locale.ROOT))
            .setParameter("categoria", categoria == null ? "" : categoria).getResultList());
    }

    public List<String> categorias() {
        return consultar(em -> em.createQuery(
            "SELECT DISTINCT p.categoriaLoja FROM Produto p WHERE p.ativo = true AND p.publicadoLoja = true "
                + "AND p.categoriaLoja IS NOT NULL AND p.categoriaLoja <> '' ORDER BY p.categoriaLoja", String.class)
            .getResultList());
    }

    public Produto produto(Integer id) {
        return consultar(em -> produtoPublicado(em, id));
    }

    private Produto produtoPublicado(EntityManager em, Integer id) {
        Produto p = em.find(Produto.class, id);
        if (p == null || !Boolean.TRUE.equals(p.getAtivo()) || !p.getPublicadoLoja()
                || p.getPrecoVitrine() == null || p.getPrecoVitrine().signum() <= 0) {
            throw new IllegalArgumentException("Um dos produtos saiu da vitrine. Atualize o carrinho.");
        }
        return p;
    }

    public void cadastrar(Cliente cliente, String senha) {
        transacao(em -> {
            Date agora = new Date();
            cliente.setAtivo(true);
            cliente.setDataCriacao(agora);
            em.persist(cliente);

            Usuario usuario = new Usuario();
            usuario.setNome(cliente.getXnome().substring(0, Math.min(cliente.getXnome().length(), 100)));
            // O identificador interno evita o limite de 50 caracteres do login existente.
            usuario.setLogin(java.util.UUID.randomUUID().toString());
            usuario.setEmail(cliente.getEmail());
            usuario.setSenha(SenhaCliente.gerar(senha));
            usuario.setAtivo(true);
            usuario.setPerfil(CLIENTE);
            usuario.setLojaClienteId(cliente.getId());
            usuario.setDataCriacao(agora);
            em.persist(usuario);
            return null;
        });
    }

    public List<ServicoEntrega> opcoesEntrega(Integer clienteId) {
        if (clienteId == null) return Collections.emptyList();
        return transacao(em -> {
            Cliente cliente = em.find(Cliente.class, clienteId);
            return cliente == null ? Collections.emptyList() : opcoesEntrega(em, cliente.getCep());
        });
    }

    public List<ServicoEntrega> opcoesEntregaPorCep(String cep) {
        return transacao(em -> opcoesEntrega(em, cep));
    }

    private List<ServicoEntrega> opcoesEntrega(EntityManager em, String cep) {
        String normalizado = cep == null ? "" : cep.trim().replace("-", "");
        if (!normalizado.matches("[0-9]{8}")) return Collections.emptyList();
        return em.createQuery(
            "SELECT s FROM ServicoEntrega s JOIN FETCH s.transportadora t WHERE s.ativo = true AND t.ativa = true "
                + "AND s.cepInicio <= :cep AND s.cepFim >= :cep ORDER BY s.valor, s.prazoDias, s.id",
            ServicoEntrega.class
        ).setParameter("cep", normalizado).getResultList();
    }

    public Integer finalizar(Integer usuarioId, String referencia, Map<Integer, Integer> carrinho,
                              Integer servicoEntregaId, BigDecimal freteExibido, String meioPagamento) {
        return transacao(em -> {
            Usuario usuario = em.find(Usuario.class, usuarioId, LockModeType.PESSIMISTIC_WRITE);
            if (!cliente(usuario) || !Boolean.TRUE.equals(usuario.getAtivo()) || usuario.getLojaClienteId() == null) {
                throw new SecurityException();
            }
            List<Integer> anteriores = em.createQuery(
                "SELECT v.id FROM Venda v WHERE v.pedidoLoja = :ref AND v.clienteId.id = :cliente", Integer.class)
                .setParameter("ref", referencia).setParameter("cliente", usuario.getLojaClienteId()).getResultList();
            if (!anteriores.isEmpty()) return anteriores.get(0);
            if (carrinho.isEmpty()) throw new IllegalArgumentException("Seu carrinho está vazio.");

            Date agora = new Date();
            Venda venda = new Venda();
            venda.setPedidoLoja(referencia);
            venda.setDataVenda(agora);
            venda.setDataCriacao(agora);
            if (!"PIX".equals(meioPagamento) && !"CARTAO".equals(meioPagamento) && !"PIX_MP".equals(meioPagamento)) {
                throw new IllegalArgumentException("Selecione um meio de pagamento.");
            }
            venda.setMeioPagamentoLoja(meioPagamento);
            if (venda.isMercadoPagoLoja() && !new MercadoPagoLoja().isDisponivel()) {
                throw new IllegalStateException("Mercado Pago indisponível.");
            }
            venda.setStatus(venda.isMercadoPagoLoja() ? "AGUARDANDO_CARTAO" : "AGUARDANDO_PIX");
            Cliente cliente = em.find(Cliente.class, usuario.getLojaClienteId());
            venda.setClienteId(cliente);
            if (servicoEntregaId != null && servicoEntregaId != 0) {
                ServicoEntrega servico = opcoesEntrega(em, cliente.getCep()).stream()
                    .filter(opcao -> servicoEntregaId.equals(opcao.getId())).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Este serviço não atende mais ao seu CEP. Escolha outra opção."));
                if (freteExibido == null || servico.getValor().compareTo(freteExibido) != 0) {
                    throw new IllegalArgumentException("Confira o preço atualizado do frete e confirme novamente.");
                }
                venda.definirEntrega(servico);
            }

            List<ItemVenda> itens = new ArrayList<>();
            BigDecimal total = BigDecimal.ZERO;
            for (Map.Entry<Integer, Integer> linha : carrinho.entrySet()) {
                if (linha.getValue() < 1 || linha.getValue() > 999) {
                    throw new IllegalArgumentException("Informe uma quantidade de 1 a 999.");
                }
                Produto produto = produtoPublicado(em, linha.getKey());
                ItemVenda item = new ItemVenda();
                item.setVendaId(venda);
                item.setProdutoId(produto);
                item.setQuantidade(BigDecimal.valueOf(linha.getValue()));
                item.setValorUnitario(produto.getPrecoVitrine());
                item.setValorTotal(item.getValorUnitario().multiply(item.getQuantidade()).setScale(2, RoundingMode.HALF_UP));
                item.setDataCriacao(agora);
                itens.add(item);
                total = total.add(item.getValorTotal());
            }
            if (total.signum() <= 0) throw new IllegalArgumentException("O pedido deve ter um total positivo.");
            venda.setItemVendaCollection(itens);
            venda.setValorTotal(total.add(venda.getFreteLoja()));
            em.persist(venda);
            if (venda.isMercadoPagoLoja()) return venda.getId();
            Empresa empresa = em.createQuery("SELECT e FROM Empresa e ORDER BY e.id", Empresa.class)
                .setMaxResults(1).getResultList().stream().findFirst().orElse(null);
            Configuracao config = em.createQuery("SELECT c FROM Configuracao c ORDER BY c.id", Configuracao.class)
                .setMaxResults(1).getResultList().stream().findFirst().orElse(null);
            String pix = PixService.gerarPix(venda, empresa, config, "PEDIDO" + venda.getId());
            if (!PixService.isChavePixValida(pix)) {
                throw new IllegalStateException("Pix indisponível. Tente novamente mais tarde.");
            }
            venda.setChavePix(pix);
            return venda.getId();
        });
    }

    public List<Venda> pedidos(Integer clienteId) {
        return consultar(em -> {
            TypedQuery<Venda> query = em.createQuery(
                "SELECT DISTINCT v FROM Venda v JOIN FETCH v.clienteId LEFT JOIN FETCH v.itemVendaCollection i "
                    + "LEFT JOIN FETCH i.produtoId WHERE v.pedidoLoja IS NOT NULL "
                    + (clienteId == null ? "" : "AND v.clienteId.id = :cliente ") + "ORDER BY v.id DESC", Venda.class);
            if (clienteId != null) query.setParameter("cliente", clienteId);
            return query.getResultList();
        });
    }

    public boolean possuiDocumento(Integer clienteId, String chave) {
        if (clienteId == null) return false;
        return consultar(em -> em.createQuery(
            "SELECT COUNT(v) FROM Venda v WHERE v.pedidoLoja IS NOT NULL "
                + "AND v.clienteId.id = :cliente AND v.chaveNfe = :chave AND v.protocoloNfe IS NOT NULL", Long.class)
            .setParameter("cliente", clienteId).setParameter("chave", chave).getSingleResult() > 0);
    }

    public void confirmarPix(Integer id, Integer operadorId) {
        transacao(em -> {
            Venda pedido = bloquearPedido(em, id, operadorId);
            if (pedido.getPixConfirmadoEm() == null && "AGUARDANDO_PIX".equals(pedido.getStatus())) {
                pedido.setPixConfirmadoEm(new Date());
                pedido.setStatus("PIX_CONFIRMADO");
            }
            return null;
        });
    }

    public List<Venda> candidatosPix(ExtratoOfx.Credito credito, Integer operadorId) {
        return transacao(em -> {
            exigirEquipe(em, operadorId);
            if (creditoJaUsado(em, credito)) return Collections.emptyList();
            return em.createQuery("SELECT v FROM Venda v JOIN FETCH v.clienteId WHERE v.pedidoLoja IS NOT NULL "
                    + "AND v.status = 'AGUARDANDO_PIX' AND v.valorTotal = :valor AND v.dataCriacao < :limite ORDER BY v.id DESC",
                    Venda.class)
                .setParameter("valor", credito.getValor()).setParameter("limite", limiteCredito(credito)).getResultList();
        });
    }

    public void conciliarPix(Integer id, Integer operadorId, ExtratoOfx.Credito credito) {
        transacao(em -> {
            Venda pedido = bloquearPedido(em, id, operadorId);
            if (creditoJaUsado(em, credito)) throw new IllegalArgumentException("Este lançamento já foi conciliado.");
            if (!"AGUARDANDO_PIX".equals(pedido.getStatus()) || pedido.getPixConfirmadoEm() != null
                    || pedido.getValorTotal().compareTo(credito.getValor()) != 0
                    || !pedido.getDataCriacao().before(limiteCredito(credito))) {
                throw new IllegalArgumentException("O crédito diverge do pedido ou o pedido já foi pago.");
            }
            pedido.setPixExtratoId(credito.getId());
            pedido.setPixConfirmadoEm(new Date());
            pedido.setStatus("PIX_CONFIRMADO");
            return null;
        });
    }

    private static boolean creditoJaUsado(EntityManager em, ExtratoOfx.Credito credito) {
        return em.createQuery("SELECT COUNT(v) FROM Venda v WHERE v.pixExtratoId = :id", Long.class)
            .setParameter("id", credito.getId()).getSingleResult() > 0;
    }

    private static Date limiteCredito(ExtratoOfx.Credito credito) {
        return Date.from(credito.getData().plusDays(1).atStartOfDay(java.time.ZoneId.of("America/Bahia")).toInstant());
    }

    public String abrirCheckout(Integer id, Integer usuarioId) {
        Venda pedido = transacao(em -> verificarPedidoMercadoPago(em, id, usuarioId));
        if (!"AGUARDANDO_CARTAO".equals(pedido.getStatus())) throw new IllegalStateException("O pedido não está aguardando pagamento.");
        if (pedido.getMpCheckout() != null) return pedido.getMpCheckout();
        JSONObject ordem = new MercadoPagoLoja().criar(pedido);
        return transacao(em -> {
            Venda atual = verificarPedidoMercadoPago(em, id, usuarioId);
            if (atual.getMpOrdem() == null) {
                atual.setMpOrdem(ordem.getString("id"));
                atual.setMpCheckout(ordem.getString("checkout_url"));
            } else if (!atual.getMpOrdem().equals(ordem.getString("id"))) {
                throw new IllegalStateException("O Mercado Pago retornou ordens diferentes para o mesmo pedido.");
            }
            return atual.getMpCheckout();
        });
    }

    public boolean consultarMercadoPago(Integer id, Integer usuarioId) {
        Venda pedido = transacao(em -> verificarPedidoMercadoPago(em, id, usuarioId));
        if (pedido.getMpOrdem() == null) throw new IllegalStateException("Abra o checkout para iniciar o pagamento.");
        MercadoPagoLoja mp = new MercadoPagoLoja();
        JSONObject ordem = mp.consultar(pedido);
        JSONObject pago = mp.pagamentoCapturado(ordem, pedido.getValorTotal(), pedido.isPixMercadoPagoLoja());
        String autorizacao = pago != null && pedido.isCartaoLoja() && pedido.getCartaoAutorizacao() == null
            ? mp.consultarAutorizacao(pedido, pago) : null;
        transacao(em -> {
            Venda atual = verificarPedidoMercadoPago(em, id, usuarioId);
            if ("EMITIDA".equals(atual.getStatus()) || "REVISAO_FISCAL".equals(atual.getStatus())
                    || "CANCELADA".equals(atual.getStatus())) return null;
            if (pago != null) {
                String identificador = pago.getString("id");
                if (atual.getMpPagamento() != null && !identificador.equals(atual.getMpPagamento())) {
                    throw new IllegalStateException("O pagamento difere da captura registrada.");
                }
                atual.setMpPagamento(identificador);
                if (autorizacao != null && atual.getCartaoAutorizacao() == null) atual.setCartaoAutorizacao(autorizacao);
                if (atual.getMpPagoEm() == null) atual.setMpPagoEm(new Date());
                atual.setStatus("CARTAO_CONFIRMADO");
            } else {
                String estado = ordem.optString("status");
                if (atual.getMpPagoEm() != null) {
                    if ("refunded".equals(estado) || "charged_back".equals(estado)
                            || "partially_refunded".equals(ordem.optString("status_detail"))) {
                        atual.setStatus("CARTAO_REVISAO");
                    }
                } else if ("failed".equals(estado)) {
                    atual.setStatus("CARTAO_RECUSADO");
                } else if ("canceled".equals(estado)) {
                    atual.setStatus("CARTAO_CANCELADO");
                }
            }
            return null;
        });
        return pago != null;
    }

    public void salvarAutorizacaoCartao(Integer id, Integer operadorId, String autorizacao) {
        String codigo = MercadoPagoLoja.codigoValido(autorizacao);
        if (codigo == null) throw new IllegalArgumentException("Informe o código de autorização da transação.");
        transacao(em -> {
            Venda atual = bloquearPedido(em, id, operadorId);
            if (!atual.isCartaoLoja() || !"CARTAO_CONFIRMADO".equals(atual.getStatus())) {
                throw new IllegalStateException("O cartão precisa estar confirmado.");
            }
            if (atual.getCartaoAutorizacao() == null) atual.setCartaoAutorizacao(codigo);
            return null;
        });
    }

    private Venda verificarPedidoMercadoPago(EntityManager em, Integer id, Integer usuarioId) {
        Usuario usuario = em.find(Usuario.class, usuarioId);
        Venda venda = em.find(Venda.class, id, LockModeType.PESSIMISTIC_WRITE);
        boolean dono = venda != null && cliente(usuario)
            && venda.getClienteId().getId().equals(usuario.getLojaClienteId());
        if (usuario == null || !Boolean.TRUE.equals(usuario.getAtivo()) || (!dono && !equipe(usuario))
                || venda == null || !venda.isMercadoPagoLoja()) throw new SecurityException();
        return venda;
    }

    public Venda reservarEmissao(Integer id, Integer operadorId) {
        boolean mercadoPago = transacao(em -> bloquearPedido(em, id, operadorId).isMercadoPagoLoja());
        if (mercadoPago && !consultarMercadoPago(id, operadorId)) {
            throw new IllegalStateException("O Mercado Pago precisa confirmar o pagamento antes da emissão.");
        }
        return transacao(em -> {
            Venda pedido = bloquearPedido(em, id, operadorId);
            if (!"PIX_CONFIRMADO".equals(pedido.getStatus()) && !"CARTAO_CONFIRMADO".equals(pedido.getStatus())) {
                throw new IllegalStateException("O pedido precisa de pagamento confirmado e emissão pendente.");
            }
            Configuracao config = em.createQuery("SELECT c FROM Configuracao c ORDER BY c.id", Configuracao.class)
                .setMaxResults(1).setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultStream().findFirst()
                .orElseThrow(() -> new IllegalStateException("Configure a numeração fiscal."));
            if (config.getNumeroNfe() == null || config.getSerieNfe() == null) {
                throw new IllegalStateException("Configure a numeração fiscal.");
            }
            if (pedido.isCartaoLoja()) {
                if (pedido.getCartaoAutorizacao() == null) {
                    throw new IllegalStateException("Informe o código de autorização do cartão antes de emitir.");
                }
                if (pedido.getCartaoCredenciadora() == null) {
                    String cnpj = config.getCnpjCredenciadoraCartao();
                    if (cnpj == null || !cnpj.matches("[0-9]{14}")) {
                        throw new IllegalStateException("Cadastre o CNPJ da credenciadora do cartão nas configurações gerais.");
                    }
                    pedido.setCartaoCredenciadora(cnpj);
                }
            }
            if (pedido.getNumeroNfe() == null) {
                pedido.setNumeroNfe(config.getNumeroNfe());
                config.setNumeroNfe(config.getNumeroNfe() + 1);
                pedido.setDataVenda(new Date());
            }
            pedido.setStatus("REVISAO_FISCAL");
            // Inicializa as relações usadas pelo emissor após o fechamento da transação.
            pedido.getClienteId().getXnome();
            for (ItemVenda item : pedido.getItemVendaCollection()) item.getProdutoId().getXprod();
            return pedido;
        });
    }

    public void liberarEmissaoNaoEnviada(Integer id, Integer operadorId) {
        transacao(em -> {
            Venda pedido = bloquearPedido(em, id, operadorId);
            if ("REVISAO_FISCAL".equals(pedido.getStatus())) pedido.setStatus(pedido.isMercadoPagoLoja() ? "CARTAO_CONFIRMADO" : "PIX_CONFIRMADO");
            return null;
        });
    }

    public void registrarAutorizacao(Venda autorizado) {
        transacao(em -> {
            Venda pedido = em.find(Venda.class, autorizado.getId(), LockModeType.PESSIMISTIC_WRITE);
            pedido.setChaveNfe(autorizado.getChaveNfe());
            pedido.setProtocoloNfe(autorizado.getProtocoloNfe());
            pedido.setStatus("EMITIDA");
            pedido.setDataAtualizacao(new Date());
            return null;
        });
    }

    public void registrarRetirada(Integer id, Integer operadorId) {
        transacao(em -> {
            Venda pedido = bloquearPedido(em, id, operadorId);
            if (!"EMITIDA".equals(pedido.getStatus()) || pedido.isEntregaLoja()) {
                throw new IllegalStateException("O pedido precisa estar autorizado e ser para retirada.");
            }
            if (pedido.getRetiradoEm() == null) pedido.setRetiradoEm(new Date());
            return null;
        });
    }

    public void registrarEnvio(Integer id, Integer operadorId, String rastreio) {
        transacao(em -> {
            Venda pedido = bloquearPedido(em, id, operadorId);
            if (!"EMITIDA".equals(pedido.getStatus()) || !pedido.isEntregaLoja() || pedido.getEnviadoEm() != null) {
                throw new IllegalStateException("O pedido precisa estar autorizado e aguardando envio.");
            }
            String codigo = rastreio == null ? "" : rastreio.trim();
            if (codigo.length() > 60) throw new IllegalArgumentException("O código de rastreio deve ter até 60 caracteres.");
            pedido.setCodigoRastreio(codigo.isEmpty() ? null : codigo);
            pedido.setEnviadoEm(new Date());
            return null;
        });
    }

    public void registrarEntrega(Integer id, Integer operadorId) {
        transacao(em -> {
            Venda pedido = bloquearPedido(em, id, operadorId);
            if (!"EMITIDA".equals(pedido.getStatus()) || !pedido.isEntregaLoja() || pedido.getEnviadoEm() == null) {
                throw new IllegalStateException("O pedido precisa estar autorizado e enviado.");
            }
            if (pedido.getEntregueEm() == null) pedido.setEntregueEm(new Date());
            return null;
        });
    }

    private Venda bloquearPedido(EntityManager em, Integer id, Integer operadorId) {
        exigirEquipe(em, operadorId);
        Venda pedido = em.find(Venda.class, id, LockModeType.PESSIMISTIC_WRITE);
        if (pedido == null || pedido.getPedidoLoja() == null) throw new IllegalArgumentException("Pedido inexistente.");
        return pedido;
    }

    private static void exigirEquipe(EntityManager em, Integer id) {
        Usuario operador = em.find(Usuario.class, id);
        if (!equipe(operador) || !Boolean.TRUE.equals(operador.getAtivo())) throw new SecurityException();
    }

    private <T> T consultar(Function<EntityManager, T> operacao) {
        EntityManager em = HibernateUtil.getEntityManager();
        try {
            return operacao.apply(em);
        } finally {
            em.close();
        }
    }

    private <T> T transacao(Function<EntityManager, T> operacao) {
        return consultar(em -> {
            EntityTransaction tx = em.getTransaction();
            tx.begin();
            try {
                T resultado = operacao.apply(em);
                tx.commit();
                return resultado;
            } catch (RuntimeException e) {
                if (tx.isActive()) tx.rollback();
                throw e;
            }
        });
    }
}
