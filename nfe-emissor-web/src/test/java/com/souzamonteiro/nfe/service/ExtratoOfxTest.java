package com.souzamonteiro.nfe.service;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ExtratoOfxTest {
    @Test
    void leCreditoPixEIgnoraDebitoEDuplicado() throws Exception {
        String pix = registro("CREDIT", "10,50", "100", "Pix Recebido - João");
        List<ExtratoOfx.Credito> creditos = ler(pix + pix
            + registro("DEBIT", "-10.50", "101", "Pix Enviado")
            + registro("CREDIT", "10.50", "102", "Crédito qualquer"));
        assertEquals(1, creditos.size());
        assertEquals(new BigDecimal("10.50"), creditos.get(0).getValor());
        assertEquals("Pix Recebido - João", creditos.get(0).getDescricao());
        assertEquals(creditos.get(0).getId(), ler(pix).get(0).getId());
    }

    @Test
    void rejeitaMesmoIdComValoresDiferentes() {
        assertThrows(IllegalArgumentException.class, () -> ler(
            registro("CREDIT", "10.50", "100", "Pix Recebido")
                + registro("CREDIT", "11.50", "100", "Pix Recebido")));
    }

    private List<ExtratoOfx.Credito> ler(String lancamentos) throws Exception {
        String arquivo = "OFXHEADER:100\nDATA:OFXSGML\nCHARSET:1252\n\n<OFX><STMTRS><CURDEF>BRL\n"
            + "<BANKACCTFROM><BANKID>033\n<ACCTID>123456\n</BANKACCTFROM><BANKTRANLIST>"
            + lancamentos + "</BANKTRANLIST></STMTRS></OFX>";
        return new ExtratoOfx().ler(new ByteArrayInputStream(arquivo.getBytes(Charset.forName("windows-1252"))));
    }

    private String registro(String tipo, String valor, String id, String memo) {
        return "<STMTTRN><TRNTYPE>" + tipo + "\n<DTPOSTED>20261128110000\n<TRNAMT>" + valor
            + "\n<FITID>" + id + "\n<MEMO>" + memo + "\n</STMTTRN>";
    }
}
