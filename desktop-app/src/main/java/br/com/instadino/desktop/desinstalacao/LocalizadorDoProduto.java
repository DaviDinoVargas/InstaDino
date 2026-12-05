package br.com.instadino.desktop.desinstalacao;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Descobre o código do produto (GUID) com que o instalador MSI registrou o InstaDino para este usuário. */
public interface LocalizadorDoProduto {

    Pattern GUID = Pattern.compile("\\{[0-9A-Fa-f]{8}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{12}\\}");

    Optional<String> codigoDoProduto();

    /**
     * Interpreta a saída da consulta ao Windows Installer: um código de produto por linha. Só valem linhas que sejam
     * exatamente um GUID; havendo mais de um produto distinto, nenhum é escolhido (não se adivinha qual remover).
     */
    static Optional<String> analisarSaida(String saida) {
        if (saida == null) {
            return Optional.empty();
        }
        Set<String> encontrados = new LinkedHashSet<>();
        for (String linha : saida.split("\\R")) {
            Matcher m = GUID.matcher(linha.strip());
            if (m.matches()) {
                encontrados.add(m.group().toUpperCase(Locale.ROOT));
            }
        }
        return encontrados.size() == 1 ? Optional.of(encontrados.iterator().next()) : Optional.empty();
    }
}
