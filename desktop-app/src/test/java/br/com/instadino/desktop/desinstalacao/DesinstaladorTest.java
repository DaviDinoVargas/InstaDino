package br.com.instadino.desktop.desinstalacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.instadino.desktop.desinstalacao.Desinstalador.Acao;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DesinstaladorTest {

    private static final String GUID = "{A1B2C3D4-0000-1111-2222-333344445555}";

    @TempDir
    Path base;

    private final List<String> mensagens = new ArrayList<>();
    private final List<String> removidos = new ArrayList<>();

    private Path dados() throws IOException {
        Path p = Files.createDirectory(base.resolve("InstaDinoDados"));
        Files.writeString(p.resolve("instadino.db"), "x");
        Files.writeString(p.resolve("chave-do-banco.protegida"), "y");
        return p;
    }

    private Desinstalador criar(Path dados, Optional<String> produto, boolean aberto) {
        RemovedorDoPrograma executor = (codigo, silencioso) -> removidos.add(codigo + (silencioso ? ":silencioso" : ":janela"));
        return new Desinstalador(dados, () -> produto, executor, () -> aberto, mensagens::add);
    }

    @Test
    void manterDadosRemoveSoOProgramaEOsDadosFicam() throws IOException {
        Path d = dados();
        assertThat(criar(d, Optional.of(GUID), false).executar(Acao.PROGRAMA_MANTENDO_DADOS, true)).isEqualTo(Desinstalador.OK);
        assertThat(removidos).containsExactly(GUID + ":silencioso");
        assertThat(d.resolve("instadino.db")).exists();
        assertThat(d.resolve("chave-do-banco.protegida")).exists();
    }

    @Test
    void apagarDadosRemoveDadosEPrograma() throws IOException {
        Path d = dados();
        assertThat(criar(d, Optional.of(GUID), false).executar(Acao.PROGRAMA_E_DADOS, false)).isEqualTo(Desinstalador.OK);
        assertThat(removidos).containsExactly(GUID + ":janela");
        assertThat(d).doesNotExist();
    }

    @Test
    void somenteDadosNaoMexeNoPrograma() throws IOException {
        Path d = dados();
        assertThat(criar(d, Optional.empty(), false).executar(Acao.SOMENTE_DADOS, true)).isEqualTo(Desinstalador.OK);
        assertThat(removidos).isEmpty();
        assertThat(d).doesNotExist();
    }

    @Test
    void comOAplicativoAbertoNadaEAlterado() throws IOException {
        Path d = dados();
        assertThat(criar(d, Optional.of(GUID), true).executar(Acao.PROGRAMA_E_DADOS, true)).isEqualTo(Desinstalador.APLICATIVO_ABERTO);
        assertThat(removidos).isEmpty();
        assertThat(d.resolve("instadino.db")).exists();
        assertThat(mensagens).anyMatch(m -> m.contains("aberto"));
    }

    @Test
    void semInstalacaoEncontradaNaoApagaNada() throws IOException {
        Path d = dados();
        assertThat(criar(d, Optional.empty(), false).executar(Acao.PROGRAMA_E_DADOS, true)).isEqualTo(Desinstalador.NAO_INSTALADO);
        assertThat(d.resolve("instadino.db")).as("sem confirmar o programa, os dados não são tocados").exists();
    }

    @Test
    void pastaDeDadosInvalidaNaoRemoveNemOProgramaNemNada() throws IOException {
        Path outra = Files.createDirectory(base.resolve("Documentos"));
        Files.writeString(outra.resolve("a.txt"), "x");
        assertThat(criar(outra, Optional.of(GUID), false).executar(Acao.PROGRAMA_E_DADOS, true)).isEqualTo(Desinstalador.FALHA);
        assertThat(removidos).as("o programa só é removido depois de os dados serem apagados com sucesso").isEmpty();
        assertThat(outra.resolve("a.txt")).exists();
    }

    @Test
    void argumentosSaoValidados() {
        assertThat(Desinstalador.analisar(new String[0]).acao()).isEmpty();
        var a = Desinstalador.analisar(new String[] {"--silencioso", "--apagar-dados"});
        assertThat(a.acao()).contains(Acao.PROGRAMA_E_DADOS);
        assertThat(a.silencioso()).isTrue();
        assertThat(Desinstalador.analisar(new String[] {"--manter-dados"}).acao()).contains(Acao.PROGRAMA_MANTENDO_DADOS);
        assertThat(Desinstalador.analisar(new String[] {"--somente-dados"}).acao()).contains(Acao.SOMENTE_DADOS);
        assertThatThrownBy(() -> Desinstalador.analisar(new String[] {"--manter-dados", "--apagar-dados"})).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Desinstalador.analisar(new String[] {"--silencioso"})).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Desinstalador.analisar(new String[] {"--formatar-disco"})).isInstanceOf(IllegalArgumentException.class);
    }
}
