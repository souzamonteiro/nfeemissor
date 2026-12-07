package com.souzamonteiro.nfe.controller;

import com.souzamonteiro.nfe.dao.UsuarioDAO;
import com.souzamonteiro.nfe.model.Usuario;
import javax.faces.bean.ManagedBean;
import javax.faces.bean.SessionScoped;
import javax.faces.application.FacesMessage;
import javax.faces.context.FacesContext;
import javax.annotation.PostConstruct;
import java.io.Serializable;

@ManagedBean(name = "loginController")
@SessionScoped
public class LoginController implements Serializable {
    
    private String login;
    private String senha;
    private Usuario usuarioLogado;
    private transient UsuarioDAO usuarioDAO;
    
    public LoginController() {
        System.out.println("=== LoginController INSTANCIADO ===");
        this.usuarioDAO = new UsuarioDAO();
    }
    
    @PostConstruct
    public void init() {
        System.out.println("=== LoginController @PostConstruct ===");
        System.out.println("loginController hashcode: " + this.hashCode());
        if (this.usuarioDAO == null) {
            this.usuarioDAO = new UsuarioDAO();
        }
    }

    private UsuarioDAO getUsuarioDAO() {
        if (this.usuarioDAO == null) {
            this.usuarioDAO = new UsuarioDAO();
        }
        return this.usuarioDAO;
    }
    
    public String login() {
        try {
            if (autenticar(login, senha, false) != null) return "/index.xhtml?faces-redirect=true";
            erroLogin("Login ou senha inválidos.");
        } catch (RuntimeException e) {
            erroLogin("Não foi possível entrar. Tente novamente.");
        } finally {
            senha = null;
        }
        return null;
    }

    public Usuario autenticar(String identificador, String senhaInformada, boolean aceitarCliente) {
        if (identificador == null || senhaInformada == null) return null;
        String valor = identificador.trim();
        Usuario conta = getUsuarioDAO().findByLogin(valor);
        if (conta == null) conta = getUsuarioDAO().findByEmail(valor.toLowerCase(java.util.Locale.ROOT));
        if (conta == null || !Boolean.TRUE.equals(conta.getAtivo())) return null;

        boolean cliente = com.souzamonteiro.nfe.service.LojaService.cliente(conta);
        boolean autenticado = cliente
            ? aceitarCliente && com.souzamonteiro.nfe.service.SenhaCliente.conferir(senhaInformada, conta.getSenha())
            : com.souzamonteiro.nfe.service.LojaService.equipe(conta) && senhaInformada.equals(conta.getSenha());
        if (!autenticado) return null;

        javax.faces.context.ExternalContext externo = FacesContext.getCurrentInstance().getExternalContext();
        javax.servlet.http.HttpServletRequest request = (javax.servlet.http.HttpServletRequest) externo.getRequest();
        request.getSession();
        request.changeSessionId();
        usuarioLogado = conta;
        externo.getSessionMap().put("usuarioLogado", conta);
        return conta;
    }

    private void erroLogin(String texto) {
        FacesContext.getCurrentInstance().addMessage(null,
            new FacesMessage(FacesMessage.SEVERITY_ERROR, texto, null));
    }

    public String logout() {
        System.out.println("Fazendo logout...");
        FacesContext.getCurrentInstance().getExternalContext().invalidateSession();
        usuarioLogado = null;
        login = null;
        senha = null;
        return "/login.xhtml?faces-redirect=true";
    }
    
    // Métodos para o template.xhtml
    public boolean isAdmin() {
        boolean admin = usuarioLogado != null && "ADMIN".equals(usuarioLogado.getPerfil());
        System.out.println("isAdmin() chamado: " + admin);
        return admin;
    }
    
    public boolean isLoggedIn() {
        boolean loggedIn = usuarioLogado != null;
        System.out.println("isLoggedIn() chamado: " + loggedIn);
        return loggedIn;
    }
    
    // Getters para EL expressions (JSF usa getters, não métodos booleanos diretamente)
    public boolean getAdmin() {
        return isAdmin();
    }
    
    public boolean getLoggedIn() {
        return isLoggedIn();
    }
    
    // Getters e Setters
    public String getLogin() { return login; }
    public void setLogin(String login) { this.login = login; }
    
    public String getSenha() { return senha; }
    public void setSenha(String senha) { this.senha = senha; }
    
    public Usuario getUsuarioLogado() { return usuarioLogado; }
    public void setUsuarioLogado(Usuario usuarioLogado) { this.usuarioLogado = usuarioLogado; }
}