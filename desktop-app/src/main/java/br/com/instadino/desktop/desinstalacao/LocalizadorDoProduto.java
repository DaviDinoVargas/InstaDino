package br.com.instadino.desktop.desinstalacao;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Descobre o código do produto (GUID) com que o instalador MSI registrou o InstaDino para este usuário. */
public interface LocalizadorDoProduto {

    Pattern GUID = Pattern.compile("\\{[0-9A-Fa-f]{8}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{12}\\}");

    Optional<String> codigoDoProduto();

    /**
     * Interpreta a saída de {@code reg query HKCU\...\Uninstall /s /f InstaDino /d /e}: cada chave de
     * produto aparece em uma linha {@code HKEY_CURRENT_USER\...\Uninstall\{GUID}} seguida dos valores cujo dado é exatamente "InstaDino" (DisplayName, Publisher...). Só vale
     * uma chave cujo nome é um GUID e cujo DisplayName é exatamente "InstaDino"; havendo mais de uma, nenhuma é
     * escolhida (não se adivinha qual remover).
     */
    static Optional<String> analisarSaida(String saida) {
        if (saida == null) {
            return Optional.empty();
        }
        String chaveAtual = null;
        java.util.Set<String> encontrados = new java.util.LinkedHashSet<>();
        for (String linha : saida.split("\\R")) {
            String texto = linha.strip();
            if (texto.regionMatches(true, 0, "HKEY_", 0, 5)) {
                Matcher m = GUID.matcher(texto.substring(texto.lastIndexOf('\\') + 1));
                chaveAtual = m.matches() ? m.group() : null;
            } else if (chaveAtual != null && texto.startsWith("DisplayName")) {
                String[] partes = texto.split("\\s{2,}|\\t", 3);
                if (partes.length == 3 && partes[2].strip().equals("InstaDino")) {
                    encontrados.add(chaveAtual.toUpperCase(java.util.Locale.ROOT));
                }
            }
        }
        return encontrados.size() == 1 ? Optional.of(encontrados.iterator().next()) : Optional.empty();
    }
}
