package br.com.instadino.desktop.desinstalacao;

import java.io.IOException;
import java.nio.charset.Charset;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/** Consulta o registro do Windows (somente leitura) com o utilitário {@code reg.exe} do sistema. */
public final class LocalizadorNoRegistro implements LocalizadorDoProduto {

    private static final String CHAVE = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall";

    @Override
    public Optional<String> codigoDoProduto() {
        String sistema = System.getenv("SystemRoot");
        if (sistema == null || sistema.isBlank()) {
            return Optional.empty();
        }
        ProcessBuilder construtor = new ProcessBuilder(sistema + "\\System32\\reg.exe", "query", CHAVE, "/s", "/f", "InstaDino", "/d", "/e");
        construtor.redirectErrorStream(true);
        try {
            Process p = construtor.start();
            String saida = new String(p.getInputStream().readAllBytes(), Charset.defaultCharset());
            if (!p.waitFor(15, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return Optional.empty();
            }
            return LocalizadorDoProduto.analisarSaida(saida);
        } catch (IOException e) {
            return Optional.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }
}
