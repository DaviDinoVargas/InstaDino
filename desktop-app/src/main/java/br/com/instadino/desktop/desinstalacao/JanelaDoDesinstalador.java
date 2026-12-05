package br.com.instadino.desktop.desinstalacao;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.nio.file.Path;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Janela de escolha do desinstalador (Swing, com o visual nativo do Windows). Não usa JavaFX para abrir rápido e não depender dele. */
final class JanelaDoDesinstalador {

    private static final String TITULO = "Desinstalar o InstaDino";

    private JanelaDoDesinstalador() {
    }

    /** Mostra a janela e executa a escolha. Devolve o código de saída do desinstalador. */
    static int abrir(Path dados, LocalizadorDoProduto localizador, RemovedorDoPrograma executor) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // segue com o visual padrão
        }
        int[] codigo = {Desinstalador.CANCELADO};
        try {
            SwingUtilities.invokeAndWait(() -> codigo[0] = mostrar(dados, localizador, executor));
        } catch (java.lang.reflect.InvocationTargetException e) {
            return Desinstalador.FALHA;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Desinstalador.FALHA;
        }
        return codigo[0];
    }

    private static int mostrar(Path dados, LocalizadorDoProduto localizador, RemovedorDoPrograma executor) {
        boolean temDados = RemovedorDeDados.temDados(dados);
        JRadioButton manter = opcao("Remover o programa e manter meus dados",
                "Recomendado. Seus dados continuam neste computador e voltam a ser usados se você instalar de novo.");
        JRadioButton tudo = opcao("Remover o programa e apagar todos os meus dados",
                "Apaga o banco local e a chave. Não há como recuperar depois, a menos que você tenha um backup.");
        JRadioButton dadosApenas = opcao("Apagar somente os meus dados e manter o programa",
                "O programa continua instalado e volta ao estado inicial na próxima abertura.");
        manter.setSelected(true);
        tudo.setEnabled(temDados);
        dadosApenas.setEnabled(temDados);
        ButtonGroup grupo = new ButtonGroup();
        grupo.add(manter);
        grupo.add(tudo);
        grupo.add(dadosApenas);

        JPanel opcoes = new JPanel();
        opcoes.setLayout(new javax.swing.BoxLayout(opcoes, javax.swing.BoxLayout.Y_AXIS));
        opcoes.add(manter);
        opcoes.add(javax.swing.Box.createVerticalStrut(8));
        opcoes.add(tudo);
        opcoes.add(javax.swing.Box.createVerticalStrut(8));
        opcoes.add(dadosApenas);

        String onde = temDados
                ? "Seus dados estão em " + dados + " (" + tamanho(RemovedorDeDados.tamanhoEmBytes(dados)) + ")."
                : "Não há dados do InstaDino neste computador.";
        JLabel cabecalho = new JLabel("<html><b>O que você quer fazer?</b><br><span style='color:gray'>" + escapar(onde) + "</span></html>");
        cabecalho.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
        JPanel painel = new JPanel(new BorderLayout());
        painel.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        painel.add(cabecalho, BorderLayout.NORTH);
        painel.add(opcoes, BorderLayout.CENTER);
        painel.setPreferredSize(new Dimension(520, 250));

        int resposta = JOptionPane.showOptionDialog(null, painel, TITULO, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null,
                new Object[] {"Continuar", "Cancelar"}, "Cancelar");
        if (resposta != 0) {
            return Desinstalador.CANCELADO;
        }
        Desinstalador.Acao acao = tudo.isSelected() ? Desinstalador.Acao.PROGRAMA_E_DADOS
                : dadosApenas.isSelected() ? Desinstalador.Acao.SOMENTE_DADOS : Desinstalador.Acao.PROGRAMA_MANTENDO_DADOS;
        if (acao.apagaDados() && !confirmarApagamento()) {
            return Desinstalador.CANCELADO;
        }
        Desinstalador d = new Desinstalador(dados, localizador, executor, Desinstalador::aplicativoEstaAberto,
                texto -> JOptionPane.showMessageDialog(null, texto, TITULO, JOptionPane.INFORMATION_MESSAGE));
        return d.executar(acao, false);
    }

    private static boolean confirmarApagamento() {
        JTextField campo = new JTextField(12);
        JPanel painel = new JPanel(new BorderLayout(0, 8));
        painel.add(new JLabel("<html>Isto apaga seus dados do InstaDino <b>de forma definitiva</b>.<br>Para confirmar, digite APAGAR:</html>"), BorderLayout.NORTH);
        painel.add(campo, BorderLayout.CENTER);
        int r = JOptionPane.showConfirmDialog(null, painel, "Confirmar apagamento", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        return r == JOptionPane.OK_OPTION && "APAGAR".equals(campo.getText().strip());
    }

    private static JRadioButton opcao(String titulo, String descricao) {
        JRadioButton b = new JRadioButton("<html><b>" + escapar(titulo) + "</b><br><span style='color:gray'>" + escapar(descricao) + "</span></html>");
        b.setAlignmentX(0f);
        return b;
    }

    private static String tamanho(long bytes) {
        if (bytes < 1024 * 1024) {
            return String.format(Locale.forLanguageTag("pt-BR"), "%.1f KB", bytes / 1024.0);
        }
        return String.format(Locale.forLanguageTag("pt-BR"), "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private static String escapar(String texto) {
        return texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
