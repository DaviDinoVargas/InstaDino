package br.com.instadino.desktop.desinstalacao;

import br.com.instadino.desktop.util.DiretorioDeDados;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/**
 * Desinstalador do InstaDino, instalado ao lado do programa e acessível pelo menu Iniciar. Oferece três caminhos:
 * remover só o programa (os dados ficam), remover o programa e os dados, ou apagar só os dados.
 *
 * <p>Sem argumentos abre a janela de escolha. Com {@code --manter-dados}, {@code --apagar-dados} ou
 * {@code --somente-dados} age direto, sem perguntar (para scripts e testes); {@code --silencioso} esconde a janela de
 * andamento do msiexec. Códigos de saída: 0 concluído, 1 falha, 2 uso inválido, 3 o InstaDino está aberto, 4 cancelado,
 * 5 instalação não encontrada.
 */
public final class Desinstalador {

    public static final int OK = 0;
    public static final int FALHA = 1;
    public static final int USO_INVALIDO = 2;
    public static final int APLICATIVO_ABERTO = 3;
    public static final int CANCELADO = 4;
    public static final int NAO_INSTALADO = 5;

    public enum Acao {
        PROGRAMA_MANTENDO_DADOS, PROGRAMA_E_DADOS, SOMENTE_DADOS;

        boolean removePrograma() {
            return this != SOMENTE_DADOS;
        }

        boolean apagaDados() {
            return this != PROGRAMA_MANTENDO_DADOS;
        }
    }

    /** Argumentos da linha de comando já validados. */
    record Argumentos(Optional<Acao> acao, boolean silencioso) {
    }

    /** Onde as mensagens para o usuário vão (janela ou saída de texto). */
    public interface Saida {
        void informar(String texto);
    }

    private final Path pastaDeDados;
    private final LocalizadorDoProduto localizador;
    private final RemovedorDoPrograma executor;
    private final BooleanSupplier aplicativoAberto;
    private final Saida saida;

    public Desinstalador(Path pastaDeDados, LocalizadorDoProduto localizador, RemovedorDoPrograma executor, BooleanSupplier aplicativoAberto, Saida saida) {
        this.pastaDeDados = pastaDeDados;
        this.localizador = localizador;
        this.executor = executor;
        this.aplicativoAberto = aplicativoAberto;
        this.saida = saida;
    }

    static Argumentos analisar(String[] args) {
        Optional<Acao> acao = Optional.empty();
        boolean silencioso = false;
        for (String a : args) {
            switch (a) {
                case "--silencioso" -> silencioso = true;
                case "--manter-dados", "--apagar-dados", "--somente-dados" -> {
                    if (acao.isPresent()) {
                        throw new IllegalArgumentException("Informe apenas uma das opções: --manter-dados, --apagar-dados ou --somente-dados.");
                    }
                    acao = Optional.of(switch (a) {
                        case "--manter-dados" -> Acao.PROGRAMA_MANTENDO_DADOS;
                        case "--apagar-dados" -> Acao.PROGRAMA_E_DADOS;
                        default -> Acao.SOMENTE_DADOS;
                    });
                }
                default -> throw new IllegalArgumentException("Argumento desconhecido: " + a);
            }
        }
        if (silencioso && acao.isEmpty()) {
            throw new IllegalArgumentException("--silencioso exige --manter-dados, --apagar-dados ou --somente-dados.");
        }
        return new Argumentos(acao, silencioso);
    }

    /** Executa a ação escolhida. Devolve um dos códigos de saída. */
    public int executar(Acao acao, boolean silencioso) {
        if (aplicativoAberto.getAsBoolean()) {
            saida.informar("O InstaDino está aberto. Feche o aplicativo e tente de novo.");
            return APLICATIVO_ABERTO;
        }
        Optional<String> produto = Optional.empty();
        if (acao.removePrograma()) {
            produto = localizador.codigoDoProduto();
            if (produto.isEmpty()) {
                saida.informar("Não encontrei uma instalação do InstaDino feita pelo instalador neste usuário. Se você usa a versão em ZIP, "
                        + "basta apagar a pasta do programa. Nada foi alterado.");
                return NAO_INSTALADO;
            }
        }
        if (acao.apagaDados()) {
            try {
                RemovedorDeDados.Resultado r = RemovedorDeDados.remover(pastaDeDados);
                String detalhe = r.arquivosRemovidos() == 0 ? "Não havia dados a remover." : r.arquivosRemovidos() + " arquivo(s) de dados removido(s).";
                if (!r.mantidos().isEmpty()) {
                    detalhe += " A pasta foi mantida porque contém outros arquivos que não são do InstaDino: " + String.join(", ", r.mantidos()) + ".";
                }
                saida.informar(detalhe);
            } catch (IllegalArgumentException | java.io.IOException e) {
                saida.informar("Não foi possível apagar os dados: " + e.getMessage() + " Nada mais foi alterado.");
                return FALHA;
            }
        }
        if (produto.isPresent()) {
            try {
                executor.iniciarRemocaoDoPrograma(produto.get(), silencioso);
            } catch (java.io.IOException | IllegalArgumentException e) {
                saida.informar("Não foi possível iniciar a remoção do programa: " + e.getMessage());
                return FALHA;
            }
            saida.informar(acao == Acao.PROGRAMA_E_DADOS
                    ? "Os dados foram apagados e o programa será removido em instantes."
                    : "O programa será removido em instantes. Seus dados foram mantidos em " + pastaDeDados + ".");
        }
        return OK;
    }

    /** Mensagens da execução sem janela: saída padrão e um arquivo em %TEMP% (o lançador do Windows não tem console). */
    static void registrarEmArquivo(String texto) {
        System.out.println(texto);
        try {
            java.nio.file.Files.writeString(Path.of(System.getProperty("java.io.tmpdir"), "instadino-desinstalador.log"),
                    java.time.OffsetDateTime.now() + " " + texto + System.lineSeparator(), java.nio.charset.StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (java.io.IOException e) {
            // sem o arquivo de registro a ação continua; o código de saída já informa o resultado
        }
    }

    static boolean aplicativoEstaAberto() {
        return ProcessHandle.allProcesses().anyMatch(p -> p.info().command()
                .map(c -> c.toLowerCase(java.util.Locale.ROOT).endsWith("\\instadino.exe")).orElse(false));
    }

    public static void main(String[] args) {
        Argumentos argumentos;
        try {
            argumentos = analisar(args);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(USO_INVALIDO);
            return;
        }
        Path dados = DiretorioDeDados.padrao();
        if (argumentos.acao().isPresent()) {
            Desinstalador d = new Desinstalador(dados, new LocalizadorPeloWindowsInstaller(), new ExecutorDeRemocao(), Desinstalador::aplicativoEstaAberto,
                    Desinstalador::registrarEmArquivo);
            System.exit(d.executar(argumentos.acao().get(), argumentos.silencioso()));
            return;
        }
        System.exit(JanelaDoDesinstalador.abrir(dados, new LocalizadorPeloWindowsInstaller(), new ExecutorDeRemocao()));
    }
}
