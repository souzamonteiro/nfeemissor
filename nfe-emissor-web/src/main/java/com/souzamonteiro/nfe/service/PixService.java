package com.souzamonteiro.nfe.service;

import com.souzamonteiro.nfe.model.Configuracao;
import com.souzamonteiro.nfe.model.Empresa;
import com.souzamonteiro.nfe.model.Venda;
import com.souzamonteiro.nfe.util.GeradorChavePixCopiaCola;
import java.util.Locale;

public class PixService {

    public static String gerarChavePixParaVenda(Venda venda, Empresa empresa, Configuracao config) {
        if (venda == null || empresa == null) return null;
        return gerarPix(venda, empresa, config, "NFE" + venda.getNumeroNfe());
    }

    public static String gerarPix(Venda venda, Empresa empresa, Configuracao config, String referencia) {
        if (venda == null || empresa == null) return null;
        String chave = config == null ? null : normalizarChave(config.getPixTipoChave(), config.getPixChave());
        if (chave == null) {
            chave = chaveLegada(empresa);
        }
        if (chave == null) return null;
        return GeradorChavePixCopiaCola.gerarPayloadPix(chave, empresa.getXfant(), empresa.getXmun(),
            venda.getValorTotal(), referencia);
    }

    public static String normalizarChave(String tipo, String valor) {
        String chave = valor == null ? "" : valor.trim();
        if (tipo == null || tipo.isEmpty()) {
            if (!chave.isEmpty()) throw new IllegalArgumentException("Selecione o tipo da chave Pix.");
            return null;
        }

        switch (tipo) {
            case "ALEATORIA":
                if (chave.matches("(?i)[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")) {
                    return chave.toLowerCase(Locale.ROOT);
                }
                break;
            case "TELEFONE":
                String telefone = chave.replaceAll("[ ()-]", "");
                if (telefone.matches("[1-9][0-9]9[0-9]{8}")) return "+55" + telefone;
                if (telefone.matches("\\+[1-9][0-9]{9,14}")) return telefone;
                break;
            case "CPF":
                String cpf = chave.replaceAll("[ .-]", "");
                if (cpf.matches("[0-9]{11}")) return cpf;
                break;
            case "CNPJ":
                String cnpj = chave.replaceAll("[ ./-]", "").toUpperCase(Locale.ROOT);
                if (cnpj.matches("[A-Z0-9]{12}[0-9]{2}")) return cnpj;
                break;
            case "EMAIL":
                if (chave.length() <= 77 && chave.matches("[A-Za-z0-9!#$%&'*+/=?^_`{|}~.-]+@[A-Za-z0-9.-]+\\.[A-Za-z0-9-]+")) {
                    return chave.toLowerCase(Locale.ROOT);
                }
                break;
            default:
                throw new IllegalArgumentException("Tipo de chave Pix desconhecido.");
        }
        throw new IllegalArgumentException("A chave Pix não corresponde ao tipo selecionado.");
    }

    private static String chaveLegada(Empresa empresa) {
        try {
            return normalizarChave("TELEFONE", empresa.getFone());
        } catch (IllegalArgumentException e) {
            try {
                return normalizarChave("CNPJ", empresa.getCnpj());
            } catch (IllegalArgumentException semChave) {
                return null;
            }
        }
    }

    public static boolean isChavePixValida(String chavePix) {
        return chavePix != null && chavePix.length() > 50;
    }
}
