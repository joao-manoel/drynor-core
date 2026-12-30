# Git, artefatos, manutenção e retenção

## Proveniência e armazenamento

- Antes de build: verificar `git status`, diff, branch, upstream e inputs reais. Commit/push somente arquivos da tarefa, sem `git add .`. Main deve conter os commits aprovados antes da release pública. Na Vercel o push para a branch de produção é uma publicação automática prevista; confirmar branch/ambiente e preparar dependências antes dele.
- Identificar todos os repositórios que entram no pacote, commits completos, lockfiles, receita de build e plataforma. Não introduzir fonte local não commitada usando `COPY .`. Contexto temporário de empacotamento pode ser um payload de `git archive` dentro de build, sem `.git`, edição ou uso como segundo projeto; nunca clone/worktree.
- Pasta por release dentro de `build/deploy/<release>` do dono, ou diretório gerenciado equivalente já existente; evidências pequenas e sem segredos em `DOCS/deploy/<release>`. Não espalhar scripts avulsos, dumps, cópias de projeto e arquivos finais na raiz, Desktop, Downloads ou pasta da conversa. Nesta skill não fazer uma limpeza retroativa de arquivos antigos do usuário.
- Tag imutável legível com componente/release/commit, labels Git/core e SHA-256 de arquivos. Sem `latest` como identidade do payload. Verificar arquitetura/ABI e ter rollback pronto antes da janela. Configuração de ambiente é metadado separado, nunca credenciais em manifest, labels, Git ou logs.
- Envio padrão de imagens: `docker image save` local, SHA-256, transferência SSH binária para `.part`, verificação remota, rename e `docker image load`. Registry só se já autorizado/configurado, com digest fixo; não introduzir um serviço pago/registry novo para contornar o fluxo.
- Docker de versões/stores diferentes pode reportar IDs distintos ao importar. Validar archive SHA, plataforma, configuração e todas as camadas RootFS em memória, registrando somente hashes/labels seguros. Divergência real bloqueia; tag igual não prova identidade. Não aceitar divergência apenas porque “deve ser o Docker”.

## Manifest e guard offline — bundles locais de VPS/desktop

Este contrato não é exigido de site/auth/dashboard com build Git na Vercel: neles registrar commit, deployment ID/URL, ambiente, status e resultado dos checks. Para bundles locais, JSON mínimo (valores são ilustrativos, não prova de teste):

```json
{
  "schemaVersion": 1,
  "releaseId": "world-20261230-abcdef12",
  "components": ["world"],
  "target": "dedicated-game",
  "sources": [{"name": "world", "commit": "0123456789012345678901234567890123456789", "buildInputsClean": true, "remoteRefVerified": true}],
  "build": {"location": "pc", "testsPassed": true, "platform": "linux/amd64", "targetPlatform": "linux/amd64", "linuxSmokePassed": true},
  "artifacts": [{"path": "images.tar.gz", "bytes": 123, "sha256": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"}],
  "stagingVerified": true,
  "gameServices": [{"name": "drynor-game-world-1", "role": "world"}]
}
```

O manifesto fica junto aos artefatos selados. Paths relativos, sem `..`, drives, symlinks ou arquivos fora da pasta. Hash/tamanho reais, não dados ilustrativos. A validação de source/remote é feita pelo operador com Git e registrada; o helper não interroga o Git nem autentica a evidência. Manifests/artefatos podem conter metadados operacionais, nunca env, banco ou segredo.

`verify` confere payload. Antes de ativar, `gate` exige staging conferido. Para world, exige ao menos o world; para lobby/cache, exige janela coordenada de world e lobby por padrão. Incluir outras instâncias afetadas no plano. Só reduzir uma janela coordenada após revisão explícita de compatibilidade e atualização do mecanismo, não retirando serviços do JSON para passar no guard.

Após a resposta do usuário, consultar os serviços por interfaces de leitura e gerar JSON separado:

```json
{
  "releaseId": "world-20261230-abcdef12",
  "target": "dedicated-game",
  "manifestSha256": "sha256-do-arquivo-manifest-exato",
  "observedAt": "2026-12-30T23:00:00Z",
  "services": [{"name": "drynor-game-world-1", "running": false, "players": 0, "savesVerified": true}]
}
```

Executar `python scripts/release_guard.py gate --manifest <manifest> --shutdown <evidencia> --user-continued` somente com consentimento explícito da retomada. Evidência deve vir de leitura real, ter no máximo 5 minutos e continuar válida no instante de mutação. Adquirir o lock da janela e verificar novamente os IDs/estado imediatamente antes de aplicar: um check local separado não elimina corrida/TOCTOU nem constitui lock remoto. Nenhum teste da skill usa produção.

API/site/etc sem impacto no jogo não precisam desse consentimento adicional de shutdown, mas continuam exigindo deploy autorizado e artefatos conferidos. Não criar uma pausa artificial para cada passo reversível.

## Retenção e limpeza delimitada

- Registrar o que a execução criou: diretórios temporários, arquivos de transferência, fixtures, volumes de teste, imagens/tags e logs. Usar `TemporaryDirectory`/finally para fixtures locais, sempre com label/ID da release. Não remover recursos que não pertencem à execução.
- Antes de preparar: medir espaço para build, imagem carregada, arquivo transferido, estado ativo/anterior e backup necessário. Se insuficiente, limpar somente temporários comprovadamente próprios ou parar o preparo; não interromper produção nem usar prune global para caber.
- Após sucesso, manter **ativa e uma anterior validada** para artefatos gerenciados, junto dos manifests/notas pequenos. Um rascunho em teste ou artefato usado por um processo não é elegível. Artefato maior adicional só com finalidade concreta/registro; não manter cópias repetidas “por segurança”.
- Após load/hashes/probes e preservação do rollback, remover arquivo `.part`, upload concluído e contexto intermediário próprios quando deixarem de ser necessários. Em falha, preservar evidência limitada e bundle do retry, sem criar nova sequência de pastas por tentativa; limpeza final após diagnóstico/cancelamento.
- Backups de bancos/saves, cache histórico, releases públicas do GitHub e diretórios antigos do usuário **não entram** na regra automática de duas versões. Aplicar sua política própria e autorização; nunca apagá-los por idade/tamanho presumidos. Redigir payloads privados quando expirar a retenção aprovada, sem publicá-los em DOCS.
- Antes de remover imagem, provar que nenhum container ativo/parado, release corrente, rollback ou outro projeto a referencia. Remover tags/arquivos específicos; não `docker system prune -a`, `volume prune`, `git clean` ou apagar toda pasta build/node_modules para um resultado cosmético. Preservar caches reutilizáveis; medir e gerenciar separadamente se crescerem.
- No Windows, resolver caminhos absolutos e reparse points, comprovar que todo alvo está dentro do diretório gerenciado da release e usar uma única shell com `-LiteralPath`. Nunca montar strings de cmd para exclusão. Em Linux, o mesmo limite se aplica a tar/rsync/links: sem traversal, symlink externo ou `--delete` sobre dados vivos.
- Branches criadas pela tarefa: remover somente após integração comprovada e release encerrada, sem trabalho único pendente; preservar branches/remotos de terceiros. Não remover release pública anterior durante incidente.

## Evidência e recuperação

Relatar separadamente build/testes, upload/transferência, readiness, teste funcional automático, teste do usuário e publicação. HTTP 404, container Up ou código de saída 0 isolado não validam integração. Nunca divulgar dados pessoais, credenciais ou corpos de pagamento para demonstrar resultado.

Guardar imagem/config anterior compatível; migrações precisam da estratégia de dados correspondente. Pausar num erro e avaliar o estado real, sem loop de reinícios. API/serviços podem ser revertidos no escopo autorizado se schema permitir; world/lobby seguem a regra de shutdown do usuário. Após novas escritas, não restaurar snapshot antigo. Preservar compras/recibos para evitar perda ou duplicação.
