# Arcadia 8 v1.0.4

## Correções

- Backup de saves com seleção interna em televisores cujo seletor de documentos não funciona.
- Nesses aparelhos, os ZIPs são exportados para `Downloads/Arcadia8` no Android 10 ou superior. A restauração também aceita ZIPs transferidos para essa pasta quando o armazenamento permite acesso.
- Em versões antigas do Android, o fallback usa a pasta de downloads específica do aplicativo.

## Validação

- Na TCL Android 11 de 32 bits, Metroid Fusion e Super Mario World iniciaram e responderam aos comandos enviados por ADB.
- Exportação e restauração de oito arquivos de teste, incluindo um ZIP transferido, concluídas na TCL.
- Compilação Release e testes unitários locais concluídos. O teste na TV usou um identificador isolado.

## Atualização

Faça backup dos saves e guarde as ROMs antes de trocar uma instalação assinada com outra chave. O Android pode exigir desinstalação para trocar a assinatura.
