package br.com.instadino.desktop.desinstalacao;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Apaga os dados locais do InstaDino (banco cifrado, chave e arquivos auxiliares) de uma pasta de dados.
 *
 * <p>Só remove arquivos que o próprio aplicativo cria, reconhecidos por nome. Qualquer outro arquivo na pasta é
 * mantido e informado, e a pasta só é removida se ficar vazia: assim uma variável {@code INSTADINO_DADOS} apontando
 * para uma pasta compartilhada nunca causa a perda de arquivos que não são nossos. Não segue links simbólicos nem
 * junções. Como o banco é cifrado e a chave é apagada junto, o conteúdo não é recuperável depois da remoção.
 */
public final class RemovedorDeDados {

    /** Nomes dos arquivos que o aplicativo cria na pasta de dados. */
    private static final List<Pattern> ARQUIVOS_NOSSOS = List.of(
            Pattern.compile("instadino\\.db(-wal|-shm|-journal)?(\\.antes(-wal|-shm|-journal)?)?"),
            Pattern.compile("chave-do-banco\\.protegida(\\.tmp)?"),
            Pattern.compile("dispositivo\\.id"),
            Pattern.compile("conta-comercial\\.cache(\\.tmp)?"),
            Pattern.compile("copia\\.db(-wal|-shm|-journal)?"),
            Pattern.compile("(chave|conta|restauracao|backup)-.*\\.(tmp|parcial)"));

    private static final List<String> MARCADORES = List.of("instadino.db", "chave-do-banco.protegida");

    public record Resultado(int arquivosRemovidos, boolean pastaRemovida, List<String> mantidos) {
        public Resultado {
            mantidos = List.copyOf(mantidos);
        }
    }

    private RemovedorDeDados() {
    }

    /** Verdadeiro se a pasta existe e tem algo do InstaDino. */
    public static boolean temDados(Path pasta) {
        if (pasta == null || !Files.isDirectory(pasta, LinkOption.NOFOLLOW_LINKS)) {
            return false;
        }
        try (DirectoryStream<Path> itens = Files.newDirectoryStream(pasta)) {
            for (Path item : itens) {
                if (ehNosso(nome(item))) {
                    return true;
                }
            }
        } catch (IOException e) {
            return false;
        }
        return false;
    }

    /** Soma o tamanho dos arquivos do InstaDino na pasta (para mostrar ao usuário antes de apagar). */
    public static long tamanhoEmBytes(Path pasta) {
        long total = 0;
        if (pasta == null || !Files.isDirectory(pasta, LinkOption.NOFOLLOW_LINKS)) {
            return 0;
        }
        try (DirectoryStream<Path> itens = Files.newDirectoryStream(pasta)) {
            for (Path item : itens) {
                if (ehNosso(nome(item)) && Files.isRegularFile(item, LinkOption.NOFOLLOW_LINKS)) {
                    total += Files.size(item);
                }
            }
        } catch (IOException e) {
            return total;
        }
        return total;
    }

    /**
     * @throws IllegalArgumentException se a pasta não puder ser uma pasta de dados do InstaDino (raiz do disco, link
     *         simbólico, ou uma pasta com arquivos que não são nossos e sem nenhum marcador do aplicativo)
     */
    public static Resultado remover(Path pasta) throws IOException {
        Path alvo = validar(pasta);
        if (!Files.exists(alvo, LinkOption.NOFOLLOW_LINKS)) {
            return new Resultado(0, false, List.of());
        }
        int removidos = 0;
        List<String> mantidos = new ArrayList<>();
        try (DirectoryStream<Path> itens = Files.newDirectoryStream(alvo)) {
            for (Path item : itens) {
                String nomeDoItem = nome(item);
                if (ehNosso(nomeDoItem) && !Files.isDirectory(item, LinkOption.NOFOLLOW_LINKS)) {
                    Files.delete(item); // se for um link, apaga o link e nunca o destino
                    removidos++;
                } else {
                    mantidos.add(nomeDoItem);
                }
            }
        }
        boolean pastaRemovida = false;
        if (mantidos.isEmpty()) {
            Files.delete(alvo);
            pastaRemovida = true;
        }
        return new Resultado(removidos, pastaRemovida, mantidos);
    }

    static Path validar(Path pasta) {
        if (pasta == null) {
            throw new IllegalArgumentException("Pasta de dados não informada.");
        }
        Path absoluto = pasta.toAbsolutePath().normalize();
        if (absoluto.getParent() == null || absoluto.getNameCount() < 2) {
            throw new IllegalArgumentException("Recusado: a pasta de dados não pode ser a raiz do disco.");
        }
        Path casa = Path.of(System.getProperty("user.home", "")).toAbsolutePath().normalize();
        if (absoluto.equals(casa) || casa.startsWith(absoluto)) {
            throw new IllegalArgumentException("Recusado: a pasta de dados não pode ser a pasta pessoal nem uma pasta acima dela.");
        }
        if (Files.isSymbolicLink(absoluto)) {
            throw new IllegalArgumentException("Recusado: a pasta de dados é um link simbólico.");
        }
        if (Files.exists(absoluto, LinkOption.NOFOLLOW_LINKS)) {
            if (!Files.isDirectory(absoluto, LinkOption.NOFOLLOW_LINKS)) {
                throw new IllegalArgumentException("Recusado: o caminho informado não é uma pasta.");
            }
            if (!temMarcadorOuEstaVazia(absoluto)) {
                throw new IllegalArgumentException("Recusado: a pasta não tem os arquivos do InstaDino (banco ou chave).");
            }
        }
        return absoluto;
    }

    private static boolean temMarcadorOuEstaVazia(Path pasta) {
        try (DirectoryStream<Path> itens = Files.newDirectoryStream(pasta)) {
            boolean vazia = true;
            for (Path item : itens) {
                vazia = false;
                if (MARCADORES.contains(nome(item))) {
                    return true;
                }
            }
            return vazia;
        } catch (IOException e) {
            return false;
        }
    }

    private static String nome(Path caminho) {
        Path nome = caminho.getFileName();
        return nome == null ? "" : nome.toString();
    }

    static boolean ehNosso(String nome) {
        return ARQUIVOS_NOSSOS.stream().anyMatch(p -> p.matcher(nome).matches());
    }
}
