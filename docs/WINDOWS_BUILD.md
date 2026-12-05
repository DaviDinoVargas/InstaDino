# Build e empacotamento para Windows

## Requisitos

Windows 10/11 x64, JDK 21 (com `jpackage` e `jdeps`), Maven 3.9+. Para gerar MSI/EXE: WiX Toolset 3.x. Para assinar: certificado de assinatura de código (fora do repositório).

## Comandos

```powershell
mvn -B verify                                   # testes completos
scripts\empacotar-windows.ps1                   # app-image + ZIP + SHA256SUMS.txt (em dist\)
scripts\empacotar-windows.ps1 -Tipo msi         # instalador MSI por usuário (WiX)
scripts\empacotar-windows.ps1 -Tipo msi -Assinar  # exige INSTADINO_CERT_PFX e INSTADINO_CERT_SENHA no ambiente
scripts\testar-pacote-windows.ps1               # teste de fumaça do app empacotado
```

O pacote leva um runtime Java mínimo (montado com `jdeps`/`jlink` pelo `jpackage`), então o usuário **não precisa instalar Java**. `dist/` é ignorado pelo Git.

## O instalador e o desinstalador personalizados

O MSI (`scripts\empacotar-windows.ps1 -Tipo msi`) é por usuário, sem pedir administrador, e oferece: escolha da pasta, escolha dos atalhos (área de trabalho e menu Iniciar), grupo **InstaDino** no menu Iniciar, tela de termos de uso e privacidade (`packaging/windows/licenca.rtf`, texto provisório sem revisão jurídica), ícone próprio (provisório, gerado por `packaging/windows/gerar-icones.py`) e um segundo executável, **Desinstalar InstaDino**, no mesmo grupo do menu.

O desinstalador (`br.com.instadino.desktop.desinstalacao.Desinstalador`) oferece três caminhos: remover o programa mantendo os dados, remover o programa e apagar os dados (pede para digitar APAGAR) ou apagar só os dados. Também funciona por linha de comando: `"Desinstalar InstaDino.exe" --manter-dados | --apagar-dados | --somente-dados [--silencioso]` (códigos de saída: 0 ok, 1 falha, 2 uso inválido, 3 aplicativo aberto, 4 cancelado, 5 instalação não encontrada). A desinstalação padrão do Windows (Configurações > Aplicativos) continua existindo e mantém os dados.

Como ele age: (1) recusa se o InstaDino estiver aberto; (2) apaga os dados só se a pasta tiver os arquivos do aplicativo e só os arquivos que o aplicativo cria (nada de raiz do disco, pasta pessoal, links simbólicos ou arquivos de terceiros); (3) acha o produto instalado pelo UpgradeCode fixo, via Windows Installer; (4) grava um roteiro `.cmd` com o código do produto validado como GUID, encerra, e o roteiro chama o `msiexec /x` depois de alguns segundos, para não esbarrar nos arquivos que o próprio desinstalador mantinha abertos. O resultado fica em `%TEMP%\instadino-desinstalacao.log` e `.codigo`.

## O que o CI do GitHub (workflow “Windows”) verifica de fato

Em `windows-latest`, a cada push:

1. `mvn verify` completo — inclui o teste real da DPAPI, a análise estática e os testes de interface;
2. geração do app-image e do ZIP com SHA-256;
3. **teste de fumaça**: o aplicativo empacotado inicia, permanece vivo, cria o banco **cifrado** (sem o cabeçalho `SQLite format 3`) e a chave com a assinatura de blob da **DPAPI** (`01 00 00 00 D0 8C 9D DF`);
4. job do instalador (`scripts\testar-instalador-windows.ps1`): instala o MSI em silêncio, confere os atalhos do menu Iniciar (programa e desinstalador) e o produto no Windows Installer, e roda sete cenários: recusa com o aplicativo aberto, argumentos inválidos, apagar só os dados, manter os dados, apagar programa e dados, e a desinstalação padrão do Windows que preserva os dados.

Os artefatos publicados chamam-se `…-NAO-ASSINADO`.

## O que NÃO está verificado

- **Assinatura de código**: o caminho `-Assinar` (signtool) existe, mas **nunca foi executado** — não há certificado. Sem assinatura o Windows mostra aviso de editor desconhecido/SmartScreen. Não distribua como versão final.
- O desinstalador **com a janela** (a escolha por cliques e a confirmação digitada) não é exercitado na CI, que só roda a linha de comando; a janela foi testada apenas no código de decisão, não em tela.
- Instalação em máquina limpa de usuário (Windows 10 e 11 reais, antivírus, contas sem privilégio). O CI usa uma imagem de servidor do GitHub.
- **Atualização sobre versão anterior** (o MSI usa um `--win-upgrade-uuid` fixo para permitir upgrade, mas isso não foi testado) e instalação para todos os usuários.
- Ícone próprio do aplicativo (ainda não há arte final; usa o ícone padrão do `jpackage`).
- Desempenho e comportamento com exportações reais grandes.

## Instalação, atualização e desinstalação

- Instalação **por usuário** em `%LOCALAPPDATA%\InstaDino` (não exige administrador).
- Dados do usuário em `%LOCALAPPDATA%\InstaDinoDados` (banco cifrado, chave protegida por DPAPI, cache da conta). **Ficam fora da pasta do programa**, então desinstalar não apaga os dados (verificado no CI). Para remover tudo use “Excluir todos os dados locais” na tela de Segurança do aplicativo antes de desinstalar.
- **Não há atualização automática.** Um atualizador automático é um canal de distribuição de código e só será adicionado junto com um canal assinado e verificável. Por ora, baixe o novo instalador e instale por cima.

## Segredos de assinatura

`INSTADINO_CERT_PFX` (caminho do `.pfx`) e `INSTADINO_CERT_SENHA` existem **apenas** no ambiente do processo de release. Nunca são lidos de arquivos do repositório nem registrados em log.
