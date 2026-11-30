package com.souzamonteiro.nfe.service;

import java.io.InputStream;
import java.io.IOException;
import java.io.Serializable;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ExtratoOfx {
    private static final int LIMITE = 1024 * 1024;

    public List<Credito> ler(InputStream arquivo) throws IOException {
        byte[] bytes = arquivo.readNBytes(LIMITE + 1);
        if (bytes.length > LIMITE) throw new IllegalArgumentException("O OFX deve ter até 1 MB.");
        String cabecalho = new String(bytes, 0, Math.min(bytes.length, 512), StandardCharsets.ISO_8859_1);
        Charset codificacao = cabecalho.matches("(?is).*CHARSET:\\s*1252.*")
            ? Charset.forName("windows-1252") : StandardCharsets.UTF_8;
        String ofx = new String(bytes, codificacao);
        Matcher extratos = Pattern.compile("(?is)<STMTRS>(.*?)</STMTRS>").matcher(ofx);
        Map<String, Credito> creditos = new LinkedHashMap<>();
        boolean encontrado = false;
        while (extratos.find()) {
            encontrado = true;
            String extrato = extratos.group(1);
            String banco = campo(extrato, "BANKID");
            String conta = campo(extrato, "ACCTID");
            if (!"BRL".equals(campo(extrato, "CURDEF")) || !"033".equals(banco) || conta.isEmpty()) {
                throw new IllegalArgumentException("Selecione um extrato em BRL de uma conta Santander.");
            }
            Matcher lancamentos = Pattern.compile("(?is)<STMTTRN>(.*?)</STMTTRN>").matcher(extrato);
            while (lancamentos.find()) {
                String lancamento = lancamentos.group(1);
                String memo = campo(lancamento, "MEMO");
                if (!"CREDIT".equals(campo(lancamento, "TRNTYPE"))
                        || !memo.matches("(?is)^Pix recebido(?:\\b.*)?$")) continue;
                // Correções precisam ser conferidas diretamente no extrato bancário.
                if (!campo(lancamento, "CORRECTFITID").isEmpty() || !campo(lancamento, "CORRECTACTION").isEmpty()) continue;
                String fitid = campo(lancamento, "FITID");
                String data = campo(lancamento, "DTPOSTED");
                String valor = campo(lancamento, "TRNAMT");
                if (fitid.isEmpty() || fitid.length() > 255 || !data.matches("[0-9]{8}.*")
                        || !valor.matches("[0-9]{1,13}([.,][0-9]{1,2})?")) {
                    throw new IllegalArgumentException("O OFX tem um crédito Pix sem identificador, data ou valor válido.");
                }
                BigDecimal recebido = new BigDecimal(valor.replace(',', '.'));
                if (recebido.signum() <= 0) continue;
                LocalDate dia;
                try {
                    dia = LocalDate.parse(data.substring(0, 8), DateTimeFormatter.BASIC_ISO_DATE);
                } catch (java.time.DateTimeException e) {
                    throw new IllegalArgumentException("Data de crédito Pix inválida.");
                }
                String id = chave(banco, campo(extrato, "BRANCHID"), conta, fitid);
                Credito anterior = creditos.putIfAbsent(id, new Credito(id, dia, recebido, memo, conta.substring(Math.max(0, conta.length() - 4))));
                if (anterior != null && (!anterior.data.equals(dia) || anterior.valor.compareTo(recebido) != 0)) {
                    throw new IllegalArgumentException("O mesmo lançamento aparece com dados divergentes.");
                }
            }
        }
        if (!encontrado) throw new IllegalArgumentException("Arquivo OFX bancário inválido.");
        return new ArrayList<>(creditos.values());
    }

    private static String campo(String registro, String tag) {
        Matcher valor = Pattern.compile("(?i)<" + tag + ">[ \\t]*([^<\\r\\n]*)").matcher(registro);
        return valor.find() ? valor.group(1).trim() : "";
    }

    private static String chave(String banco, String agencia, String conta, String fitid) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (String campo : new String[] {banco, agencia, conta, fitid}) {
                digest.update(campo.getBytes(StandardCharsets.UTF_8));
                digest.update((byte) 0);
            }
            StringBuilder hex = new StringBuilder();
            for (byte valor : digest.digest()) hex.append(String.format("%02x", valor & 255));
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static class Credito implements Serializable {
        private final String id;
        private final LocalDate data;
        private final BigDecimal valor;
        private final String descricao;
        private final String finalConta;

        Credito(String id, LocalDate data, BigDecimal valor, String descricao, String finalConta) {
            this.id = id;
            this.data = data;
            this.valor = valor;
            this.descricao = descricao;
            this.finalConta = finalConta;
        }

        public String getId() { return id; }
        public LocalDate getData() { return data; }
        public String getDia() { return data.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")); }
        public BigDecimal getValor() { return valor; }
        public String getDescricao() { return descricao; }
        public String getFinalConta() { return finalConta; }
    }
}
