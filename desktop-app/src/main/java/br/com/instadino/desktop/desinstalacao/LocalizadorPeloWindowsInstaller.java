package br.com.instadino.desktop.desinstalacao;

import java.io.IOException;
import java.nio.charset.Charset;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Pergunta ao Windows Installer quais produtos têm o código de atualização (UpgradeCode) do InstaDino. O código do
 * produto muda a cada versão, mas o UpgradeCode, fixado no empacotamento ({@code --win-upgrade-uuid}), não: por isso a
 * busca funciona para qualquer versão instalada. A consulta é somente leitura e o comando é fixo.
 */
public final class LocalizadorPeloWindowsInstaller implements LocalizadorDoProduto {

    /** Mesmo valor de {@code --win-upgrade-uuid} em scripts/empacotar-windows.ps1. */
    static final String CODIGO_DE_ATUALIZACAO = "{B7205170-DEF6-4BBA-B5EF-AFAF40836B5A}";

    static final String COMANDO = "$i = New-Object -ComObject WindowsInstaller.Installer; $i.RelatedProducts('" + CODIGO_DE_ATUALIZACAO + "')";

    @Override
    public Optional<String> codigoDoProduto() {
        String sistema = System.getenv("SystemRoot");
        if (sistema == null || sistema.isBlank()) {
            return Optional.empty();
        }
        ProcessBuilder construtor = new ProcessBuilder(sistema + "\\System32\\WindowsPowerShell\\v1.0\\powershell.exe", "-NoProfile",
                "-NonInteractive", "-ExecutionPolicy", "Bypass", "-Command", COMANDO);
        construtor.redirectErrorStream(true);
        try {
            Process p = construtor.start();
            String saida = new String(p.getInputStream().readAllBytes(), Charset.defaultCharset());
            if (!p.waitFor(30, TimeUnit.SECONDS)) {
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
