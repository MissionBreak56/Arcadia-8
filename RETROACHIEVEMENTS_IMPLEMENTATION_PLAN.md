# Plano de integração do RetroAchievements

## Objetivo
Integrar o RetroAchievements ao Arcadia 8 para NES, Game Boy Advance e Super Nintendo, preservando a emulação, os controles e os salvamentos existentes.

## Etapas

1. **Dependências e arquitetura**
   - Fixar versões do `rcheevos` e do LibretroDroid.
   - Compilar o LibretroDroid localmente, em vez de depender de um binário remoto.
   - Registrar licenças, versões e origem das dependências.

2. **Memória e ciclo de emulação**
   - Preservar os descritores `RETRO_ENVIRONMENT_SET_MEMORY_MAPS`.
   - Mapear endereços de NES, GBA e SNES com `rc_libretro_memory_init`.
   - Executar `rc_client_do_frame` uma vez por quadro emulado.
   - Impedir leituras concorrentes da memória durante callbacks de rede.

3. **Conta e comunicação**
   - Criar tela de conexão e autenticação.
   - Usar HTTPS e o `rc_client` oficial para login, sessões e desbloqueios.
   - Guardar token de sessão, nunca senha, usando armazenamento protegido.
   - Tratar timeout, erros, reconexão e fila de desbloqueios pendentes.

4. **Identificação e conquistas**
   - Calcular o hash oficial da ROM com `rcheevos`.
   - Carregar conjuntos oficiais e progresso da conta.
   - Exibir desbloqueios, pontos, indicadores de progresso e avisos.
   - Apresentar lista de conquistas e estado do jogo na interface.

5. **Compatibilidade e integridade**
   - Começar em modo Casual; Hardcore permanecerá desativado.
   - Integrar o estado do RetroAchievements aos eventos de reset e troca de jogo.
   - Tratar carregamento de save state sem atribuir desbloqueios indevidos.
   - Não modificar ROMs nem implementar regras de conquista manualmente.

6. **Validação no Samsung Galaxy A01**
   - Instalar e executar somente no A01 conectado por ADB ao PC.
   - Validar login, identificação, memória, desbloqueio, reconexão e salvamentos.
   - Verificar estabilidade, consumo de memória e desempenho durante a emulação.
   - Registrar logs e resultados; não usar o Poco X6 Pro para estes testes.

## Critérios de conclusão
- Build de depuração sem erros para `armeabi-v7a` e `arm64-v8a`.
- A01 inicia jogos NES, GBA e SNES sem regressões.
- Conta conecta e o runtime identifica uma ROM compatível.
- Conquistas e progresso são processados pelo `rcheevos` oficial.
- Falhas de rede não corrompem saves nem encerram a emulação.
- README e notas de versão documentam requisitos e limitações.

## Estado atual
- [x] Cópia local criada em `Downloads/Arcadia-8`, branch `main`.
- [x] `rcheevos` v12.5.0 obtido e fixado no commit `1433173220a7eaede6a9ed7a18e94117be1821e0`.
- [x] LibretroDroid 0.14.0 integrado como módulo local.
- [x] Runtime nativo de RetroAchievements ligado ao mapa de memória e ao ciclo de quadros dos cores NES, GBA e SNES.
- [x] Login HTTPS, restauração do token protegido, identificação de ROMs, carregamento de conjuntos, lista de conquistas e eventos/estado conectados à interface.
- [x] Samsung Galaxy A01 identificado por ADB: `SM-A015M`, Android 12 / API 31.
- [x] Build Debug ARM64 e ARMv7 concluído; `assembleDebug` e `testDebugUnitTest` retornaram `BUILD SUCCESSFUL`.
- [x] A01: sessão RetroAchievements conectada; Metroid Fusion/GBA identificado e 44 conquistas carregadas; Super Mario World/SNES identificado e 174 conquistas carregadas.
- [x] Menu do jogador adaptado com rolagem para expor a opção Conquistas em telas menores.
- [ ] Validar um novo desbloqueio real e a notificação OSD ponta a ponta (limitação conhecida, não bloqueia a publicação desta versão).
- [x] Validar o core NES em hardware; teste confirmado pelo usuário.
- [x] Testes de reconexão e savestates confirmados pelo usuário.
- [x] Atualizar README e notas de versão para a publicação v1.0.2.
