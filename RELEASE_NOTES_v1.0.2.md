# Arcadia 8 v1.0.2

Esta versão adiciona a integração com RetroAchievements e reúne melhorias na biblioteca, no menu durante o jogo e na estabilidade da compilação Android.

## Novidades

- Integração local do `rcheevos` v12.5.0 com LibretroDroid 0.14.0 para NES, Game Boy Advance e Super Nintendo.
- Login no RetroAchievements, identificação de ROMs, carregamento de conjuntos, progresso e lista de conquistas durante o jogo.
- Token de sessão protegido com AES-GCM pelo Android Keystore; a senha não é persistida.
- Modo Casual habilitado. Hardcore permanece desativado para manter a compatibilidade com salvamentos automáticos, savestates e retomada.
- Opção Conquistas no menu do jogador e indicador OSD implementado para eventos de desbloqueio.
- Menu do jogador com rolagem para telas menores.
- Ajustes de espaçamento, alinhamento e proporções da biblioteca, com melhor distribuição das prateleiras e área de destaque.
- LibretroDroid integrado como código-fonte local, com suporte ao mapa de memória necessário ao runtime de conquistas.
- Limpeza de avisos de configuração/recursos Android e atualização da documentação técnica.

## Validação

- `assembleDebug`, `testDebugUnitTest` e `lintDebug` executados localmente com sucesso; Lint sem erros. Permanecem avisos não bloqueantes no app e no módulo LibretroDroid.
- APK instalado e aberto no Samsung Galaxy A01 (Android 12) e na TCL 43S615 (Android 11).
- Metroid Fusion (GBA) identificado no A01 e 44 conquistas carregadas.
- Super Mario World (SNES) identificado no A01 e 174 conquistas carregadas.
- Lista de conquistas e progresso exibidos na TCL 43S615.
- Persistência do login após reabrir o aplicativo confirmada.
- Testes de NES, controles Bluetooth/USB, savestates e reconexão confirmados no histórico de validação do projeto.

## Limitação conhecida

O callback de desbloqueio e a notificação OSD estão implementados, mas não foi realizado um desbloqueio legítimo durante a validação desta versão. Portanto, a apresentação ponta a ponta da notificação após um desbloqueio real ainda precisa de teste. O modo Hardcore não é suportado nesta configuração.

## Distribuição e assinatura

O workflow de publicação gera e anexa um APK Android de depuração (`debug`), assinado com uma chave efêmera de CI. Não é um APK de distribuição assinado com uma chave privada permanente. Para atualizar uma instalação existente, a assinatura precisa ser compatível; uma assinatura diferente pode exigir desinstalação e causar perda dos dados privados. Faça backup dos salvamentos antes de trocar a assinatura.

O Arcadia 8 não distribui ROMs. Utilize somente jogos obtidos legalmente.