package br.com.instadino.desktop.desinstalacao;

import java.io.IOException;

/** Inicia a remoção do programa instalado (separado do desinstalador para permitir testes sem o Windows). */
public interface RemovedorDoPrograma {

    /** Dispara a remoção do produto com o código dado e volta sem esperar; o chamador deve encerrar logo em seguida. */
    void iniciarRemocaoDoPrograma(String codigoDoProduto, boolean silencioso) throws IOException;
}
