package br.com.instadino.desktop.desinstalacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RemovedorDeDadosTest {

    @TempDir
    Path base;

    private Path pastaDeDados() throws IOException {
        Path p = Files.createDirectory(base.resolve("InstaDinoDados"));
        for (String nome : new String[] {"instadino.db", "instadino.db-wal", "instadino.db-shm", "instadino.db.antes", "chave-do-banco.protegida",
            "dispositivo.id", "conta-comercial.cache", "backup-123.parcial"}) {
            Files.writeString(p.resolve(nome), "x");
        }
        return p;
    }

    @Test
    void apagaTodosOsArquivosDoAplicativoERemoveAPastaVazia() throws IOException {
        Path p = pastaDeDados();
        var r = RemovedorDeDados.remover(p);
        assertThat(r.arquivosRemovidos()).isEqualTo(8);
        assertThat(r.pastaRemovida()).isTrue();
        assertThat(r.mantidos()).isEmpty();
        assertThat(p).doesNotExist();
    }

    @Test
    void arquivosQueNaoSaoDoAplicativoSaoMantidosEAPastaTambem() throws IOException {
        Path p = pastaDeDados();
        Files.writeString(p.resolve("minhas-notas.txt"), "importante");
        Files.createDirectory(p.resolve("fotos"));
        var r = RemovedorDeDados.remover(p);
        assertThat(r.pastaRemovida()).isFalse();
        assertThat(r.mantidos()).containsExactlyInAnyOrder("minhas-notas.txt", "fotos");
        assertThat(p.resolve("minhas-notas.txt")).exists();
        assertThat(p.resolve("instadino.db")).doesNotExist();
    }

    @Test
    void pastaInexistenteNaoEErro() throws IOException {
        var r = RemovedorDeDados.remover(base.resolve("nao-existe"));
        assertThat(r.arquivosRemovidos()).isZero();
        assertThat(r.pastaRemovida()).isFalse();
    }

    @Test
    void recusaPastaSemMarcadorDoAplicativo() throws IOException {
        Path outra = Files.createDirectory(base.resolve("Documentos"));
        Files.writeString(outra.resolve("contrato.pdf"), "x");
        assertThatThrownBy(() -> RemovedorDeDados.remover(outra)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("não tem os arquivos");
        assertThat(outra.resolve("contrato.pdf")).exists();
    }

    @Test
    void recusaRaizPastaPessoalEPastasAcimaDela() {
        assertThatThrownBy(() -> RemovedorDeDados.remover(Path.of("/"))).isInstanceOf(IllegalArgumentException.class);
        Path casa = Path.of(System.getProperty("user.home")).toAbsolutePath();
        assertThatThrownBy(() -> RemovedorDeDados.remover(casa)).isInstanceOf(IllegalArgumentException.class);
        if (casa.getParent() != null && casa.getParent().getParent() != null) {
            assertThatThrownBy(() -> RemovedorDeDados.remover(casa.getParent())).isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> RemovedorDeDados.remover(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void naoSegueLinkSimbolicoNemApagaODestino() throws IOException {
        Path alvoReal = pastaDeDados();
        Path link = base.resolve("atalho");
        try {
            Files.createSymbolicLink(link, alvoReal);
        } catch (UnsupportedOperationException | IOException e) {
            return; // sistema sem links simbólicos
        }
        assertThatThrownBy(() -> RemovedorDeDados.remover(link)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("link simbólico");
        assertThat(alvoReal.resolve("instadino.db")).exists();
    }

    @Test
    void linkDentroDaPastaComNomeDoAplicativoApagaSoOLinkNuncaODestino() throws IOException {
        Path p = pastaDeDados();
        Path fora = Files.createDirectory(base.resolve("fora"));
        Files.writeString(fora.resolve("segredo.txt"), "nao apagar");
        try {
            Files.delete(p.resolve("dispositivo.id"));
            Files.createSymbolicLink(p.resolve("dispositivo.id"), fora.resolve("segredo.txt"));
        } catch (UnsupportedOperationException | IOException e) {
            return;
        }
        RemovedorDeDados.remover(p);
        assertThat(fora.resolve("segredo.txt")).exists().hasContent("nao apagar");
    }

    @Test
    void temDadosETamanhoConsideramSoOsArquivosDoAplicativo() throws IOException {
        Path p = pastaDeDados();
        Files.writeString(p.resolve("outro.txt"), "123456789");
        assertThat(RemovedorDeDados.temDados(p)).isTrue();
        assertThat(RemovedorDeDados.tamanhoEmBytes(p)).isEqualTo(8L); // 8 arquivos de 1 byte; o outro não conta
        assertThat(RemovedorDeDados.temDados(base.resolve("nada"))).isFalse();
        Path vazia = Files.createDirectory(base.resolve("vazia"));
        assertThat(RemovedorDeDados.temDados(vazia)).isFalse();
    }

    @Test
    void pastaVaziaPodeSerRemovida() throws IOException {
        Path vazia = Files.createDirectory(base.resolve("vazia"));
        var r = RemovedorDeDados.remover(vazia);
        assertThat(r.pastaRemovida()).isTrue();
    }
}
