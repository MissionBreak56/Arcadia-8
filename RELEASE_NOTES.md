# Histórico de versões do Arcadia 8

## v1.0.5

### Edição de jogos

- Menu de ações na biblioteca com acesso a jogar, favoritos, informações e edição pelo controle remoto ou gamepad.
- Editor integrado para nome, ano, desenvolvedora, gênero, sinopse e capa, com restauração dos dados automáticos.
- Capas locais e por HTTPS, prévia e seleção de miniaturas.
- Personalizações associadas à ROM e incluídas na exportação e restauração de backups.

### Capas e sinopses

- Busca de capas nos catálogos Libretro, Wikipedia e Romhack Plaza, com imagens editoriais do Omega Metroid para títulos relacionados.
- Busca de ROM hacks por semelhança de nome, com sugestões identificadas do jogo-base e suporte a alguns nomes alternativos.
- Tela para pesquisar, ler, consultar a fonte e escolher entre sinopses encontradas na Wikipedia em português, inglês, espanhol, francês e italiano, além de descrições de hacks.
- Busca automática de enredo ampliada para diferentes títulos de seções e idiomas.

### Interface e manutenção

- Padronização visual do editor e das telas de busca, com navegação por controle e gamepad.
- Remoção do campo de jogadores do editor.
- Histórico de versões consolidado neste arquivo e remoção dos documentos de planejamento antigos do RetroAchievements.
- Ajustes no backup e na aplicação dos dados personalizados, com testes unitários adicionais.

### Validação

- Compilação Release, testes unitários e Android Lint.
- Busca e edição verificadas na TV TCL com Super Metroid X-Fusion e Super Mario World. Resultados dependem da disponibilidade dos serviços externos.

### Atualização

- O APK Release usa a chave de assinatura permanente. Faça backup dos saves antes de trocar instalações assinadas com outra chave.
- Imagens editoriais são identificadas na busca e podem diferir da capa oficial do hack.

## v1.0.4

### Correções

- Backup de saves com seleção interna em televisores cujo seletor de documentos não funciona.
- Nesses aparelhos, os ZIPs são exportados para `Downloads/Arcadia8` no Android 10 ou superior. A restauração também aceita ZIPs transferidos para essa pasta quando o armazenamento permite acesso.
- Em versões antigas do Android, o fallback usa a pasta de downloads específica do aplicativo.

### Validação

- Na TCL Android 11 de 32 bits, Metroid Fusion e Super Mario World iniciaram e responderam aos comandos enviados por ADB.
- Exportação e restauração de oito arquivos de teste, incluindo um ZIP transferido, concluídas na TCL.
- Compilação Release e testes unitários locais concluídos. O teste na TV usou um identificador isolado.

### Atualização

Faça backup dos saves e guarde as ROMs antes de trocar uma instalação assinada com outra chave. O Android pode exigir desinstalação para trocar a assinatura.

## v1.0.3

Esta versão reúne as configurações em uma tela, melhora a interface e adiciona backup de saves.

### Novidades

- Tela de Configurações com acesso a controles, backup, busca de capas e RetroAchievements.
- Exportação e restauração de saves de bateria, estados e miniaturas em ZIP.
- Slots com data e miniatura quando disponível, além de confirmação ao sobrescrever.
- Tipografia, cores, botões e foco visual padronizados nas telas.
- Biblioteca adaptada a telas menores e explorador com ações organizadas.
- APK Release assinado com certificado permanente e verificado pelo GitHub Actions.

### Atualização

A versão anterior foi distribuída com assinatura debug. O Android pode exigir a desinstalação antes de instalar esta versão Release. Faça backup dos saves antes de desinstalar e restaure-os após instalar, quando possível. Guarde as ROMs separadamente.

### Validação

- Compilação Release, testes unitários e Android Lint.
- Navegação, backup e restauração verificados no Samsung Galaxy A01.
- Metroid Fusion e Super Mario World executados no A01.

O Arcadia 8 não distribui ROMs.

## v1.0.2

Esta versão adiciona a integração com RetroAchievements e reúne melhorias na biblioteca, no menu durante o jogo e na estabilidade da compilação Android.

### Novidades

- Integração local do `rcheevos` v12.5.0 com LibretroDroid 0.14.0 para NES, Game Boy Advance e Super Nintendo.
- Login no RetroAchievements, identificação de ROMs, carregamento de conjuntos, progresso e lista de conquistas durante o jogo.
- Token de sessão protegido com AES-GCM pelo Android Keystore; a senha não é persistida.
- Modo Casual habilitado. Hardcore permanece desativado para manter a compatibilidade com salvamentos automáticos, savestates e retomada.
- Opção Conquistas no menu do jogador e indicador OSD implementado para eventos de desbloqueio.
- Menu do jogador com rolagem para telas menores.
- Ajustes de espaçamento, alinhamento e proporções da biblioteca, com melhor distribuição das prateleiras e área de destaque.
- LibretroDroid integrado como código-fonte local, com suporte ao mapa de memória necessário ao runtime de conquistas.
- Limpeza de avisos de configuração/recursos Android e atualização da documentação técnica.

### Validação

- `assembleDebug`, `testDebugUnitTest` e `lintDebug` executados localmente com sucesso; Lint sem erros. Permanecem avisos não bloqueantes no app e no módulo LibretroDroid.
- APK instalado e aberto no Samsung Galaxy A01 (Android 12) e na TCL 43S615 (Android 11).
- Metroid Fusion (GBA) identificado no A01 e 44 conquistas carregadas.
- Super Mario World (SNES) identificado no A01 e 174 conquistas carregadas.
- Lista de conquistas e progresso exibidos na TCL 43S615.
- Persistência do login após reabrir o aplicativo confirmada.
- Testes de NES, controles Bluetooth/USB, savestates e reconexão confirmados no histórico de validação do projeto.

### Limitação conhecida

O callback de desbloqueio e a notificação OSD estão implementados, mas não foi realizado um desbloqueio legítimo durante a validação desta versão. Portanto, a apresentação ponta a ponta da notificação após um desbloqueio real ainda precisa de teste. O modo Hardcore não é suportado nesta configuração.

### Distribuição e assinatura

O workflow de publicação gera e anexa um APK Android de depuração (`debug`), assinado com uma chave efêmera de CI. Não é um APK de distribuição assinado com uma chave privada permanente. Para atualizar uma instalação existente, a assinatura precisa ser compatível; uma assinatura diferente pode exigir desinstalação e causar perda dos dados privados. Faça backup dos salvamentos antes de trocar a assinatura.

O Arcadia 8 não distribui ROMs. Utilize somente jogos obtidos legalmente.

## v1.0.1

Esta versão reúne correções de estabilidade, integridade de ROMs, salvamentos e controles. O APK anexado é de depuração e está assinado com uma chave de debug.

### Destaques

- Biblioteca e emulação de NES, Game Boy Advance e Super Nintendo com núcleos Libretro.
- Importação de ROMs individuais e ZIP com limites de tamanho, quantidade de entradas e proteção contra caminhos indevidos.
- Verificação SHA-256 antes e depois da cópia para detectar arquivos de origem alterados ou cópias incompletas.
- Cache de fingerprints de ROMs com revalidação periódica e descarte de registros inválidos.
- Salvamentos com gravação atômica e recuperação de backups após interrupções.
- Entrada de controles isolada por dispositivo, liberação de teclas ao desconectar e recuperação de portas ao retornar do segundo plano.
- Perfis de controles separados por console, rótulos em português e botões de menu reservados.

### Validação

- Compilação local concluída no Windows com Java 17.
- 7 testes unitários aprovados.
- Android Lint concluído com zero erros e uma advertência de recurso não utilizado.
- Instalação por ADB sem fio na TCL Smart TV com Android 11 e ARM32.
- Metroid Fusion (GBA) e Super Mario World (SNES) foram reconhecidos e iniciados.
- Menu, salvamento no slot 1, carregamento do estado e retorno à biblioteca foram verificados.
- Controles Bluetooth e USB já foram testados pelo usuário e confirmados como funcionais.

A reprodução de jogos NES ainda precisa de validação manual em hardware.

### ROMs e direitos autorais

O Arcadia 8 não fornece nem distribui ROMs. Utilize somente cópias de jogos que você possui legalmente, respeitando a legislação aplicável. O projeto não apoia nem promove pirataria.

### Instalação e assinatura

O APK desta publicação é uma compilação de depuração (debug), não uma compilação de lançamento assinada com uma chave de distribuição. Uma versão instalada com outra chave de assinatura pode precisar ser desinstalada antes desta instalação; isso remove os dados privados do aplicativo. Faça cópia dos salvamentos antes de trocar de assinatura.

## v0.1.0

First release of Retro, an open source NES game browser and player for Android TV, made for low end TVs
(32 bit ARM, 1 GB RAM, OpenGL ES 2.0).

### What is in it

- Library with a hero area and Continue, NES and Favourites shelves.
- Free homebrew catalog: each game is downloaded from its author's own link and checked against the
  catalog's SHA-256 before it is stored.
- Your own `.nes` files from `/sdcard/Roms/NES/`.
- Built in player (LibretroDroid with the fceumm core): save states, battery saves and an automatic save when
  you leave a game.
- Module card for the tv-vibehack launcher: label "Retro", caption "NES games", accent `#E8A33D`.
- All downloads use HTTPS; cleartext traffic is not allowed.

Requires Android 8.0 (API 26) or newer. Native code for `armeabi-v7a` and `arm64-v8a`.

### Download and verify

File: `retro-release.apk`

| | |
| --- | --- |
| APK SHA-256 | `a3bcf445e1062d9e905b1d21b347236a6831e9ace6bfa1e76f9d154acf2d9db8` |
| Signer #1 certificate SHA-256 digest | `0202281bb726dbc12b82622dee50a278656128a82204db3cf055f8f5c006e405` |
| Signer certificate DN | `CN=Retro, O=tv-vibehack-retro` |

```sh
shasum -a 256 retro-release.apk
apksigner verify -print-certs retro-release.apk
```

Both values must match the table. Every release of Retro is signed with the same key.

### Installing

```sh
adb install retro-release.apk
```

If an earlier build signed with the debug key is installed, uninstall it first (`adb uninstall
io.github.udhaykumarbala.retro`): Android refuses an update signed with a different key. Save states and
downloaded games of that build are removed with it.
