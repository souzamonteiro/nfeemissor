package com.souzamonteiro.nfe.controller;

import com.souzamonteiro.nfe.model.Usuario;
import com.souzamonteiro.nfe.model.Venda;
import com.souzamonteiro.nfe.service.ExtratoOfx;
import com.souzamonteiro.nfe.service.LojaService;
import java.io.InputStream;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;
import javax.faces.application.FacesMessage;
import javax.faces.bean.ManagedBean;
import javax.faces.bean.ViewScoped;
import javax.faces.context.FacesContext;
import javax.servlet.http.Part;

@ManagedBean
@ViewScoped
public class ConciliacaoController implements Serializable {
    private transient Part arquivo;
    private List<ExtratoOfx.Credito> creditos = Collections.emptyList();
    private ExtratoOfx.Credito credito;
    private Integer pedido;

    public Part getArquivo() { return arquivo; }
    public void setArquivo(Part arquivo) { this.arquivo = arquivo; }
    public List<ExtratoOfx.Credito> getCreditos() { return creditos; }
    public ExtratoOfx.Credito getCredito() { return credito; }
    public Integer getPedido() { return pedido; }
    public void setPedido(Integer pedido) { this.pedido = pedido; }

    public void carregar() {
        operador();
        creditos = Collections.emptyList();
        credito = null;
        pedido = null;
        if (arquivo == null) return;
        try (InputStream entrada = arquivo.getInputStream()) {
            creditos = new ExtratoOfx().ler(entrada);
            mensagem(FacesMessage.SEVERITY_INFO, creditos.size() + " crédito(s) Pix na prévia.");
        } catch (IllegalArgumentException e) {
            mensagem(FacesMessage.SEVERITY_ERROR, e.getMessage());
        } catch (java.io.IOException e) {
            mensagem(FacesMessage.SEVERITY_ERROR, "Não foi possível ler o OFX.");
        } finally {
            arquivo = null;
        }
    }

    public void selecionar(ExtratoOfx.Credito selecionado) {
        operador();
        credito = selecionado;
        pedido = null;
    }

    public List<Venda> getCandidatos() {
        return credito == null ? Collections.emptyList() : new LojaService().candidatosPix(credito, operador());
    }

    public void confirmar() {
        if (credito == null || pedido == null) return;
        try {
            new LojaService().conciliarPix(pedido, operador(), credito);
            mensagem(FacesMessage.SEVERITY_INFO, "Pix conciliado. A NF-e pode ser emitida em Pedidos da loja.");
            credito = null;
            pedido = null;
        } catch (IllegalArgumentException e) {
            mensagem(FacesMessage.SEVERITY_ERROR, e.getMessage());
        } catch (javax.persistence.PersistenceException e) {
            mensagem(FacesMessage.SEVERITY_ERROR, "Não foi possível gravar o vínculo. Confira se o crédito já foi utilizado.");
        }
    }

    private static Integer operador() {
        Usuario usuario = (Usuario) FacesContext.getCurrentInstance().getExternalContext().getSessionMap().get("usuarioLogado");
        if (!LojaService.equipe(usuario)) throw new SecurityException();
        return usuario.getId();
    }

    private static void mensagem(FacesMessage.Severity nivel, String texto) {
        FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(nivel, texto, null));
    }
}
