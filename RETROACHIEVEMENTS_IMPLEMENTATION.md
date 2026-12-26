# RetroAchievements no Arcadia 8

## Integração local

- `rcheevos` oficial, tag `v12.5.0`, compilado como biblioteca C/C++ estática.
- `LibretroDroid` local, tag `0.14.0`, adaptado para expor o mapa de memória dos cores e executar o runtime de conquistas no ciclo de cada quadro.
- Cores mapeados: FCEUmm/NES, mGBA/Game Boy Advance e Snes9x/Super Nintendo.
- Transporte HTTPS assíncrono por `HttpURLConnection`, com timeouts de conexão/leitura e retorno para o callback oficial do `rc_client`.
- Identificação/hash da ROM e carregamento dos conjuntos feitos pelo `rc_client`/`rcheevos`, sem endpoints de API implementados manualmente.
- Eventos de desbloqueio apresentados no OSD e lista de conquistas acessível no menu durante o jogo.

## Conta e segurança

- Login por nome de usuário e senha no formulário do app; a senha não é gravada nas preferências.
- O token de sessão devolvido pelo serviço é criptografado com AES-GCM usando chave criada e mantida pelo Android Keystore.
- O processo isolado `:player` restaura a sessão a partir do token protegido antes de carregar o core.
- O token pode ser apagado pela opção de desconectar.

## Regras de jogo

- Modo Casual fixado. Hardcore fica desativado explicitamente porque o Arcadia 8 atualmente usa salvamento automático, savestates e retomada de estado; não anunciar compatibilidade Hardcore.
- Salvamento SRAM e savestates do Arcadia 8 permanecem existentes. A integração não deve desativá-los no modo Casual.
- ROMs de teste são fornecidas pelo usuário e não são copiadas para `third_party` nem incluídas no APK.

## Verificação no Samsung Galaxy A01

- Dispositivo: Samsung SM-A015M, Android 12. APK Debug atualizado instalado por ADB com sucesso.
- `assembleDebug` e `testDebugUnitTest`: `BUILD SUCCESSFUL`. Não há casos de teste unitário cadastrados no projeto; a validação funcional foi feita no aparelho.
- GBA: `Metroid Fusion (BR).gba` iniciou pelo núcleo mGBA. O rcheevos recebeu o mapa de memória (`console=5`, 3 regiões, 360.448 bytes), identificou a ROM e carregou 44 conquistas.
- SNES: `Super Mario World (USA) (PT-BR).sfc` iniciou pelo núcleo Snes9x. O rcheevos recebeu o mapa de memória (`console=3`, 3 regiões, 657.408 bytes), identificou a ROM e carregou 174 conquistas.
- Conta: a sessão existente foi restaurada do token protegido; a interface mostrou `Conectado` e `Login realizado com sucesso`. A senha não foi solicitada nem exibida durante este teste.
- Menu: o item Conquistas foi testado no A01. O menu foi envolvido em rolagem para tornar todas as opções acessíveis em telas menores.
- Logs recentes: nenhuma exceção fatal ou falha de carregamento nativo correspondente encontrada.
- Limite do teste: a identificação, a recuperação das listas, o login e a persistência da sessão foram validados. O callback de desbloqueio/OSD está implementado, mas não foi provocado um novo desbloqueio legítimo durante a sessão; portanto, a notificação ainda não tem comprovação prática ponta a ponta.
- Hardcore permanece desativado. O conjunto exibe o aviso oficial de que conquistas Hardcore não podem ser obtidas com este emulador.
- Limpeza concluída no A01: removidos XML/PNG de diagnóstico, cópias temporárias das ROMs em Downloads e APK temporário antigo. As ROMs importadas e os saves internos foram preservados. Os 28 arquivos locais de diagnóstico também foram removidos.
- A validação ponta a ponta do OSD após um desbloqueio real permanece como teste pendente conhecido; não deve ser descrita como validada.

## Dependências adicionadas

As fontes de `rcheevos` e `LibretroDroid` estão em `third_party/`, com os respetivos arquivos de licença preservados. Nenhum programa novo foi instalado no Windows para esta etapa; foi usado o Android SDK/NDK e o Gradle já disponíveis.