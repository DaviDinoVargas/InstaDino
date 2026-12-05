package br.com.instadino.desktop.desinstalacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class RegistroEExecutorTest {

    private static final String UM = "{A1B2C3D4-0000-1111-2222-333344445555}";

    @Test
    void encontraOCodigoDoProdutoNaSaidaDoWindowsInstaller() {
        assertThat(LocalizadorDoProduto.analisarSaida(UM.toLowerCase() + "\r\n")).contains(UM);
        assertThat(LocalizadorDoProduto.analisarSaida("\r\n  " + UM + "  \r\n")).contains(UM);
        assertThat(LocalizadorDoProduto.analisarSaida(UM + "\n" + UM)).as("o mesmo produto repetido").contains(UM);
    }

    @Test
    void ignoraTudoQueNaoSejaUmGuidExato() {
        assertThat(LocalizadorDoProduto.analisarSaida("")).isEmpty();
        assertThat(LocalizadorDoProduto.analisarSaida(null)).isEmpty();
        assertThat(LocalizadorDoProduto.analisarSaida("InstaDino")).isEmpty();
        assertThat(LocalizadorDoProduto.analisarSaida("{nao-e-guid}")).isEmpty();
        assertThat(LocalizadorDoProduto.analisarSaida("erro " + UM + " & calc")).isEmpty();
        assertThat(LocalizadorDoProduto.analisarSaida("New-Object : Retrieving the COM class factory failed")).isEmpty();
    }

    @Test
    void comDoisProdutosNaoAdivinhaQualRemover() {
        assertThat(LocalizadorDoProduto.analisarSaida(UM + "\r\n{B1B2C3D4-0000-1111-2222-333344445555}")).isEmpty();
    }

    @Test
    void oCodigoDeAtualizacaoDoLocalizadorEIgualAoDoEmpacotamento() throws Exception {
        String script = java.nio.file.Files.readString(java.nio.file.Path.of("..", "scripts", "empacotar-windows.ps1"), java.nio.charset.StandardCharsets.UTF_8);
        String esperado = LocalizadorPeloWindowsInstaller.CODIGO_DE_ATUALIZACAO.replace("{", "").replace("}", "").toLowerCase();
        assertThat(script.toLowerCase()).contains("'--win-upgrade-uuid', '" + esperado + "'");
        assertThat(LocalizadorPeloWindowsInstaller.COMANDO).contains(LocalizadorPeloWindowsInstaller.CODIGO_DE_ATUALIZACAO);
    }

    @Test
    void oRoteiroTemOComandoEsperadoESoAscii() {
        String r = ExecutorDeRemocao.conteudoDoRoteiro("C:\\Windows", "{A1B2C3D4-0000-1111-2222-333344445555}", false);
        assertThat(r).contains("\"C:\\Windows\\System32\\msiexec.exe\" /x {A1B2C3D4-0000-1111-2222-333344445555} /qb /norestart /L*v")
                .contains("ping -n 4 127.0.0.1").contains("del \"%~f0\"")
                .contains(">\"%TEMP%\\instadino-desinstalacao.codigo\" echo %ERRORLEVEL%").doesNotContain("%ERRORLEVEL%>");
        assertThat(r.chars().allMatch(c -> c < 128)).isTrue();
        assertThat(ExecutorDeRemocao.conteudoDoRoteiro("C:\\Windows", "{A1B2C3D4-0000-1111-2222-333344445555}", true)).contains(" /qn ");
    }

    @Test
    void oRoteiroRecusaQualquerCodigoOuPastaQueNaoSejaOEsperado() {
        for (String ruim : new String[] {"", "{A1B2C3D4-0000-1111-2222-333344445555} & calc", "A1B2C3D4", "{A1B2C3D4-0000-1111-2222-33334444555}", null,
            "{A1B2C3D4-0000-1111-2222-333344445555}\r\ncalc"}) {
            assertThatThrownBy(() -> ExecutorDeRemocao.conteudoDoRoteiro("C:\\Windows", ruim, true)).isInstanceOf(IllegalArgumentException.class);
        }
        for (String ruim : new String[] {null, "", "C:\\Windows & calc", "relativo", "C:\\Windows\"", "\\\\servidor\\share"}) {
            assertThatThrownBy(() -> ExecutorDeRemocao.conteudoDoRoteiro(ruim, "{A1B2C3D4-0000-1111-2222-333344445555}", true))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
