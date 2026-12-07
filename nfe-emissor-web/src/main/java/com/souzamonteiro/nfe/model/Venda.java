/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.souzamonteiro.nfe.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.Date;
import javax.persistence.Basic;
import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Embedded;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.NamedQueries;
import javax.persistence.NamedQuery;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlTransient;

/**
 *
 * @author roberto
 */
@Entity
@Table(name = "venda")
@XmlRootElement
@NamedQueries({
    @NamedQuery(name = "Venda.findAll", query = "SELECT v FROM Venda v"),
    @NamedQuery(name = "Venda.findById", query = "SELECT v FROM Venda v WHERE v.id = :id"),
    @NamedQuery(name = "Venda.findByDataVenda", query = "SELECT v FROM Venda v WHERE v.dataVenda = :dataVenda"),
    @NamedQuery(name = "Venda.findByNumeroNfe", query = "SELECT v FROM Venda v WHERE v.numeroNfe = :numeroNfe"),
    @NamedQuery(name = "Venda.findByChaveNfe", query = "SELECT v FROM Venda v WHERE v.chaveNfe = :chaveNfe"),
    @NamedQuery(name = "Venda.findByProtocoloNfe", query = "SELECT v FROM Venda v WHERE v.protocoloNfe = :protocoloNfe"),
    @NamedQuery(name = "Venda.findByStatus", query = "SELECT v FROM Venda v WHERE v.status = :status"),
    @NamedQuery(name = "Venda.findByValorTotal", query = "SELECT v FROM Venda v WHERE v.valorTotal = :valorTotal"),
    @NamedQuery(name = "Venda.findByChavePix", query = "SELECT v FROM Venda v WHERE v.chavePix = :chavePix"),
    @NamedQuery(name = "Venda.findByDataCriacao", query = "SELECT v FROM Venda v WHERE v.dataCriacao = :dataCriacao"),
    @NamedQuery(name = "Venda.findByDataAtualizacao", query = "SELECT v FROM Venda v WHERE v.dataAtualizacao = :dataAtualizacao")})
public class Venda implements Serializable {

    private static final long serialVersionUID = 1L;
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Basic(optional = false)
    @Column(name = "id")
    private Integer id;
    @Basic(optional = false)
    @Column(name = "data_venda")
    @Temporal(TemporalType.TIMESTAMP)
    private Date dataVenda;
    @Column(name = "numero_nfe")
    private Integer numeroNfe;
    @Column(name = "chave_nfe")
    private String chaveNfe;
    @Column(name = "protocolo_nfe")
    private String protocoloNfe;
    @Column(name = "status")
    private String status;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
    @Column(name = "valor_total")
    private BigDecimal valorTotal;
    @Column(name = "chave_pix")
    private String chavePix;
    @Column(name = "pedido_loja", unique = true, length = 36)
    private String pedidoLoja;
    @Column(name = "pix_confirmado_em")
    @Temporal(TemporalType.TIMESTAMP)
    private Date pixConfirmadoEm;
    @Column(name = "retirado_em")
    @Temporal(TemporalType.TIMESTAMP)
    private Date retiradoEm;

    @Embedded
    private DadosTransportadora transporteLoja;
    @Column(name = "servico_entrega", length = 80)
    private String servicoEntrega;
    @Column(name = "frete_loja", precision = 15, scale = 2)
    private BigDecimal freteLoja;
    @Column(name = "modalidade_frete_avulso", length = 1)
    private String modalidadeFreteAvulso;
    @Column(name = "prazo_entrega")
    private Integer prazoEntrega;
    @Column(name = "codigo_rastreio", length = 60)
    private String codigoRastreio;
    @Column(name = "enviado_em")
    @Temporal(TemporalType.TIMESTAMP)
    private Date enviadoEm;
    @Column(name = "entregue_em")
    @Temporal(TemporalType.TIMESTAMP)
    private Date entregueEm;

    public DadosTransportadora getTransporteLoja() { return transporteLoja; }
    public String getServicoEntrega() { return servicoEntrega; }
    public BigDecimal getFreteLoja() { return freteLoja == null ? BigDecimal.ZERO : freteLoja; }
    public Integer getPrazoEntrega() { return prazoEntrega; }
    public String getCodigoRastreio() { return codigoRastreio; }
    public void setCodigoRastreio(String codigoRastreio) { this.codigoRastreio = codigoRastreio; }
    public Date getEnviadoEm() { return enviadoEm; }
    public void setEnviadoEm(Date enviadoEm) { this.enviadoEm = enviadoEm; }
    public Date getEntregueEm() { return entregueEm; }
    public void setEntregueEm(Date entregueEm) { this.entregueEm = entregueEm; }
    public boolean isEntregaLoja() { return pedidoLoja != null && servicoEntrega != null; }

    public String getModalidadeFrete() {
        if (isEntregaLoja()) return "0";
        return modalidadeFreteAvulso == null ? "9" : modalidadeFreteAvulso;
    }

    public void definirFreteAvulso(String modalidade, BigDecimal valor, Transportadora transportadora, ServicoEntrega servico) {
        modalidadeFreteAvulso = modalidade;
        freteLoja = valor;
        servicoEntrega = servico == null ? null : servico.getNome();
        prazoEntrega = servico == null ? null : servico.getPrazoDias();
        transporteLoja = transportadora == null ? null : new DadosTransportadora(transportadora.getDados());
    }

    public void definirEntrega(ServicoEntrega servico) {
        transporteLoja = new DadosTransportadora(servico.getTransportadora().getDados());
        servicoEntrega = servico.getNome();
        freteLoja = servico.getValor();
        prazoEntrega = servico.getPrazoDias();
    }

    @Column(name = "meio_pagamento_loja", length = 12)
    private String meioPagamentoLoja;
    @Column(name = "mp_ordem", unique = true, length = 64)
    private String mpOrdem;
    @Column(name = "mp_checkout", length = 1024)
    private String mpCheckout;
    @Column(name = "mp_pagamento", unique = true, length = 64)
    private String mpPagamento;
    @Column(name = "mp_pago_em")
    @Temporal(TemporalType.TIMESTAMP)
    private Date mpPagoEm;
    @Column(name = "cartao_credenciadora", length = 14)
    private String cartaoCredenciadora;
    @Column(name = "cartao_autorizacao", length = 128)
    private String cartaoAutorizacao;
    @Column(name = "pix_extrato_id", unique = true, length = 64)
    private String pixExtratoId;

    public boolean isPixMercadoPagoLoja() { return "PIX_MP".equals(meioPagamentoLoja); }
    public boolean isMercadoPagoLoja() { return isCartaoLoja() || isPixMercadoPagoLoja(); }
    public boolean isCartaoLoja() { return "CARTAO".equals(meioPagamentoLoja); }
    public void setMeioPagamentoLoja(String meio) { meioPagamentoLoja = meio; }
    public String getMpOrdem() { return mpOrdem; }
    public void setMpOrdem(String ordem) { mpOrdem = ordem; }
    public String getMpCheckout() { return mpCheckout; }
    public void setMpCheckout(String checkout) { mpCheckout = checkout; }
    public String getMpPagamento() { return mpPagamento; }
    public void setMpPagamento(String pagamento) { mpPagamento = pagamento; }
    public Date getMpPagoEm() { return mpPagoEm; }
    public void setMpPagoEm(Date pagoEm) { mpPagoEm = pagoEm; }
    public String getCartaoCredenciadora() { return cartaoCredenciadora; }
    public void setCartaoCredenciadora(String credenciadora) { cartaoCredenciadora = credenciadora; }
    public String getCartaoAutorizacao() { return cartaoAutorizacao; }
    public void setCartaoAutorizacao(String autorizacao) { cartaoAutorizacao = autorizacao; }
    public void setPixExtratoId(String id) { pixExtratoId = id; }

    public String getPedidoLoja() { return pedidoLoja; }
    public void setPedidoLoja(String pedidoLoja) { this.pedidoLoja = pedidoLoja; }
    public Date getPixConfirmadoEm() { return pixConfirmadoEm; }
    public void setPixConfirmadoEm(Date pixConfirmadoEm) { this.pixConfirmadoEm = pixConfirmadoEm; }
    public Date getRetiradoEm() { return retiradoEm; }
    public void setRetiradoEm(Date retiradoEm) { this.retiradoEm = retiradoEm; }
    public String getSituacaoLoja() {
        if (retiradoEm != null) return "Retirado";
        if ("EMITIDA".equals(status)) {
            if (!isEntregaLoja()) return "Disponível para retirada";
            if (entregueEm != null) return "Entregue";
            return enviadoEm == null ? "Preparando envio" : "Enviado";
        }
        if ("CANCELADA".equals(status)) return "Nota cancelada";
        if ("REVISAO_FISCAL".equals(status)) return "Pagamento confirmado · NF-e em revisão";
        if (isMercadoPagoLoja() && !"CARTAO_CONFIRMADO".equals(status)) {
            if ("CARTAO_RECUSADO".equals(status)) return "Pagamento recusado";
            if ("CARTAO_CANCELADO".equals(status)) return "Pagamento cancelado";
            if ("CARTAO_REVISAO".equals(status)) return "Pagamento em revisão";
            return isCartaoLoja() ? "Aguardando pagamento no cartão" : "Aguardando Pix pelo Mercado Pago";
        }
        return pixConfirmadoEm == null && mpPagoEm == null ? "Aguardando Pix" : "Pagamento confirmado · aguardando NF-e";
    }
    @Column(name = "data_criacao")
    @Temporal(TemporalType.TIMESTAMP)
    private Date dataCriacao;
    @Column(name = "data_atualizacao")
    @Temporal(TemporalType.TIMESTAMP)
    private Date dataAtualizacao;
    @JoinColumn(name = "cliente_id", referencedColumnName = "id")
    @ManyToOne(optional = false)
    private Cliente clienteId;
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "vendaId")
    private Collection<ItemVenda> itemVendaCollection;

    public Venda() {
    }

    public Venda(Integer id) {
        this.id = id;
    }

    public Venda(Integer id, Date dataVenda) {
        this.id = id;
        this.dataVenda = dataVenda;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Date getDataVenda() {
        return dataVenda;
    }

    public void setDataVenda(Date dataVenda) {
        this.dataVenda = dataVenda;
    }

    public Integer getNumeroNfe() {
        return numeroNfe;
    }

    public void setNumeroNfe(Integer numeroNfe) {
        this.numeroNfe = numeroNfe;
    }

    public String getChaveNfe() {
        return chaveNfe;
    }

    public void setChaveNfe(String chaveNfe) {
        this.chaveNfe = chaveNfe;
    }

    public String getProtocoloNfe() {
        return protocoloNfe;
    }

    public void setProtocoloNfe(String protocoloNfe) {
        this.protocoloNfe = protocoloNfe;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public BigDecimal getValorTotal() {
        return valorTotal;
    }

    public void setValorTotal(BigDecimal valorTotal) {
        this.valorTotal = valorTotal;
    }
    
    public String getChavePix() {
        return chavePix;
    }

    public void setChavePix(String chavePix) {
        this.chavePix = chavePix;
    }

    public Date getDataCriacao() {
        return dataCriacao;
    }

    public void setDataCriacao(Date dataCriacao) {
        this.dataCriacao = dataCriacao;
    }

    public Date getDataAtualizacao() {
        return dataAtualizacao;
    }

    public void setDataAtualizacao(Date dataAtualizacao) {
        this.dataAtualizacao = dataAtualizacao;
    }

    public Cliente getClienteId() {
        return clienteId;
    }

    public void setClienteId(Cliente clienteId) {
        this.clienteId = clienteId;
    }

    @XmlTransient
    public Collection<ItemVenda> getItemVendaCollection() {
        return itemVendaCollection;
    }

    public void setItemVendaCollection(Collection<ItemVenda> itemVendaCollection) {
        this.itemVendaCollection = itemVendaCollection;
    }

    @Override
    public int hashCode() {
        int hash = 0;
        hash += (id != null ? id.hashCode() : 0);
        return hash;
    }

    @Override
    public boolean equals(Object object) {
        // TODO: Warning - this method won't work in the case the id fields are not set
        if (!(object instanceof Venda)) {
            return false;
        }
        Venda other = (Venda) object;
        if ((this.id == null && other.id != null) || (this.id != null && !this.id.equals(other.id))) {
            return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "com.souzamonteiro.nfe.model.Venda[ id=" + id + " ]";
    }
    
}
