# Cliente e launcher

## Cliente

Repositório original `A:/dev/drynor/drynor-client-v2`, JDK 19. Fonte revista/commitada/enviada à main; guia `A:/dev/drynor/DOCS/RELEASE_CLIENT.md`. Manter versões separadas de cliente, launcher e conteúdo do servidor. Não confundir o JDK 26 do servidor com o JDK 19 do aplicativo.

`release.ps1` faz testes/build local, JAR com nativos/licenças, Windows com runtime, inventário, hashes, manifests e release em rascunho. Não substituir assets de uma versão publicada, reutilizar versão ou alterar `latest` antes do teste. Preservar os formatos legado e Windows e launcher mínimo correto. Endereço padrão de produção é `lobby.drynor.com`, worlds vindos do lobby devem apontar para o destino atual.

Usar `release.ps1 -Run` para abrir o **pacote final** e pedir ao usuário login, jogo, alteração e retorno ao lobby; não usar Computer Use. Se servidores/cache também mudaram, instalar e validar estes antes de publicar o cliente, respeitando o shutdown do usuário. Confirmação de uma versão anterior não valida a versão atual.

Após aprovação do pacote e autorização de publicação, `release.ps1 -Publish`. Verificar GitHub release não draft/latest e ambos os manifests públicos, SHA/tamanho e inventário iguais aos validados. Pedir/abrir launcher instalado para conferir download/troca/execução quando necessário, distinguindo manifests publicados de atualização completa no PC. Não inferir sucesso do launcher só de seu processo aberto.

## Launcher

`A:/dev/drynor/drynor-launcher`, Electron/TypeScript; ler seu AGENTS. Validar `npm ci`, typecheck/test/build. Preparar/verificar runtime e hook beforePack antes de empacotar. Fluxo de package inclui electron-builder; `npm run release` usa `--publish always`, portanto não é um comando neutro de build. Empacotar inicialmente com publicação desativada, conferir configuração de draft do provedor, anexar artefatos e só publicar após teste/autorização.

Manter HTTPS, hash, `.part`, validação de tamanho/schema e troca atômica. Nunca apagar o cliente ativo para iniciar download. Runtime nativo e fallback legado devem corresponder ao manifest; updater do launcher é electron-updater, não uma substituição manual do executável em uso.

Validar instalação/atualização de versão anterior, download do cliente, execução e recuperação de falha segundo o impacto; teste visual pelo usuário. Windows sem code signing foi autorizado, preservar avisos normais do sistema; macOS continua dependendo de assinatura/notarização requeridas. Não criar certificados ou contornar checagem por não haver credencial.

Manter só cliente ativo/anterior no armazenamento gerenciado pelo launcher. A limpeza de artefatos locais da release obedece a referência de retenção; releases históricas públicas não são lixo para apagar automaticamente.
