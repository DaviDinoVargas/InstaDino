package br.com.instadino.desktop.desinstalacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class RegistroEExecutorTest {

    private static final String CHAVE = "HKEY_CURRENT_USER\\Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\";

    private static String saida(String guid, String nome) {
        return "\r\n" + CHAVE + guid + "\r\n    DisplayName    REG_SZ    " + nome + "\r\n\r\nEnd of search: 1 match(es) found.\r\n";
    }

    @Test
    void encontraOCodigoDoProdutoPeloNomeExato() {
        assertThat(LocalizadorDoProduto.analisarSaida(saida("{a1b2c3d4-0000-1111-2222-333344445555}", "InstaDino")))
                .contains("{A1B2C3D4-0000-1111-2222-333344445555}");
    }

    @Test
    void aceitaSaidaComOutrosValoresIguaisAInstaDino() {
        String saida = "\r\n" + CHAVE + "{A1B2C3D4-0000-1111-2222-333344445555}\r\n    Publisher    REG_SZ    InstaDino\r\n    DisplayName    REG_SZ    InstaDino\r\n"
                + "\r\nEnd of search: 2 match(es) found.\r\n";
        assertThat(LocalizadorDoProduto.analisarSaida(saida)).contains("{A1B2C3D4-0000-1111-2222-333344445555}");
    }

    @Test
    void ignoraNomesParecidosEChavesQueNaoSaoGuid() {
        assertThat(LocalizadorDoProduto.analisarSaida(saida("{A1B2C3D4-0000-1111-2222-333344445555}", "InstaDino Pro Backup"))).isEmpty();
        assertThat(LocalizadorDoProduto.analisarSaida(saida("InstaDino", "InstaDino"))).isEmpty();
        assertThat(LocalizadorDoProduto.analisarSaida(saida("{nao-e-guid}", "InstaDino"))).isEmpty();
        assertThat(LocalizadorDoProduto.analisarSaida("")).isEmpty();
        assertThat(LocalizadorDoProduto.analisarSaida(null)).isEmpty();
        assertThat(LocalizadorDoProduto.analisarSaida("ERROR: The system was unable to find the specified registry key or value.")).isEmpty();
    }

    @Test
    void comDoisProdutosNaoAdivinhaQualRemover() {
        String duas = saida("{A1B2C3D4-0000-1111-2222-333344445555}", "InstaDino") + saida("{B1B2C3D4-0000-1111-2222-333344445555}", "InstaDino");
        assertThat(LocalizadorDoProduto.analisarSaida(duas)).isEmpty();
    }

    @Test
    void oRoteiroTemOComandoEsperadoESoAscii() {
        String r = ExecutorDeRemocao.conteudoDoRoteiro("C:\\Windows", "{A1B2C3D4-0000-1111-2222-333344445555}", false);
        assertThat(r).contains("\"C:\\Windows\\System32\\msiexec.exe\" /x {A1B2C3D4-0000-1111-2222-333344445555} /qb /norestart /L*v")
                .contains("ping -n 4 127.0.0.1").contains("del \"%~f0\"");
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
