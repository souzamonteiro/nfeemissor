package com.souzamonteiro.nfe.service;

import com.souzamonteiro.nfe.model.Venda;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;

public class MercadoPagoLoja {
    private static final String API = "https://api.mercadopago.com/v1/orders";

    public boolean isDisponivel() {
        return !config("NFE_MP_ACCESS_TOKEN").isEmpty() && !config("NFE_MP_RETURN_URL").isEmpty();
    }

    public JSONObject criar(Venda pedido) {
        String retorno = config("NFE_MP_RETURN_URL");
        if (!isDisponivel() || !"https".equalsIgnoreCase(URI.create(retorno).getScheme())) {
            throw new IllegalStateException("Configure uma URL HTTPS de retorno e as credenciais do Mercado Pago.");
        }
        String total = pedido.getValorTotal().toPlainString();
        boolean pix = pedido.isPixMercadoPagoLoja();
        JSONObject configuracao = new JSONObject()
            .put("online", new JSONObject().put("success_url", retorno).put("failure_url", retorno)
                .put("pending_url", retorno).put("auto_return", "approved"))
            .put("payment_method", new JSONObject().put("default_type", pix ? "bank_transfer" : "credit_card")
                .put("not_allowed_types", new JSONArray().put(pix ? "credit_card" : "bank_transfer").put("ticket")
                    .put("debit_card").put("prepaid_card").put("wallet").put("account_money")
                    .put("digital_currency").put("consumer_credits").put("atm").put("debit_transfer")));
        JSONObject dados = new JSONObject().put("type", "online").put("processing_mode", "manual")
            .put("capture_mode", "automatic_async").put("external_reference", pedido.getPedidoLoja())
            .put("total_amount", total)
            .put("items", new JSONArray().put(new JSONObject().put("title", "Pedido " + pedido.getId())
                .put("quantity", 1).put("unit_price", total)))
            .put("config", configuracao);
        JSONObject resposta = requisitar("POST", API, dados, pedido.getPedidoLoja());
        validarId(resposta.optString("id"));
        URI checkout = URI.create(resposta.optString("checkout_url"));
        String host = checkout.getHost();
        if (!"https".equalsIgnoreCase(checkout.getScheme()) || host == null || checkout.getUserInfo() != null
                || !(host.equalsIgnoreCase("mercadopago.com.br") || host.toLowerCase(java.util.Locale.ROOT).endsWith(".mercadopago.com.br")
                    || host.equalsIgnoreCase("mercadopago.com") || host.toLowerCase(java.util.Locale.ROOT).endsWith(".mercadopago.com"))) {
            throw new IllegalStateException("O Mercado Pago retornou uma URL de checkout inválida.");
        }
        return resposta;
    }

    public JSONObject consultar(Venda pedido) {
        validarId(pedido.getMpOrdem());
        JSONObject resposta = requisitar("GET", API + "/" + pedido.getMpOrdem(), null, null);
        if (!pedido.getMpOrdem().equals(resposta.optString("id"))
                || !pedido.getPedidoLoja().equals(resposta.optString("external_reference"))
                || !"BRL".equals(resposta.optString("currency"))
                || !valorConfere(resposta, "total_amount", pedido.getValorTotal())) {
            throw new IllegalStateException("Os dados do Mercado Pago divergem do pedido.");
        }
        return resposta;
    }

    public JSONObject pagamentoCapturado(JSONObject ordem, BigDecimal total, boolean pix) {
        if (!"processed".equals(ordem.optString("status")) || !"accredited".equals(ordem.optString("status_detail"))) {
            return null;
        }
        JSONObject transacoes = ordem.optJSONObject("transactions");
        JSONArray pagamentos = transacoes == null ? null : transacoes.optJSONArray("payments");
        if (!valorConfere(ordem, "total_paid_amount", total) || pagamentos == null) {
            throw new IllegalStateException("O valor pago diverge do total do pedido.");
        }
        JSONObject capturado = null;
        for (int i = 0; i < pagamentos.length(); i++) {
            JSONObject pagamento = pagamentos.getJSONObject(i);
            if (!"processed".equals(pagamento.optString("status")) || !"accredited".equals(pagamento.optString("status_detail"))) continue;
            JSONObject meio = pagamento.optJSONObject("payment_method");
            boolean meioConfere = meio != null && (pix
                ? "bank_transfer".equals(meio.optString("type")) && "pix".equals(meio.optString("id"))
                : "credit_card".equals(meio.optString("type")));
            if (capturado != null || !meioConfere || !valorConfere(pagamento, "paid_amount", total)
                    || !pagamento.optString("id").matches("[A-Za-z0-9]{1,64}")) {
                throw new IllegalStateException("O pagamento aprovado precisa de revisão pela equipe.");
            }
            capturado = pagamento;
        }
        if (capturado == null) throw new IllegalStateException("O Mercado Pago ainda não confirmou a captura do pagamento.");
        return capturado;
    }

    public String consultarAutorizacao(Venda pedido, JSONObject captura) {
        String codigo = codigoValido(captura.optString("authorization_code"));
        if (codigo != null) return codigo;

        String referencia = pedido.getPedidoLoja();
        if (referencia == null || !referencia.matches("[a-fA-F0-9-]{36}")) return null;
        try {
            JSONObject busca = requisitar("GET", "https://api.mercadopago.com/v1/payments/search"
                + "?sort=date_created&criteria=desc&range=date_created&limit=20&external_reference=" + referencia,
                null, null);
            return autorizacaoDePagamento(busca, referencia, captura.optString("reference_id"), pedido.getValorTotal());
        } catch (IllegalStateException | org.json.JSONException e) {
            // A captura já foi verificada na Orders API. A consulta complementar é opcional.
            return null;
        }
    }

    static String autorizacaoDePagamento(JSONObject busca, String referencia, String referenciaCaptura, BigDecimal total) {
        JSONArray resultados = busca.optJSONArray("results");
        JSONObject paginacao = busca.optJSONObject("paging");
        if (resultados == null || paginacao == null || paginacao.optInt("total", -1) != resultados.length()) return null;
        JSONObject encontrado = null;
        for (int i = 0; i < resultados.length(); i++) {
            JSONObject pagamento = resultados.optJSONObject(i);
            if (pagamento == null || !referencia.equals(pagamento.optString("external_reference"))
                    || !"approved".equals(pagamento.optString("status")) || !pagamento.optBoolean("captured")
                    || !"credit_card".equals(pagamento.optString("payment_type_id"))
                    || !"BRL".equals(pagamento.optString("currency_id"))
                    || !valorConfere(pagamento, "transaction_amount", total)) continue;
            if (referenciaCaptura.matches("[0-9]+") && !referenciaCaptura.equals(pagamento.optString("id"))) continue;
            if (encontrado != null) return null;
            encontrado = pagamento;
        }
        return encontrado == null ? null : codigoValido(encontrado.optString("authorization_code"));
    }

    static String codigoValido(String codigo) {
        String valor = codigo == null ? "" : codigo.trim();
        return valor.matches("[A-Za-z0-9_-]{1,128}") ? valor : null;
    }

    private void validarId(String id) {
        if (id == null || !id.matches("ORD[A-Z0-9]{1,61}")
                || (!"PRODUCAO".equals(config("NFE_MP_AMBIENTE")) && !id.startsWith("ORDTST"))) {
            throw new IllegalStateException("A ordem do Mercado Pago é incompatível com o ambiente configurado.");
        }
    }

    private static boolean valorConfere(JSONObject dados, String campo, BigDecimal total) {
        String valor = dados.optString(campo);
        return valor.matches("[0-9]{1,14}(\\.[0-9]{1,2})?") && new BigDecimal(valor).compareTo(total) == 0;
    }

    private JSONObject requisitar(String metodo, String url, JSONObject dados, String idempotencia) {
        String token = config("NFE_MP_ACCESS_TOKEN");
        if (token.isEmpty()) throw new IllegalStateException("O Mercado Pago está desabilitado.");
        HttpURLConnection conexao = null;
        try {
            conexao = (HttpURLConnection) URI.create(url).toURL().openConnection();
            conexao.setInstanceFollowRedirects(false);
            conexao.setConnectTimeout(5000);
            conexao.setReadTimeout(10000);
            conexao.setRequestMethod(metodo);
            conexao.setRequestProperty("Authorization", "Bearer " + token);
            conexao.setRequestProperty("Accept", "application/json");
            if (dados != null) {
                conexao.setDoOutput(true);
                conexao.setRequestProperty("Content-Type", "application/json");
                conexao.setRequestProperty("X-Idempotency-Key", idempotencia);
                try (OutputStream saida = conexao.getOutputStream()) {
                    saida.write(dados.toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            int codigo = conexao.getResponseCode();
            if (codigo < 200 || codigo >= 300) {
                throw new IllegalStateException("O Mercado Pago retornou HTTP " + codigo + ". Tente novamente ou confira a integração.");
            }
            try (InputStream entrada = conexao.getInputStream()) {
                byte[] resposta = entrada.readNBytes(128 * 1024 + 1);
                if (resposta.length > 128 * 1024) throw new IOException("Resposta excede o limite.");
                return new JSONObject(new String(resposta, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível consultar o Mercado Pago. Tente novamente.", e);
        } finally {
            if (conexao != null) conexao.disconnect();
        }
    }

    private static String config(String nome) {
        String valor = System.getenv(nome);
        return valor == null ? "" : valor.trim();
    }
}
