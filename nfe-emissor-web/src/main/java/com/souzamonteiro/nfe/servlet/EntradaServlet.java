package com.souzamonteiro.nfe.servlet;

import com.souzamonteiro.nfe.dao.ConfiguracaoDAO;
import com.souzamonteiro.nfe.model.Configuracao;
import com.souzamonteiro.nfe.model.Usuario;
import com.souzamonteiro.nfe.service.LojaService;
import java.io.IOException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

public class EntradaServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Configuracao config = new ConfiguracaoDAO().getConfiguracao();
        HttpSession sessao = request.getSession(false);
        Usuario usuario = sessao == null ? null : (Usuario) sessao.getAttribute("usuarioLogado");
        String destino;
        if (config != null && config.isEntradaLoja() || LojaService.cliente(usuario)) {
            destino = "/loja/index.xhtml";
        } else {
            destino = LojaService.equipe(usuario) ? "/index.xhtml" : "/login.xhtml";
        }
        response.setHeader("Cache-Control", "no-store");
        response.sendRedirect(request.getContextPath() + destino);
    }
}
