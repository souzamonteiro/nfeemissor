package com.souzamonteiro.nfe.service;

import com.souzamonteiro.nfe.model.Configuracao;
import com.souzamonteiro.nfe.model.Empresa;
import com.souzamonteiro.nfe.model.Venda;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PixServiceTest {

    @Test
    void usaCadaChaveConfiguradaNoBrCode() {
        conferirPayload("ALEATORIA", "123E4567-E12B-12D1-A456-426655440000", "123e4567-e12b-12d1-a456-426655440000");
        conferirPayload("TELEFONE", "(71) 91234-5678", "+5571912345678");
        conferirPayload("CPF", "123.456.789-09", "12345678909");
        conferirPayload("CNPJ", "11.222.333/0001-81", "11222333000181");
        conferirPayload("EMAIL", "vendas_loja+pix@example.com", "vendas_loja+pix@example.com");
    }

    @Test
    void rejeitaChaveIncompativelEmVezDeTrocarORecebedor() {
        assertThrows(IllegalArgumentException.class, () -> PixService.normalizarChave("ALEATORIA", "12345678909"));
        assertThrows(IllegalArgumentException.class, () -> PixService.normalizarChave("EMAIL", "email"));
        assertThrows(IllegalArgumentException.class, () -> PixService.normalizarChave("CPF", "123abc45678909"));
    }

    private void conferirPayload(String tipo, String entrada, String esperada) {
        Configuracao config = new Configuracao();
        config.setPixTipoChave(tipo);
        config.setPixChave(entrada);
        Empresa empresa = new Empresa();
        empresa.setFone("71912340000");
        empresa.setXfant("Loja");
        empresa.setXmun("Salvador");
        Venda venda = new Venda();
        venda.setValorTotal(new BigDecimal("1.49"));

        String payload = PixService.gerarPix(venda, empresa, config, "PEDIDO42");
        assertEquals(esperada, campo(campo(payload, "26"), "01"));
        assertEquals("1.49", campo(payload, "54"));
        assertEquals("PEDIDO42", campo(campo(payload, "62"), "05"));
    }

    private String campo(String tlv, String procurado) {
        for (int pos = 0; pos < tlv.length();) {
            String id = tlv.substring(pos, pos + 2);
            int tamanho = Integer.parseInt(tlv.substring(pos + 2, pos + 4));
            if (id.equals(procurado)) return tlv.substring(pos + 4, pos + 4 + tamanho);
            pos += 4 + tamanho;
        }
        throw new AssertionError("Campo ausente no BR Code: " + procurado);
    }
}
