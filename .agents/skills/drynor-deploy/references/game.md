# World, lobby, core/CS2 e cache

## Preparar com produção online

1. Comparar commits em execução e fonte; calcular dependências de core, gamevals, CS2, cache e cliente. Mudança em core exige consumidores compatíveis, não deploy fictício de um serviço chamado core.
2. Build no Windows com JDK 26 e Gradle do checkout original, serial entre composites. World: `test shadowJar`; lobby: `test installDist`. JDK 19 é somente cliente. Fixture Mongo/SQL descartável, nunca URI/segredos de produção. Remover container **e volumes anônimos próprios de fixture** no finally; verificar label/ID antes de `rm -v`.
3. Empacotar em JRE Linux usando Docker Desktop Linux/amd64, com commit do servidor/core e fonte controlada do gameplay. Unix launcher do installDist precisa de LF/permissões. Verificar libs nativas, recursos e compatibilidade Linux. Não afirmar que bytecode compilado no Windows já passou no runtime Linux.
4. Artefato de gameplay vem de Git; excluir configuração local, contas, backups, env e spawns alterados em execução. Na promoção, sincronizar somente o conjunto revisado e versionado, não extrair tar indiscriminadamente sobre `world/data`.
5. Proteger pelo menos `worldConfig.json`, configurações persistentes do GE/mapa, `addedSpawns.json`, saves e bindings de conteúdo instalados separadamente: casas/piscinas, Zulrah, Inferno, pets/equipamento e outros. Inspecionar o delta da release e o histórico do deploy anterior; esta lista não autoriza sobrescrever outros arquivos.
6. Testar com rede e bancos isolados, sem chave real de entrega/publicação ou acesso a filas reais. Linux smoke não pode reutilizar mounts de cache/dados ativos em escrita. Dados privados não entram em fixture. Comprovar cache compatível sem repack automático.
7. Transferir/load da imagem enquanto o jogo segue online. Registrar a imagem anterior e verificar conteúdo/plataforma. Não executar o script histórico `drynor-core/deploy/deploy.sh` nem `/home/neto/drynor-rsps/deploy.sh`: contêm stop e build remoto.

`deploy/Build-ServerImages.ps1` e `Dockerfile.prebuilt.*` são trabalhos preparatórios do PC. Na criação desta skill só o pré-check havia sido validado; o script constrói ambos os servidores e sua fixture originalmente não removia volumes anônimos. Revisar/versionar receitas, corrigir cleanup e validar end-to-end antes de tratá-lo como pipeline aprovado. Usar apenas os alvos efetivos; não adotar scripts não commitados por conveniência.

## A pausa pertence ao usuário

Comunicar a release pronta e os serviços que precisam ser encerrados. Deploy de lobby ou cache compartilhado normalmente exige janela coordenada do world e lobby; confirmar o impacto real de todas as instâncias. World isolado não autoriza parar lobby por conveniência.

O shutdown deve drenar jogadores e concluir gravações. Políticas Docker podem reiniciar automaticamente após saída limpa. Orientar o usuário a incluir no procedimento a suspensão temporária desse reinício/parada dos containers após o shutdown, usando o mecanismo de manutenção revisado. Não mudar políticas persistentes nem enviar sinais de parada escondidos enquanto espera. Se o jogo voltar, comunicar o estado e aguardar novo encerramento efetivo.

Depois de o usuário confirmar e mandar continuar:

- Reconsultar IDs/estado dos processos e containers, presença, recibo/log de conclusão de saves e flush. Não inferir gravação só de código de saída 0/143 ou players=0.
- Janela vale para o bundle preparado e as unidades informadas. Se outro deploy mudou imagem/cache/schema, ou a fonte entrou no payload, refazer a validação e avisar a mudança de plano.
- Fazer backup consistente do que vai ser alterado com a versão mais recente dos saves. Backup completo dos bancos é necessário quando a mudança altera schema/dados/identidade ou na migração; patch de código não justifica exportar contas indiscriminadamente para o PC. Manter backups privados, conferir restauração quando necessária e registrar retenção.
- Para cache, respeitar a política atual: Git da fonte e hashes dos arquivos runtime; não gerar outra cópia completa do cache a cada ajuste. Consumidores locais e remotos do cache alterado devem estar parados antes da troca.

## Ativar e validar

Usar Compose atual completo, projeto e env existentes; override revisado fixa imagem por release/digest. Executar somente serviços necessários, `up -d --no-deps --no-build <serviço>` **apenas com os alvos já parados**. Mongo não participa de deploy de binário. Aplicar permissões/arquivos de gameplay selecionados, preservar orçamento de memória e URLs privadas e restaurar a política de restart registrada quando a nova versão estiver pronta.

Conferir `/ready`, autenticado `/api/worlds`, world HTTP `/api/players`, portas, callback/social interno, registro e cache, leituras mínimas de contas sem imprimir perfis. Confirmar sem OOM/restarts, chaves e escopo main; Hub não pode ficar com flags de ensaio. Não criar pedidos, DC, bonds ou Premier para “testar” produção.

Pedir ao usuário login → jogo → Hub → retorno ao lobby → logout/reentrada conforme o risco. Registrar confirmação e só publicar cliente compatível depois do teste final previsto no guia de releases. Se a alteração não toca cliente, não gerar release dele automaticamente.

Se a nova instância estiver ativa e houver falha, não matá-la para voltar rápido: reportar o problema e solicitar o shutdown programado para a recuperação. Se já estiver parada e a janela/rollback estiverem autorizados, aplicar o binário anterior compatível. Nunca restaurar banco/save antigo depois de escritas novas; tratar migração reversa separadamente.
