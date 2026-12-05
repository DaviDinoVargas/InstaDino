# Processo de release

> Estado atual: o fluxo de lançamento existe (`.github/workflows/lancamento.yml`). Enquanto os portões 5 a 8 e 11 abaixo estiverem abertos, as releases saem **somente como pré-lançamento (não assinado)**, com os avisos nas notas de versão. Uma versão **final** exige todos os portões.

## Portões obrigatórios (todos)

| # | Portão | Situação em 2026-10-28 |
|---|---|---|
| 1 | Suíte completa verde no Linux e no Windows (CI) | atendido no commit atual; análise estática (SpotBugs) incluída |
| 2 | Avaliação de Segurança 3 sem achados críticos/altos abertos (`security/FINAL_SECURITY_AUDIT.md`) | **atendido** (2026-10-28) |
| 3 | Auditoria de vulnerabilidades das dependências executada e tratada (R14/V-11) | **atendido** na CI (OSV), com 2 exceções datadas até 2026-12-15; reexecutar no commit de release |
| 4 | Verificação de segredos no índice e no histórico limpa | atendido no commit atual |
| 5 | Chave de produção de licenças gerada em ambiente controlado e a pública embutida (`docs/LICENSING.md`) | **pendente** |
| 6 | Instalador **assinado** e assinatura verificada com `signtool verify /pa` | **pendente** (sem certificado) |
| 7 | Teste manual em Windows 10 e 11 limpos: instalar, importar, atualizar, desinstalar | **pendente** |
| 8 | Revisão jurídica de licenças (`THIRD_PARTY.md`), termos e política de privacidade | pendente |
| 9 | SBOM (CycloneDX) gerado e anexado | gerado pela CI; anexar à release |
| 10 | Notas de versão e `SHA256SUMS.txt` publicados com o instalador | pendente |

## Pagamentos reais

Permanecem **desabilitados**. Mudar `PAYMENTS_MODE` para produção exige, por escrito neste repositório: provedor escolhido com documentação oficial lida, adaptador implementado e revisado, testes no modo de teste do provedor, webhook em TLS, e **aprovação explícita do responsável pelo produto** registrada em um commit dedicado. Ver `payments/PROVIDER_DECISION.md`.

## Passos

1. Congelar `main` no commit candidato; confirmar portões 1–4 (CI verde em Linux, Windows, OSV e segredos).
2. Escrever as notas de versão em `docs/lancamentos/vX.Y.Z.md` (com o que **não** está pronto) e commitar em `main`.
3. Disparar o fluxo "Lançamento" de um destes dois jeitos: (a) criar a tag anotada `vX.Y.Z` (mensagem em português) a partir de `main` e enviá-la (`git tag -a vX.Y.Z && git push origin vX.Y.Z`); ou (b) no GitHub, **Actions > Lançamento > Run workflow**, na branch `main`, informando `X.Y.Z` — a release cria a tag. O fluxo "Lançamento" valida que a tag está em `main` e coincide com a versão do POM, roda a suíte completa e os testes do instalador e do desinstalador no Windows, gera MSI e ZIP, **atesta a procedência** (`actions/attest-build-provenance`), gera o SBOM e o `SHA256SUMS.txt`, e cria a release como **pré-lançamento**.
4. Para uma versão final, no ambiente de release (com o certificado), rodar `scripts\empacotar-windows.ps1 -Tipo msi -Assinar` e `signtool verify /pa`, e só então publicar sem a marca de pré-lançamento.
5. Fazer o teste manual do portão 7 e registrar o resultado no `security/REMEDIATION_REPORT.md`.

Verificação por quem baixa: `Get-FileHash` contra o `SHA256SUMS.txt` e `gh attestation verify <arquivo> --repo DaviDinoVargas/InstaDino`.

## Regras

- Nada é publicado a partir de `desenvolvimento`.
- Segredos de assinatura e de produção nunca entram no repositório.
- Se um portão falhar, o release é adiado; portões não são removidos para cumprir prazo.
