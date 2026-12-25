# Arcadia 8 v1.0.1 — pré-lançamento

Esta versão reúne correções de estabilidade, integridade de ROMs, salvamentos e controles. O APK anexado é de depuração e está assinado com uma chave de debug.

## Destaques

- Biblioteca e emulação de NES, Game Boy Advance e Super Nintendo com núcleos Libretro.
- Importação de ROMs individuais e ZIP com limites de tamanho, quantidade de entradas e proteção contra caminhos indevidos.
- Verificação SHA-256 antes e depois da cópia para detectar arquivos de origem alterados ou cópias incompletas.
- Cache de fingerprints de ROMs com revalidação periódica e descarte de registros inválidos.
- Salvamentos com gravação atômica e recuperação de backups após interrupções.
- Entrada de controles isolada por dispositivo, liberação de teclas ao desconectar e recuperação de portas ao retornar do segundo plano.
- Perfis de controles separados por console, rótulos em português e botões de menu reservados.

## Validação

- Compilação local concluída no Windows com Java 17.
- 7 testes unitários aprovados.
- Android Lint concluído com zero erros e uma advertência de recurso não utilizado.
- Instalação por ADB sem fio na TCL Smart TV com Android 11 e ARM32.
- Metroid Fusion (GBA) e Super Mario World (SNES) foram reconhecidos e iniciados.
- Menu, salvamento no slot 1, carregamento do estado e retorno à biblioteca foram verificados.
- Controles Bluetooth e USB já foram testados pelo usuário e confirmados como funcionais.

A reprodução de jogos NES ainda precisa de validação manual em hardware.

## ROMs e direitos autorais

O Arcadia 8 não fornece nem distribui ROMs. Utilize somente cópias de jogos que você possui legalmente, respeitando a legislação aplicável. O projeto não apoia nem promove pirataria.

## Instalação e assinatura

O APK desta publicação é uma compilação de depuração (debug), não uma compilação de lançamento assinada com uma chave de distribuição. Uma versão instalada com outra chave de assinatura pode precisar ser desinstalada antes desta instalação; isso remove os dados privados do aplicativo. Faça cópia dos salvamentos antes de trocar de assinatura.
