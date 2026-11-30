package com.souzamonteiro.nfe.service;

import java.math.BigDecimal;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MercadoPagoLojaTest {
    private final MercadoPagoLoja mercadoPago = new MercadoPagoLoja();
    private final BigDecimal total = new BigDecimal("28.50");

    @Test
    void exigeCapturaIntegralDeCartaoDeCredito() {
        assertEquals("PAYTESTE", mercadoPago.pagamentoCapturado(ordem("credit_card", "28.50"), total).getString("id"));
        assertThrows(IllegalStateException.class, () -> mercadoPago.pagamentoCapturado(ordem("bank_transfer", "28.50"), total));
        assertThrows(IllegalStateException.class, () -> mercadoPago.pagamentoCapturado(ordem("credit_card", "20.00"), total));
        JSONObject doisPagamentos = ordem("credit_card", "28.50");
        JSONArray pagamentos = doisPagamentos.getJSONObject("transactions").getJSONArray("payments");
        pagamentos.put(pagamentos.getJSONObject(0));
        assertThrows(IllegalStateException.class, () -> mercadoPago.pagamentoCapturado(doisPagamentos, total));
    }

    @Test
    void aguardaCapturaERecusaEstornoParcial() {
        assertNull(mercadoPago.pagamentoCapturado(ordem("credit_card", "28.50").put("status", "processing"), total));
        assertNull(mercadoPago.pagamentoCapturado(ordem("credit_card", "28.50").put("status_detail", "partially_refunded"), total));
    }

    @Test
    void usaCodigoDoCartaoSomenteQuandoOResultadoCorrespondeAoPedido() {
        JSONObject pagamento = new JSONObject().put("id", 123).put("status", "approved")
            .put("captured", true).put("external_reference", "pedido-a").put("payment_type_id", "credit_card")
            .put("currency_id", "BRL").put("transaction_amount", "28.50").put("authorization_code", "001845");
        JSONArray resultados = new JSONArray().put(pagamento);
        JSONObject pagina = new JSONObject().put("total", 1);
        JSONObject busca = new JSONObject().put("results", resultados).put("paging", pagina);
        assertEquals("001845", MercadoPagoLoja.autorizacaoDePagamento(busca, "pedido-a", "123", total));
        assertNull(MercadoPagoLoja.autorizacaoDePagamento(busca, "pedido-b", "123", total));
        assertNull(MercadoPagoLoja.autorizacaoDePagamento(busca, "pedido-a", "124", total));
        assertNull(MercadoPagoLoja.autorizacaoDePagamento(busca, "pedido-a", "123", new BigDecimal("29.00")));
        assertNull(MercadoPagoLoja.autorizacaoDePagamento(busca, "pedido-a", "", total.add(BigDecimal.ONE)));
        pagina.put("total", 2);
        assertNull(MercadoPagoLoja.autorizacaoDePagamento(busca, "pedido-a", "", total));
        resultados.put(new JSONObject(pagamento.toString()).put("id", 124));
        assertNull(MercadoPagoLoja.autorizacaoDePagamento(busca, "pedido-a", "", total));
    }

    private JSONObject ordem(String meio, String valor) {
        JSONObject pagamento = new JSONObject().put("id", "PAYTESTE").put("status", "processed")
            .put("status_detail", "accredited").put("paid_amount", valor)
            .put("payment_method", new JSONObject().put("type", meio));
        return new JSONObject().put("status", "processed").put("status_detail", "accredited")
            .put("total_paid_amount", valor)
            .put("transactions", new JSONObject().put("payments", new JSONArray().put(pagamento)));
    }
}
