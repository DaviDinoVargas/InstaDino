package br.com.instadino.desktop;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Iniciar programas externos é uma superfície de risco: no aplicativo, só o desinstalador faz isso (reg.exe, cmd.exe e
 * msiexec.exe, com argumentos fixos e o código de produto validado). Verificado nas classes compiladas.
 */
class ProcessosExternosTest {

    private static final String PERMITIDO = "br/com/instadino/desktop/desinstalacao/";
    private static final Pattern PROIBIDO = Pattern.compile("java/lang/ProcessBuilder|java/lang/Runtime(?![A-Za-z])|java/awt/Desktop(?![A-Za-z])");

    @Test
    void soODesinstaladorIniciaProgramasExternos() throws IOException {
        Path classes = Path.of("target", "classes");
        assertThat(classes).isDirectory();
        try (Stream<Path> arquivos = Files.walk(classes)) {
            List<String> violacoes = arquivos.filter(p -> p.toString().endsWith(".class"))
                    .filter(p -> !p.toString().replace('\\', '/').contains(PERMITIDO))
                    .filter(ProcessosExternosTest::referenciaProibido).map(Path::toString).toList();
            assertThat(violacoes).as("classes que iniciam processos fora do desinstalador").isEmpty();
        }
    }

    @Test
    void oDesinstaladorRealmenteUsaProcessBuilderEntaoOTesteEstaVendoAsClasses() throws IOException {
        try (Stream<Path> arquivos = Files.walk(Path.of("target", "classes", "br", "com", "instadino", "desktop", "desinstalacao"))) {
            assertThat(arquivos.filter(p -> p.toString().endsWith(".class")).anyMatch(ProcessosExternosTest::referenciaProibido)).isTrue();
        }
    }

    private static boolean referenciaProibido(Path classe) {
        try {
            String texto = new String(Files.readAllBytes(classe), StandardCharsets.ISO_8859_1);
            return PROIBIDO.matcher(texto).find();
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível ler " + classe, e);
        }
    }
}
