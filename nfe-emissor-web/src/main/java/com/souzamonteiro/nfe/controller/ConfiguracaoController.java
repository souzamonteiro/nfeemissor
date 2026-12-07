package com.souzamonteiro.nfe.controller;

import com.souzamonteiro.nfe.dao.ConfiguracaoDAO;
import com.souzamonteiro.nfe.model.Configuracao;
import com.souzamonteiro.nfe.model.Usuario;
import com.souzamonteiro.nfe.service.PixService;
import java.util.Objects;
import javax.faces.bean.ManagedBean;
import javax.faces.bean.ViewScoped;
import javax.faces.application.FacesMessage;
import javax.faces.context.FacesContext;
import javax.annotation.PostConstruct;
import java.io.Serializable;
import java.math.BigDecimal;

@ManagedBean
@ViewScoped
public class ConfiguracaoController implements Serializable {
    
    private transient ConfiguracaoDAO configuracaoDAO = new ConfiguracaoDAO();
    private Configuracao configuracao;
    
    public ConfiguracaoController() {
        // Construtor vazio para permitir @PostConstruct
    }
    
    @PostConstruct
    public void init() {
        carregarConfiguracao();
    }
    
    public void carregarConfiguracao() {
        configuracao = configuracaoDAO.getConfiguracao();
        if (configuracao == null) {
            configuracao = new Configuracao();
        }
        aplicarPadroesRtc();
    }
    
    public void salvarConfiguracao() {
        try {
            aplicarPadroesRtc();
            Usuario usuario = (Usuario) FacesContext.getCurrentInstance().getExternalContext()
                .getSessionMap().get("usuarioLogado");
            if (usuario != null && "ADMIN".equals(usuario.getPerfil())) {
                configuracao.setPixChave(PixService.normalizarChave(configuracao.getPixTipoChave(), configuracao.getPixChave()));
                String cnpj = configuracao.getCnpjCredenciadoraCartao();
                cnpj = cnpj == null ? "" : cnpj.replaceAll("[ ./-]", "");
                if (!cnpj.isEmpty() && !cnpj.matches("[0-9]{14}")) {
                    throw new IllegalArgumentException("Informe o CNPJ de 14 dígitos da credenciadora do cartão.");
                }
                configuracao.setCnpjCredenciadoraCartao(cnpj.isEmpty() ? null : cnpj);
            } else {
                Configuracao atual = configuracaoDAO.getConfiguracao();
                if (atual != null && (!Objects.equals(atual.getPixTipoChave(), configuracao.getPixTipoChave())
                        || !Objects.equals(atual.getPixChave(), configuracao.getPixChave())
                        || !Objects.equals(atual.getCnpjCredenciadoraCartao(), configuracao.getCnpjCredenciadoraCartao())
                        || atual.isEntradaLoja() != configuracao.isEntradaLoja())) {
                    throw new IllegalArgumentException("Somente um administrador pode alterar a página inicial e as configurações de pagamento.");
                }
                if (atual == null && (configuracao.getPixTipoChave() != null || configuracao.getPixChave() != null
                        || configuracao.getCnpjCredenciadoraCartao() != null || configuracao.isEntradaLoja())) {
                    throw new IllegalArgumentException("Somente um administrador pode alterar a página inicial e as configurações de pagamento.");
                }
            }
            configuracaoDAO.save(configuracao);
            
            FacesContext.getCurrentInstance().addMessage(null,
                new FacesMessage(FacesMessage.SEVERITY_INFO, 
                "Sucesso", "Configurações salvas com sucesso."));
        } catch (Exception e) {
            FacesContext.getCurrentInstance().addMessage(null,
                new FacesMessage(FacesMessage.SEVERITY_ERROR, 
                "Erro", "Erro ao salvar configurações: " + e.getMessage()));
        }
    }
    
    // Getters e Setters
    public Configuracao getConfiguracao() { return configuracao; }
    public void setConfiguracao(Configuracao configuracao) { this.configuracao = configuracao; }

    public boolean isCartaoDisponivel() {
        return new com.souzamonteiro.nfe.service.MercadoPagoLoja().isDisponivel();
    }

    private void aplicarPadroesRtc() {
        if (configuracao.getCstRtcPadrao() == null || configuracao.getCstRtcPadrao().trim().isEmpty()) {
            configuracao.setCstRtcPadrao("000");
        }
        if (configuracao.getCclasstribRtcPadrao() == null || configuracao.getCclasstribRtcPadrao().trim().isEmpty()) {
            configuracao.setCclasstribRtcPadrao("000001");
        }
        if (configuracao.getPibsUfPadrao() == null) {
            configuracao.setPibsUfPadrao(new BigDecimal("0.10"));
        }
        if (configuracao.getPibsMunPadrao() == null) {
            configuracao.setPibsMunPadrao(BigDecimal.ZERO);
        }
        if (configuracao.getPcbsPadrao() == null) {
            configuracao.setPcbsPadrao(new BigDecimal("0.90"));
        }
        if (configuracao.getTpagPadrao() == null || configuracao.getTpagPadrao().trim().isEmpty()) {
            configuracao.setTpagPadrao("01");
        }
    }
}