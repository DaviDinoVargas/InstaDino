package br.com.instadino.desktop.desinstalacao;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Remove o programa chamando o desinstalador padrão do Windows (msiexec) sobre o produto instalado.
 *
 * <p>O msiexec não consegue apagar os arquivos enquanto este próprio desinstalador (e a Java que o executa) os mantém
 * abertos. Por isso um pequeno roteiro {@code .cmd} espera alguns segundos, já com este processo encerrado, e só então
 * chama o msiexec. O roteiro é gerado aqui, com o código do produto validado como GUID, e se apaga ao terminar. O
 * resultado fica em {@code %TEMP%\instadino-desinstalacao.log} e o código de saída em {@code instadino-desinstalacao.codigo}.
 */
public final class ExecutorDeRemocao implements RemovedorDoPrograma {

    static final String NOME_DO_LOG = "instadino-desinstalacao.log";
    static final String NOME_DO_CODIGO = "instadino-desinstalacao.codigo";

    /** Texto do roteiro. Só ASCII, sem nada vindo do usuário além do GUID validado. */
    static String conteudoDoRoteiro(String raizDoSistema, String codigoDoProduto, boolean silencioso) {
        if (codigoDoProduto == null || !LocalizadorDoProduto.GUID.matcher(codigoDoProduto).matches()) {
            throw new IllegalArgumentException("Código de produto inválido.");
        }
        if (raizDoSistema == null || !raizDoSistema.matches("[A-Za-z]:\\\\[A-Za-z0-9 _.()\\\\-]+")) {
            throw new IllegalArgumentException("Pasta do sistema inválida.");
        }
        String modo = silencioso ? "/qn" : "/qb";
        return String.join("\r\n",
                "@echo off",
                "ping -n 4 127.0.0.1 >nul",
                "\"" + raizDoSistema + "\\System32\\msiexec.exe\" /x " + codigoDoProduto + " " + modo + " /norestart /L*v \"%TEMP%\\" + NOME_DO_LOG + "\"",
                // redirecionamento primeiro: "echo 0> arquivo" trataria o 0 como número de canal e gravaria um arquivo vazio
                ">\"%TEMP%\\" + NOME_DO_CODIGO + "\" echo %ERRORLEVEL%",
                "del \"%~f0\"",
                "");
    }

    /** Grava o roteiro e o dispara sem esperar; o chamador deve encerrar logo em seguida. */
    @Override
    public void iniciarRemocaoDoPrograma(String codigoDoProduto, boolean silencioso) throws IOException {
        String raiz = System.getenv("SystemRoot");
        String conteudo = conteudoDoRoteiro(raiz, codigoDoProduto, silencioso);
        Path roteiro = Files.createTempFile("instadino-remocao-", ".cmd");
        Files.writeString(roteiro, conteudo, StandardCharsets.US_ASCII);
        new ProcessBuilder(raiz + "\\System32\\cmd.exe", "/d", "/c", roteiro.toString())
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
    }
}
